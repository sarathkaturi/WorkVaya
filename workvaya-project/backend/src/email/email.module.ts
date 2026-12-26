import { Module } from '@nestjs/common';
import { NotificationLogsModule } from '../notification-logs/notification-logs.module';
import { createConfiguredEmailProvider, EMAIL_PROVIDER } from './email.provider';
import { EmailService } from './email.service';

@Module({
  imports: [NotificationLogsModule],
  providers: [
    {
      provide: EMAIL_PROVIDER,
      useFactory: createConfiguredEmailProvider,
    },
    EmailService,
  ],
  exports: [EmailService, EMAIL_PROVIDER],
})
export class EmailModule {}
