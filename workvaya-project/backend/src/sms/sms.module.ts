import { Module } from '@nestjs/common';
import { NotificationLogsModule } from '../notification-logs/notification-logs.module';
import { createConfiguredSmsProvider, SMS_PROVIDER } from './sms.provider';
import { SmsService } from './sms.service';

@Module({
  imports: [NotificationLogsModule],
  providers: [
    {
      provide: SMS_PROVIDER,
      useFactory: createConfiguredSmsProvider,
    },
    SmsService,
  ],
  exports: [SmsService, SMS_PROVIDER],
})
export class SmsModule {}
