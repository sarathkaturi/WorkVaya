import {
  BadRequestException,
  Body,
  Controller,
  Get,
  Headers,
  HttpException,
  HttpStatus,
  NotFoundException,
  Param,
  Post,
  ServiceUnavailableException,
  UnauthorizedException,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { IsIn, IsNotEmpty, IsOptional, IsString } from 'class-validator';
import { AccountType, MediaStatus, MediaVisibility } from '@prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import { PrivateStorageService } from '../media/storage.service';
import { verifyPasswordScrypt } from '../common/auth-session.util';
import * as crypto from 'crypto';

class LoginDto {
  @IsString()
  @IsNotEmpty()
  identifier!: string;

  @IsIn(['EMAIL', 'PHONE_OTP', 'GOOGLE'])
  channel!: 'EMAIL' | 'PHONE_OTP' | 'GOOGLE';

  @IsOptional()
  @IsString()
  password?: string;
}

class GoogleAuthDto {
  @IsString()
  @IsNotEmpty()
  idToken!: string;
}

interface GoogleTokenInfo {
  iss?: string;
  aud?: string;
  sub?: string;
  email?: string;
  email_verified?: string | boolean;
  name?: string;
  exp?: string | number;
}

@ApiTags('auth')
@Controller()
export class AuthController {
  constructor(
    private readonly prisma: PrismaService,
    private readonly storage: PrivateStorageService,
  ) {}

  private hashToken(raw: string): string {
    return crypto.createHash('sha256').update(raw).digest('hex');
  }

  private async issueSession(user: {
    id: string;
    workVayaId: string;
    email: string | null;
    name: string;
    accountType: AccountType;
    partnerCapabilities: unknown;
    staffProfile: string | null;
  }, deviceLabel: string) {
    const rawToken = crypto.randomBytes(32).toString('hex');
    const tokenHash = this.hashToken(rawToken);
    const expiresAt = new Date(Date.now() + 60 * 60 * 1000);
    await this.prisma.userSession.create({
      data: {
        userId: user.id,
        tokenHash,
        deviceLabel,
        expiresAt,
      },
    });
    return {
      accessToken: rawToken,
      userId: user.id,
      workVayaId: user.workVayaId,
      email: user.email ?? '',
      name: user.name,
      accountType: user.accountType,
      partnerCapabilities: user.partnerCapabilities,
      staffProfile: user.staffProfile ?? '',
      expiresAtEpochSec: Math.floor(expiresAt.getTime() / 1000),
    };
  }

  private async verifyGoogleIdToken(idToken: string): Promise<{
    sub: string;
    email: string;
    name: string;
  }> {
    const allowedAudiences = (process.env.GOOGLE_OAUTH_CLIENT_IDS || '')
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
    if (allowedAudiences.length === 0) {
      throw new ServiceUnavailableException(
        'Google Sign-In is not configured on the backend. Set GOOGLE_OAUTH_CLIENT_IDS.',
      );
    }

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 8000);
    let info: GoogleTokenInfo;
    try {
      const url = `https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(idToken)}`;
      const resp = await fetch(url, { method: 'GET', signal: controller.signal });
      if (!resp.ok) {
        throw new UnauthorizedException('Google identity token verification failed.');
      }
      info = (await resp.json()) as GoogleTokenInfo;
    } catch (err) {
      if (err instanceof UnauthorizedException) throw err;
      throw new UnauthorizedException('Unable to validate Google identity token right now.');
    } finally {
      clearTimeout(timer);
    }

    const issuerOk =
      info.iss === 'https://accounts.google.com' || info.iss === 'accounts.google.com';
    const audOk = !!info.aud && allowedAudiences.includes(info.aud);
    const emailVerified = info.email_verified === true || info.email_verified === 'true';
    const expSec = Number(info.exp || 0);
    const notExpired = Number.isFinite(expSec) && expSec * 1000 > Date.now();
    const normalizedEmail = (info.email || '').trim().toLowerCase();

    if (!issuerOk || !audOk || !emailVerified || !notExpired || !info.sub || !normalizedEmail) {
      throw new UnauthorizedException('Invalid, expired, or unauthorized Google identity token.');
    }

    return {
      sub: info.sub,
      email: normalizedEmail,
      name: (info.name || normalizedEmail.split('@')[0] || 'WORKVAYA User').trim().slice(0, 80),
    };
  }

  private async resolveSession(authHeader?: string) {
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
      throw new UnauthorizedException('Missing Bearer session token.');
    }
    const token = authHeader.slice('Bearer '.length).trim();
    if (!token) throw new UnauthorizedException('Invalid session token.');
    const session = await this.prisma.userSession.findUnique({
      where: { tokenHash: this.hashToken(token) },
      include: { user: true },
    });
    if (!session || session.revokedAt || session.expiresAt.getTime() < Date.now()) {
      throw new UnauthorizedException('Session expired or revoked.');
    }
    if (session.user.isSuspended) {
      throw new UnauthorizedException('Account suspended.');
    }
    return session;
  }

  @Post('auth/login')
  @ApiOperation({ summary: 'Issue database-backed hashed session token for CUSTOMER, PARTNER, or PLATFORM_STAFF' })
  async login(@Body() dto: LoginDto) {
    if (!dto?.identifier?.trim()) {
      throw new HttpException('Identifier required', HttpStatus.BAD_REQUEST);
    }
    if (dto.channel === 'GOOGLE') {
      throw new BadRequestException(
        'Google Sign-In must use POST /api/v1/auth/google with a verified Google idToken.',
      );
    }
    const normalized = dto.identifier.trim().toLowerCase();
    const user = await this.prisma.user.findFirst({
      where: { OR: [{ email: normalized }, { phone: dto.identifier.trim() }] },
    });
    if (!user || user.isSuspended) {
      throw new HttpException('Account not found or suspended', HttpStatus.UNAUTHORIZED);
    }
    if (dto.channel === 'EMAIL') {
      if (!user.passwordHash) {
        throw new UnauthorizedException(
          'No password credential exists for this account. Please use Google Sign-In or set a password.',
        );
      }
      const passwordOk = await verifyPasswordScrypt(dto.password ?? '', user.passwordHash);
      if (!passwordOk) {
        throw new UnauthorizedException('Invalid email or password.');
      }
    } else if (dto.channel === 'PHONE_OTP') {
      throw new BadRequestException(
        'Phone OTP login is disabled pending proper single-use challenge verification. Please use email/password or Google Sign-In.',
      );
    }
    return this.issueSession(user, dto.channel);
  }

  @Post('auth/google')
  @ApiOperation({ summary: 'Verify Google ID token server-side, create or retrieve user, and issue hashed session token' })
  async loginWithGoogle(@Body() dto: GoogleAuthDto) {
    const token = dto?.idToken?.trim();
    if (!token || token.split('.').length !== 3) {
      throw new BadRequestException('A valid Google ID token is required.');
    }

    const verified = await this.verifyGoogleIdToken(token);
    let user = await this.prisma.user.findFirst({
      where: { email: verified.email },
    });

    if (user?.isSuspended) {
      throw new UnauthorizedException('Account suspended.');
    }

    if (!user) {
      const suffix = crypto.randomBytes(3).toString('hex').toUpperCase();
      user = await this.prisma.user.create({
        data: {
          workVayaId: `WVY-IN-${new Date().getFullYear()}-${suffix}`,
          name: verified.name,
          email: verified.email,
          accountType: AccountType.CUSTOMER,
          partnerCapabilities: [],
          emailVerifiedAt: new Date(),
        },
      });
    } else if (!user.emailVerifiedAt) {
      user = await this.prisma.user.update({
        where: { id: user.id },
        data: { emailVerifiedAt: new Date() },
      });
    }

    await this.prisma.auditLog.create({
      data: {
        actorId: user.id,
        action: 'AUTH_GOOGLE_LOGIN',
        targetRef: user.id,
        metadata: { emailVerified: true, googleSubPresent: Boolean(verified.sub) },
      },
    });

    return this.issueSession(user, 'GOOGLE');
  }

  @Post('auth/logout')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Revoke current session token in PostgreSQL' })
  async logout(@Headers('authorization') authHeader?: string) {
    const session = await this.resolveSession(authHeader);
    await this.prisma.userSession.update({
      where: { id: session.id },
      data: { revokedAt: new Date() },
    });
    return { loggedOut: true };
  }

  @Get('auth/me')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Return authenticated user profile and signed public avatar URL (survives logout/login)' })
  async me(@Headers('authorization') authHeader?: string) {
    const session = await this.resolveSession(authHeader);
    const user = session.user;
    let avatarUrl: string | null = null;
    if (user.avatarMediaId) {
      const avatarAsset = await this.prisma.mediaAsset.findUnique({
        where: { id: user.avatarMediaId },
      });
      if (
        avatarAsset &&
        avatarAsset.ownerId === user.id &&
        avatarAsset.status === MediaStatus.ACTIVE &&
        avatarAsset.visibility === MediaVisibility.PUBLIC_PROFILE
      ) {
        avatarUrl = this.storage.createSignedDownloadUrl(avatarAsset.id, 'optimized').url;
      }
    }
    return {
      userId: user.id,
      workVayaId: user.workVayaId,
      name: user.name,
      accountType: user.accountType,
      partnerCapabilities: user.partnerCapabilities,
      staffProfile: user.staffProfile ?? '',
      avatarMediaId: avatarUrl ? user.avatarMediaId : null,
      avatarUrl,
    };
  }

  @Get('users/:userId/public-profile')
  @ApiOperation({ summary: 'Public profile returning ONLY PUBLIC_PROFILE avatar — never exposes private evidence, docs, or healthcare images' })
  async publicProfile(@Param('userId') userId: string) {
    const user = await this.prisma.user.findUnique({
      where: { id: userId },
      select: {
        id: true,
        workVayaId: true,
        name: true,
        accountType: true,
        partnerCapabilities: true,
        avatarMediaId: true,
        isSuspended: true,
      },
    });
    if (!user || user.isSuspended) {
      throw new NotFoundException('User not found.');
    }
    let avatarUrl: string | null = null;
    if (user.avatarMediaId) {
      const avatarAsset = await this.prisma.mediaAsset.findFirst({
        where: {
          id: user.avatarMediaId,
          ownerId: user.id,
          status: MediaStatus.ACTIVE,
          visibility: MediaVisibility.PUBLIC_PROFILE,
        },
      });
      if (avatarAsset) {
        avatarUrl = this.storage.createSignedDownloadUrl(avatarAsset.id, 'thumb').url;
      }
    }
    // Strictly never includes email, phone, passwordHash, private evidence, verification docs, or healthcare media.
    return {
      userId: user.id,
      workVayaId: user.workVayaId,
      name: user.name,
      accountType: user.accountType,
      partnerCapabilities: user.partnerCapabilities,
      avatarUrl,
    };
  }
}
