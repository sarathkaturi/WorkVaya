import { Body, Controller, Headers, Post } from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { IsIn, IsNotEmpty, IsOptional, IsString, Matches, MaxLength, MinLength } from 'class-validator';
import { PrismaService } from '../prisma/prisma.service';
import { resolveBearerSession } from '../common/auth-session.util';
import { PasswordResetService } from './password-reset.service';

class ForgotPasswordDto {
  @IsString()
  @IsNotEmpty()
  identifier!: string;

  @IsIn(['EMAIL', 'SMS'])
  channel!: 'EMAIL' | 'SMS';

  @IsOptional()
  @IsIn(['LINK', 'OTP'])
  mode?: 'LINK' | 'OTP';
}

class VerifyRecoveryOtpDto {
  @IsString()
  @IsNotEmpty()
  identifier!: string;

  @IsIn(['EMAIL', 'SMS'])
  channel!: 'EMAIL' | 'SMS';

  @IsString()
  @Matches(/^\d{6}$/, { message: 'OTP must be a 6-digit numeric code.' })
  otp!: string;
}

class ResetPasswordDto {
  @IsOptional()
  @IsString()
  token?: string;

  @IsOptional()
  @IsString()
  identifier?: string;

  @IsOptional()
  @IsIn(['EMAIL', 'SMS'])
  channel?: 'EMAIL' | 'SMS';

  @IsOptional()
  @IsString()
  otp?: string;

  @IsString()
  @MinLength(8)
  @MaxLength(128)
  newPassword!: string;
}

class ChangePasswordDto {
  @IsOptional()
  @IsString()
  currentPassword?: string;

  @IsString()
  @MinLength(8)
  @MaxLength(128)
  newPassword!: string;
}

@ApiTags('password-reset')
@Controller('auth/password')
export class PasswordResetController {
  constructor(
    private readonly prisma: PrismaService,
    private readonly resetService: PasswordResetService,
  ) {}

  @Post('forgot')
  @ApiOperation({ summary: 'Initiate password recovery by email (link or OTP) or phone (SMS OTP) — never reveals old passwords or account existence' })
  async forgotPassword(@Body() dto: ForgotPasswordDto) {
    return this.resetService.requestForgotPassword({
      identifier: dto.identifier,
      channel: dto.channel,
      mode: dto.mode,
    });
  }

  @Post('verify-otp')
  @ApiOperation({ summary: 'Verify recovery OTP and exchange for a short-lived single-use resetToken' })
  async verifyRecoveryOtp(@Body() dto: VerifyRecoveryOtpDto) {
    return this.resetService.verifyRecoveryOtp({
      identifier: dto.identifier,
      channel: dto.channel,
      otp: dto.otp,
    });
  }

  @Post('reset')
  @ApiOperation({ summary: 'Set new scrypt-hashed password, expire old links/OTPs, revoke all active sessions, and send security alerts' })
  async resetPassword(@Body() dto: ResetPasswordDto) {
    return this.resetService.resetPassword({
      token: dto.token,
      identifier: dto.identifier,
      channel: dto.channel,
      otp: dto.otp,
      newPassword: dto.newPassword,
    });
  }

  @Post('change')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Authenticated password change with current-password check, session revocation, and security alerts' })
  async changePassword(
    @Headers('authorization') authHeader: string | undefined,
    @Body() dto: ChangePasswordDto,
  ) {
    const session = await resolveBearerSession(this.prisma, authHeader);
    return this.resetService.changePasswordAuthenticated({
      userId: session.user.id,
      currentPassword: dto.currentPassword,
      newPassword: dto.newPassword,
    });
  }
}
