import { Module } from '@nestjs/common';
import { EmailModule } from '../email/email.module';
import { NotificationsModule } from '../notifications/notifications.module';
import { OtpModule } from '../otp/otp.module';
import { PrismaService } from '../prisma/prisma.service';
import { PasswordResetController } from './password-reset.controller';
import { PasswordResetService } from './password-reset.service';

@Module({
  imports: [OtpModule, EmailModule, NotificationsModule],
  controllers: [PasswordResetController],
  providers: [PrismaService, PasswordResetService],
  exports: [PasswordResetService],
})
export class PasswordResetModule {}
