import {
  BadRequestException,
  Body,
  Controller,
  Headers,
  Post,
} from '@nestjs/common';
import { ApiOperation, ApiTags } from '@nestjs/swagger';
import { OtpPurpose } from '@prisma/client';
import { IsIn, IsNotEmpty, IsString, Matches } from 'class-validator';
import { PrismaService } from '../prisma/prisma.service';
import { normalizeIdentifier, resolveBearerSession } from '../common/auth-session.util';
import { OtpService } from './otp.service';

class SendOtpDto {
  @IsString()
  @IsNotEmpty()
  recipient!: string;

  @IsIn(['EMAIL', 'SMS'])
  channel!: 'EMAIL' | 'SMS';

  @IsIn(['EMAIL_VERIFY', 'PHONE_VERIFY', 'LOGIN_OTP'])
  purpose!: 'EMAIL_VERIFY' | 'PHONE_VERIFY' | 'LOGIN_OTP';
}

class VerifyOtpDto {
  @IsString()
  @IsNotEmpty()
  recipient!: string;

  @IsIn(['EMAIL', 'SMS'])
  channel!: 'EMAIL' | 'SMS';

  @IsIn(['EMAIL_VERIFY', 'PHONE_VERIFY', 'LOGIN_OTP'])
  purpose!: 'EMAIL_VERIFY' | 'PHONE_VERIFY' | 'LOGIN_OTP';

  @IsString()
  @Matches(/^\d{6}$/, { message: 'OTP must be a 6-digit numeric code.' })
  code!: string;
}

@ApiTags('otp')
@Controller('auth/otp')
export class OtpController {
  constructor(
    private readonly prisma: PrismaService,
    private readonly otpService: OtpService,
  ) {}

  @Post('send')
  @ApiOperation({ summary: 'Send a hashed single-use OTP for email verification, phone verification, or login OTP' })
  async sendOtp(
    @Body() dto: SendOtpDto,
    @Headers('authorization') authHeader?: string,
  ) {
    if (dto.purpose === 'EMAIL_VERIFY' && dto.channel !== 'EMAIL') {
      throw new BadRequestException('EMAIL_VERIFY requires channel EMAIL.');
    }
    if (dto.purpose === 'PHONE_VERIFY' && dto.channel !== 'SMS') {
      throw new BadRequestException('PHONE_VERIFY requires channel SMS.');
    }

    const normalized = normalizeIdentifier(dto.recipient, dto.channel);
    let userId: string | null = null;
    let userName = '';

    if (authHeader?.startsWith('Bearer ')) {
      const session = await resolveBearerSession(this.prisma, authHeader);
      userId = session.user.id;
      userName = session.user.name;
    } else {
      const existing = await this.prisma.user.findFirst({
        where:
          dto.channel === 'EMAIL'
            ? { email: normalized }
            : { phone: normalized },
      });
      if (existing && !existing.isSuspended) {
        userId = existing.id;
        userName = existing.name;
      }
    }

    // For LOGIN_OTP avoid revealing whether the account exists.
    if (dto.purpose === 'LOGIN_OTP' && !userId) {
      return {
        sent: true,
        message: 'If an account matches this contact, a verification code has been sent.',
      };
    }

    const result = await this.otpService.issueOtp({
      userId,
      userName,
      recipient: normalized,
      channel: dto.channel,
      purpose: dto.purpose as OtpPurpose,
      enforceCooldown: true,
    });

    const delivered = result.deliveryStatus === 'SENT';
    return {
      sent: delivered,
      expiresAt: result.expiresAt.toISOString(),
      deliveryStatus: result.deliveryStatus,
      message: delivered
        ? 'Verification code sent.'
        : 'Email delivery could not be confirmed. Check backend email provider configuration.',
    };
  }

  @Post('verify')
  @ApiOperation({ summary: 'Verify a single-use OTP and update email/phone verification status' })
  async verifyOtp(@Body() dto: VerifyOtpDto) {
    const result = await this.otpService.verifyOtp({
      recipient: dto.recipient,
      channel: dto.channel,
      purpose: dto.purpose as OtpPurpose,
      code: dto.code,
    });
    return {
      verified: result.verified,
      purpose: dto.purpose,
    };
  }
}
