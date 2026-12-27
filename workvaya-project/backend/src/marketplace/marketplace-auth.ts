import { Injectable, UnauthorizedException, ServiceUnavailableException, ForbiddenException, ConflictException } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service';
import { User } from '@prisma/client';
import { randomBytes, randomUUID } from 'crypto';

export function newPublicVerifyToken(): string {
  return randomBytes(24).toString('base64url');
}

export function formatWorkVayaDisplayId(seq: number | bigint, year = new Date().getUTCFullYear()): string {
  const num = Number(seq);
  return `WVY-IN-${year}-${String(num).padStart(6, '0')}`;
}

@Injectable()
export class MarketplaceAuth {
  constructor(private readonly prisma: PrismaService) {}

  private async nextPermanentWorkVayaId(): Promise<string> {
    try {
      const rows = await this.prisma.$queryRawUnsafe<Array<{ val: bigint | number }>>(
        `SELECT nextval('workvaya_display_id_seq') AS val`,
      );
      if (rows?.[0]?.val != null) {
        return formatWorkVayaDisplayId(rows[0].val);
      }
    } catch {
      // Fallback only if sequence is unavailable in non-migrated test harness
    }
    return `WVY-IN-2026-${randomUUID().replace(/-/g, '').slice(0, 8).toUpperCase()}`;
  }

  async user(header?: string): Promise<User> {
    const token = header?.startsWith('Bearer ') ? header.slice(7).trim() : '';
    if (!token || token.length > 16000) throw new UnauthorizedException('Verified Firebase sign-in required.');
    const project = process.env.FIREBASE_PROJECT_ID || 'workvaya2028';
    const key = process.env.FIREBASE_WEB_API_KEY;
    if (!key) throw new ServiceUnavailableException('Firebase server configuration missing.');
    let claims: any;
    try {
      const parts = token.split('.');
      if (parts.length !== 3) throw new Error();
      claims = JSON.parse(Buffer.from(parts[1], 'base64url').toString());
      if (claims.aud !== project || claims.iss !== 'https://securetoken.google.com/' + project ||
          typeof claims.sub !== 'string' || !claims.sub || !Number.isFinite(claims.exp) ||
          claims.exp <= Date.now()/1000 || !Number.isFinite(claims.auth_time)) throw new Error();
    } catch { throw new UnauthorizedException('Invalid Firebase identity.'); }
    // The decoded claims alone are untrusted. Google's account lookup authenticates the token.
    let response: Response;
    try {
      response = await fetch('https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=' + encodeURIComponent(key), {
        method: 'POST', headers: {'Content-Type':'application/json'},
        body: JSON.stringify({idToken:token}), signal: AbortSignal.timeout(10000)
      });
    } catch { throw new ServiceUnavailableException('Firebase verification unavailable.'); }
    if (!response.ok) throw new UnauthorizedException('Firebase session is invalid or expired.');
    const payload = await response.json() as {users?: Array<{localId:string;email?:string;emailVerified?:boolean;displayName?:string;disabled?:boolean;validSince?:string;phoneNumber?:string}>};
    const account = payload.users?.[0];
    if (!account || account.localId !== claims.sub || account.disabled ||
        !account.emailVerified || !account.email ||
        (account.validSince && Number(account.validSince) > claims.auth_time)) {
      throw new UnauthorizedException('Verified, active email account required.');
    }
    const email = account.email.trim().toLowerCase();
    let user = await this.prisma.user.findUnique({where:{firebaseUid:account.localId}});
    if (!user) {
      const conflict = await this.prisma.user.findUnique({where:{email}});
      if (conflict && conflict.firebaseUid !== account.localId) throw new ConflictException('Existing account requires secure identity linking. Contact support.');
      try {
        const workVayaId = await this.nextPermanentWorkVayaId();
        user = await this.prisma.user.upsert({
          where:{firebaseUid:account.localId}, update:{},
          create:{firebaseUid:account.localId, email, name:(account.displayName || email.split('@')[0]).slice(0,80),
            workVayaId, publicVerifyToken: newPublicVerifyToken(), emailVerifiedAt:new Date(), accountType:'CUSTOMER'}
        });
      } catch { throw new ConflictException('Account setup could not be completed. Please retry.'); }
    } else if (!user.publicVerifyToken) {
      user = await this.prisma.user.update({
        where: { id: user.id },
        data: { publicVerifyToken: newPublicVerifyToken() }
      });
    }
    if (user.isSuspended) throw new ForbiddenException('Account suspended.');
    const rawPhone = typeof account.phoneNumber === 'string' ? account.phoneNumber.trim() : '';
    if (/^\+[1-9]\d{7,14}$/.test(rawPhone) && (user.phone !== rawPhone || !user.phoneVerifiedAt)) {
      const phoneHolder = await this.prisma.user.findUnique({ where: { phone: rawPhone } });
      if (!phoneHolder || phoneHolder.id === user.id) {
        user = await this.prisma.user.update({
          where: { id: user.id },
          data: {
            phone: rawPhone,
            phoneVerifiedAt: user.phone === rawPhone && user.phoneVerifiedAt ? user.phoneVerifiedAt : new Date(),
          },
        });
      }
    }
    return user;
  }
  provider(user: User) {
    if (!user.providerEnabled) throw new ForbiddenException('Activate your service provider profile first.');
  }
  requireMobileAndBookingConsent(user: User, action = 'continue') {
    if (!user.phoneVerifiedAt || !user.phone) {
      throw new ForbiddenException(`Verify your mobile number via SMS OTP in Profile before you can ${action}.`);
    }
    if (!user.bookingContactConsent) {
      throw new ForbiddenException(`Enable "Share contact details during accepted bookings" in Profile before you can ${action}.`);
    }
  }
}
