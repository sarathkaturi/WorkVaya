import { Module } from '@nestjs/common';
import { EmailModule } from '../email/email.module';
import { PrismaService } from '../prisma/prisma.service';
import { SmsModule } from '../sms/sms.module';
import { OtpController } from './otp.controller';
import { OtpService } from './otp.service';

@Module({
  imports: [EmailModule, SmsModule],
  controllers: [OtpController],
  providers: [PrismaService, OtpService],
  exports: [OtpService],
})
export class OtpModule {}
