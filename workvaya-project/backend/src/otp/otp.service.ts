import {
  BadRequestException,
  HttpException,
  HttpStatus,
  Injectable,
} from '@nestjs/common';
import { NotificationChannel, OtpPurpose } from '@prisma/client';
import * as crypto from 'crypto';
import { PrismaService } from '../prisma/prisma.service';
import {
  hmacSecretValue,
  normalizeIdentifier,
  safeEqualHex,
} from '../common/auth-session.util';
import { EmailService } from '../email/email.service';
import { SmsService } from '../sms/sms.service';

export interface IssueOtpOptions {
  userId?: string | null;
  userName?: string;
  recipient: string;
  channel: 'EMAIL' | 'SMS';
  purpose: OtpPurpose;
  enforceCooldown?: boolean;
}

export interface IssueOtpResult {
  challengeId: string;
  expiresAt: Date;
  deliveryStatus: string;
  provider: string;
}

@Injectable()
export class OtpService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly emailService: EmailService,
    private readonly smsService: SmsService,
  ) {}

  private getTtlSeconds(): number {
    const raw = Number.parseInt(process.env.OTP_TTL_SEC ?? '600', 10);
    return Number.isFinite(raw) && raw >= 60 ? Math.min(raw, 1800) : 600;
  }

  private getCooldownSeconds(): number {
    const raw = Number.parseInt(process.env.OTP_RESEND_COOLDOWN_SEC ?? '30', 10);
    return Number.isFinite(raw) && raw >= 0 ? Math.min(raw, 300) : 30;
  }

  private computeHash(recipient: string, purpose: OtpPurpose, code: string): string {
    return hmacSecretValue(`${recipient}:${purpose}:${code}`);
  }

  async invalidateActiveFor(recipient: string, purpose: OtpPurpose): Promise<void> {
    await this.prisma.otpChallenge.updateMany({
      where: {
        recipient,
        purpose,
        consumedAt: null,
        invalidatedAt: null,
      },
      data: { invalidatedAt: new Date() },
    });
  }

  async invalidateActiveForUser(userId: string, purpose: OtpPurpose): Promise<void> {
    await this.prisma.otpChallenge.updateMany({
      where: {
        userId,
        purpose,
        consumedAt: null,
        invalidatedAt: null,
      },
      data: { invalidatedAt: new Date() },
    });
  }

  async issueOtp(opts: IssueOtpOptions): Promise<IssueOtpResult> {
    const normalizedRecipient = normalizeIdentifier(opts.recipient, opts.channel);
    if (!normalizedRecipient) {
      throw new BadRequestException('Valid recipient email or phone number is required.');
    }

    if (opts.enforceCooldown !== false) {
      const cooldownSec = this.getCooldownSeconds();
      if (cooldownSec > 0) {
        const latest = await this.prisma.otpChallenge.findFirst({
          where: { recipient: normalizedRecipient, purpose: opts.purpose },
          orderBy: { createdAt: 'desc' },
        });
        if (latest && Date.now() - latest.createdAt.getTime() < cooldownSec * 1000) {
          throw new HttpException(
            `Please wait ${cooldownSec} seconds before requesting another OTP.`,
            HttpStatus.TOO_MANY_REQUESTS,
          );
        }
      }
    }

    // Always expire/invalidate all previous active OTPs for this recipient + purpose.
    await this.invalidateActiveFor(normalizedRecipient, opts.purpose);

    const code = crypto.randomInt(0, 1000000).toString().padStart(6, '0');
    const codeHash = this.computeHash(normalizedRecipient, opts.purpose, code);
    const ttlSec = this.getTtlSeconds();
    const ttlMinutes = Math.max(1, Math.round(ttlSec / 60));
    const expiresAt = new Date(Date.now() + ttlSec * 1000);

    const challenge = await this.prisma.otpChallenge.create({
      data: {
        userId: opts.userId ?? null,
        channel: opts.channel === 'EMAIL' ? NotificationChannel.EMAIL : NotificationChannel.SMS,
        purpose: opts.purpose,
        recipient: normalizedRecipient,
        codeHash,
        attemptCount: 0,
        maxAttempts: 5,
        expiresAt,
      },
    });

    const purposeLabel =
      opts.purpose === OtpPurpose.PASSWORD_RESET
        ? 'password reset'
        : opts.purpose === OtpPurpose.LOGIN_OTP
          ? 'sign-in'
          : 'verification';

    let deliveryStatus = 'SKIPPED_UNCONFIGURED';
    let provider = 'UNCONFIGURED';
    if (opts.channel === 'EMAIL') {
      const res =
        opts.purpose === OtpPurpose.PASSWORD_RESET && opts.userId
          ? await this.emailService.sendPasswordResetOtp(
              opts.userId,
              normalizedRecipient,
              opts.userName ?? '',
              code,
              ttlMinutes,
            )
          : await this.emailService.sendEmailVerificationOtp(
              opts.userId ?? null,
              normalizedRecipient,
              opts.userName ?? '',
              code,
              ttlMinutes,
            );
      deliveryStatus = res.status;
      provider = res.provider;
    } else {
      const res = await this.smsService.sendOtp(
        opts.userId ?? null,
        normalizedRecipient,
        purposeLabel,
        code,
        ttlMinutes,
      );
      deliveryStatus = res.status;
      provider = res.provider;
    }

    // Never return plaintext OTP code in API response or logs.
    return {
      challengeId: challenge.id,
      expiresAt,
      deliveryStatus,
      provider,
    };
  }

  async verifyOtp(params: {
    recipient: string;
    channel: 'EMAIL' | 'SMS';
    purpose: OtpPurpose;
    code: string;
  }): Promise<{ verified: boolean; userId: string | null; challengeId: string }> {
    const normalizedRecipient = normalizeIdentifier(params.recipient, params.channel);
    const trimmedCode = params.code.trim();
    if (!/^\d{6}$/.test(trimmedCode)) {
      throw new BadRequestException('OTP must be a 6-digit numeric code.');
    }

    const challenge = await this.prisma.otpChallenge.findFirst({
      where: {
        recipient: normalizedRecipient,
        purpose: params.purpose,
        consumedAt: null,
        invalidatedAt: null,
      },
      orderBy: { createdAt: 'desc' },
    });

    if (!challenge) {
      throw new BadRequestException('Invalid or expired OTP.');
    }

    if (challenge.expiresAt.getTime() < Date.now()) {
      await this.prisma.otpChallenge.update({
        where: { id: challenge.id },
        data: { invalidatedAt: new Date() },
      });
      throw new BadRequestException('OTP has expired. Please request a new code.');
    }

    if (challenge.attemptCount >= challenge.maxAttempts) {
      await this.prisma.otpChallenge.update({
        where: { id: challenge.id },
        data: { invalidatedAt: new Date() },
      });
      throw new BadRequestException('Too many failed attempts. Please request a new OTP.');
    }

    const expectedHash = this.computeHash(normalizedRecipient, params.purpose, trimmedCode);
    const matched = safeEqualHex(challenge.codeHash, expectedHash);
    if (!matched) {
      const nextAttempts = challenge.attemptCount + 1;
      await this.prisma.otpChallenge.update({
        where: { id: challenge.id },
        data: {
          attemptCount: nextAttempts,
          invalidatedAt: nextAttempts >= challenge.maxAttempts ? new Date() : null,
        },
      });
      if (nextAttempts >= challenge.maxAttempts) {
        throw new BadRequestException('Too many failed attempts. This OTP has been locked.');
      }
      throw new BadRequestException('Invalid or expired OTP.');
    }

    await this.prisma.otpChallenge.update({
      where: { id: challenge.id },
      data: { consumedAt: new Date() },
    });

    // Mark email/phone verified timestamps when verifying contact ownership.
    if (challenge.userId) {
      if (params.purpose === OtpPurpose.EMAIL_VERIFY) {
        await this.prisma.user.update({
          where: { id: challenge.userId },
          data: { emailVerifiedAt: new Date() },
        });
      } else if (params.purpose === OtpPurpose.PHONE_VERIFY) {
        await this.prisma.user.update({
          where: { id: challenge.userId },
          data: { phoneVerifiedAt: new Date() },
        });
      }
    }

    return {
      verified: true,
      userId: challenge.userId,
      challengeId: challenge.id,
    };
  }
}
