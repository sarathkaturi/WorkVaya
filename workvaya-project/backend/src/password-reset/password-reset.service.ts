import {
  BadRequestException,
  Injectable,
  UnauthorizedException,
} from '@nestjs/common';
import { NotificationChannel, OtpPurpose } from '@prisma/client';
import * as crypto from 'crypto';
import { PrismaService } from '../prisma/prisma.service';
import {
  hashPasswordScrypt,
  isStrongPassword,
  normalizeIdentifier,
  sha256Hex,
  verifyPasswordScrypt,
} from '../common/auth-session.util';
import { EmailService } from '../email/email.service';
import { NotificationsService } from '../notifications/notifications.service';
import { OtpService } from '../otp/otp.service';

const GENERIC_FORGOT_RESPONSE =
  'If an account matches this contact, recovery instructions have been sent. WORKVAYA never emails or texts your existing password.';

@Injectable()
export class PasswordResetService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly otpService: OtpService,
    private readonly emailService: EmailService,
    private readonly notificationsService: NotificationsService,
  ) {}

  private async invalidateAllResetArtifacts(userId: string) {
    const now = new Date();
    await this.prisma.passwordResetToken.updateMany({
      where: { userId, usedAt: null, invalidatedAt: null },
      data: { invalidatedAt: now },
    });
    await this.otpService.invalidateActiveForUser(userId, OtpPurpose.PASSWORD_RESET);
  }

  private async issueSingleUseResetToken(userId: string, channel: NotificationChannel, ttlMinutes: number) {
    const rawToken = crypto.randomBytes(32).toString('hex');
    const tokenHash = sha256Hex(rawToken);
    const expiresAt = new Date(Date.now() + ttlMinutes * 60 * 1000);
    await this.prisma.passwordResetToken.create({
      data: {
        userId,
        channel,
        tokenHash,
        expiresAt,
      },
    });
    return { rawToken, expiresAt };
  }

  async requestForgotPassword(params: {
    identifier: string;
    channel: 'EMAIL' | 'SMS';
    mode?: 'LINK' | 'OTP';
  }) {
    const normalized = normalizeIdentifier(params.identifier, params.channel);
    const effectiveMode: 'LINK' | 'OTP' =
      params.channel === 'SMS' ? 'OTP' : params.mode ?? 'LINK';

    const user = await this.prisma.user.findFirst({
      where:
        params.channel === 'EMAIL'
          ? { email: normalized }
          : { phone: normalized },
    });

    // Always return identical generic message to prevent account enumeration.
    if (!user || user.isSuspended) {
      return { accepted: true, message: GENERIC_FORGOT_RESPONSE };
    }

    // Expire ALL previous reset links and password-reset OTPs for this account immediately.
    await this.invalidateAllResetArtifacts(user.id);

    if (effectiveMode === 'LINK' && params.channel === 'EMAIL' && user.email) {
      const ttlMinutes = 30;
      const { rawToken } = await this.issueSingleUseResetToken(
        user.id,
        NotificationChannel.EMAIL,
        ttlMinutes,
      );
      const baseUrl = (process.env.PASSWORD_RESET_BASE_URL ?? 'https://app.workvaya.in/reset-password')
        .trim()
        .replace(/\/+$/, '');
      const resetUrl = `${baseUrl}?token=${encodeURIComponent(rawToken)}`;
      await this.emailService.sendPasswordResetLink(
        user.id,
        user.email,
        user.name,
        resetUrl,
        ttlMinutes,
      );
    } else {
      const recipient = params.channel === 'EMAIL' ? user.email : user.phone;
      if (recipient) {
        await this.otpService.issueOtp({
          userId: user.id,
          userName: user.name,
          recipient,
          channel: params.channel,
          purpose: OtpPurpose.PASSWORD_RESET,
          // Password-reset already invalidated older challenges; enforceCooldown false avoids leaking existence via 429 timing.
          enforceCooldown: false,
        });
      }
    }

    await this.prisma.auditLog.create({
      data: {
        actorId: user.id,
        action: 'PASSWORD_RESET_REQUESTED',
        targetRef: user.id,
        metadata: { channel: params.channel, mode: effectiveMode },
      },
    });

    return { accepted: true, message: GENERIC_FORGOT_RESPONSE };
  }

  async verifyRecoveryOtp(params: {
    identifier: string;
    channel: 'EMAIL' | 'SMS';
    otp: string;
  }) {
    const verification = await this.otpService.verifyOtp({
      recipient: params.identifier,
      channel: params.channel,
      purpose: OtpPurpose.PASSWORD_RESET,
      code: params.otp,
    });
    if (!verification.userId) {
      throw new BadRequestException('Invalid or expired OTP.');
    }

    // Expire any older reset links before issuing the single-use step-2 token.
    await this.prisma.passwordResetToken.updateMany({
      where: { userId: verification.userId, usedAt: null, invalidatedAt: null },
      data: { invalidatedAt: new Date() },
    });

    const { rawToken, expiresAt } = await this.issueSingleUseResetToken(
      verification.userId,
      params.channel === 'EMAIL' ? NotificationChannel.EMAIL : NotificationChannel.SMS,
      15,
    );

    return {
      verified: true,
      resetToken: rawToken,
      expiresAt: expiresAt.toISOString(),
    };
  }

  async resetPassword(params: {
    token?: string;
    identifier?: string;
    channel?: 'EMAIL' | 'SMS';
    otp?: string;
    newPassword: string;
  }) {
    if (!isStrongPassword(params.newPassword)) {
      throw new BadRequestException(
        'Password must be 8–128 characters and include at least one letter and one number.',
      );
    }

    let userId: string | null = null;
    let consumedTokenId: string | null = null;

    if (params.token?.trim()) {
      const tokenHash = sha256Hex(params.token.trim());
      const tokenRecord = await this.prisma.passwordResetToken.findUnique({
        where: { tokenHash },
      });
      if (
        !tokenRecord ||
        tokenRecord.usedAt ||
        tokenRecord.invalidatedAt ||
        tokenRecord.expiresAt.getTime() < Date.now()
      ) {
        throw new BadRequestException('Invalid or expired password reset link.');
      }
      userId = tokenRecord.userId;
      consumedTokenId = tokenRecord.id;
    } else if (params.identifier?.trim() && params.otp?.trim()) {
      const channel = params.channel ?? (params.identifier.includes('@') ? 'EMAIL' : 'SMS');
      const verification = await this.otpService.verifyOtp({
        recipient: params.identifier,
        channel,
        purpose: OtpPurpose.PASSWORD_RESET,
        code: params.otp,
      });
      userId = verification.userId;
    } else {
      throw new BadRequestException('Provide a valid reset token or verified OTP with identifier.');
    }

    if (!userId) {
      throw new BadRequestException('Invalid or expired reset request.');
    }

    const user = await this.prisma.user.findUnique({ where: { id: userId } });
    if (!user || user.isSuspended) {
      throw new UnauthorizedException('Account is unavailable.');
    }

    const now = new Date();
    const newHash = await hashPasswordScrypt(params.newPassword);

    await this.prisma.user.update({
      where: { id: user.id },
      data: { passwordHash: newHash, passwordChangedAt: now },
    });

    if (consumedTokenId) {
      await this.prisma.passwordResetToken.update({
        where: { id: consumedTokenId },
        data: { usedAt: now },
      });
    }

    // Expire ALL remaining reset links and OTPs immediately.
    await this.invalidateAllResetArtifacts(user.id);

    // Revoke ALL active sessions for this user across every device.
    const revoked = await this.prisma.userSession.updateMany({
      where: { userId: user.id, revokedAt: null },
      data: { revokedAt: now },
    });

    // Dispatch mandatory security alerts (cannot be muted).
    await this.notificationsService.sendSecurityAlert({
      userId: user.id,
      email: user.email,
      phone: user.phone,
      name: user.name,
      timestampIso: now.toISOString(),
    });

    await this.prisma.auditLog.create({
      data: {
        actorId: user.id,
        action: 'PASSWORD_RESET_COMPLETED',
        targetRef: user.id,
        metadata: { revokedSessions: revoked.count },
      },
    });

    return {
      reset: true,
      sessionsRevoked: revoked.count,
      message: 'Your password has been updated and all existing sessions have been signed out.',
    };
  }

  async changePasswordAuthenticated(params: {
    userId: string;
    currentPassword?: string;
    newPassword: string;
  }) {
    if (!isStrongPassword(params.newPassword)) {
      throw new BadRequestException(
        'Password must be 8–128 characters and include at least one letter and one number.',
      );
    }

    const user = await this.prisma.user.findUnique({ where: { id: params.userId } });
    if (!user || user.isSuspended) {
      throw new UnauthorizedException('Account is unavailable.');
    }

    if (user.passwordHash) {
      const ok = await verifyPasswordScrypt(params.currentPassword ?? '', user.passwordHash);
      if (!ok) {
        throw new UnauthorizedException('Current password is incorrect.');
      }
    }

    const now = new Date();
    const newHash = await hashPasswordScrypt(params.newPassword);
    await this.prisma.user.update({
      where: { id: user.id },
      data: { passwordHash: newHash, passwordChangedAt: now },
    });

    await this.invalidateAllResetArtifacts(user.id);
    const revoked = await this.prisma.userSession.updateMany({
      where: { userId: user.id, revokedAt: null },
      data: { revokedAt: now },
    });

    await this.notificationsService.sendSecurityAlert({
      userId: user.id,
      email: user.email,
      phone: user.phone,
      name: user.name,
      timestampIso: now.toISOString(),
    });

    await this.prisma.auditLog.create({
      data: {
        actorId: user.id,
        action: 'PASSWORD_CHANGED',
        targetRef: user.id,
        metadata: { revokedSessions: revoked.count },
      },
    });

    return {
      changed: true,
      sessionsRevoked: revoked.count,
    };
  }
}
