import { Module } from '@nestjs/common';
import { EmailModule } from '../email/email.module';
import { NotificationLogsModule } from '../notification-logs/notification-logs.module';
import { NotificationPreferencesModule } from '../notification-preferences/notification-preferences.module';
import { PrismaService } from '../prisma/prisma.service';
import { SmsModule } from '../sms/sms.module';
import { NotificationsController } from './notifications.controller';
import { NotificationsService } from './notifications.service';
import { createConfiguredPushProvider, PUSH_PROVIDER } from './push.provider';

@Module({
  imports: [
    EmailModule,
    SmsModule,
    NotificationPreferencesModule,
    NotificationLogsModule,
  ],
  controllers: [NotificationsController],
  providers: [
    PrismaService,
    {
      provide: PUSH_PROVIDER,
      useFactory: createConfiguredPushProvider,
    },
    NotificationsService,
  ],
  exports: [NotificationsService, PUSH_PROVIDER],
})
export class NotificationsModule {}
