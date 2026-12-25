import {
  Body,
  Controller,
  Get,
  Headers,
  HttpException,
  HttpStatus,
  NotFoundException,
  Param,
  Post,
  UnauthorizedException,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { IsIn, IsNotEmpty, IsString } from 'class-validator';
import { MediaStatus, MediaVisibility } from '@prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import { PrivateStorageService } from '../media/storage.service';
import * as crypto from 'crypto';

class LoginDto {
  @IsString()
  @IsNotEmpty()
  identifier!: string;

  @IsIn(['EMAIL', 'PHONE_OTP', 'GOOGLE'])
  channel!: 'EMAIL' | 'PHONE_OTP' | 'GOOGLE';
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
    const normalized = dto.identifier.trim().toLowerCase();
    const user = await this.prisma.user.findFirst({
      where: { OR: [{ email: normalized }, { phone: dto.identifier.trim() }] },
    });
    if (!user || user.isSuspended) {
      throw new HttpException('Account not found or suspended', HttpStatus.UNAUTHORIZED);
    }
    const rawToken = crypto.randomBytes(32).toString('hex');
    const tokenHash = this.hashToken(rawToken);
    const expiresAt = new Date(Date.now() + 60 * 60 * 1000);
    await this.prisma.userSession.create({
      data: {
        userId: user.id,
        tokenHash,
        deviceLabel: dto.channel,
        expiresAt,
      },
    });
    return {
      accessToken: rawToken,
      userId: user.id,
      workVayaId: user.workVayaId,
      accountType: user.accountType,
      partnerCapabilities: user.partnerCapabilities,
      staffProfile: user.staffProfile ?? '',
      expiresAtEpochSec: Math.floor(expiresAt.getTime() / 1000),
    };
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
