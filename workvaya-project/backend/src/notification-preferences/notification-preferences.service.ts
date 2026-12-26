import { Injectable } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service';

export interface EffectiveNotificationPreferences {
  userId: string;
  emailOrders: boolean;
  emailReminders: boolean;
  emailAnnouncements: boolean;
  smsOrders: boolean;
  pushOrders: boolean;
  pushReminders: boolean;
  inAppAll: boolean;
  // Mandatory security & account recovery alerts cannot be disabled.
  securityAlertsEmail: true;
  securityAlertsSms: true;
  securityAlertsInApp: true;
}

export interface UpdatePreferencesInput {
  emailOrders?: boolean;
  emailReminders?: boolean;
  emailAnnouncements?: boolean;
  smsOrders?: boolean;
  pushOrders?: boolean;
  pushReminders?: boolean;
  inAppAll?: boolean;
}

@Injectable()
export class NotificationPreferencesService {
  constructor(private readonly prisma: PrismaService) {}

  async getForUser(userId: string): Promise<EffectiveNotificationPreferences> {
    const pref = await this.prisma.notificationPreference.findUnique({ where: { userId } });
    return {
      userId,
      emailOrders: pref?.emailOrders ?? true,
      emailReminders: pref?.emailReminders ?? true,
      emailAnnouncements: pref?.emailAnnouncements ?? false,
      smsOrders: pref?.smsOrders ?? true,
      pushOrders: pref?.pushOrders ?? true,
      pushReminders: pref?.pushReminders ?? true,
      inAppAll: pref?.inAppAll ?? true,
      securityAlertsEmail: true,
      securityAlertsSms: true,
      securityAlertsInApp: true,
    };
  }

  async updateForUser(
    userId: string,
    patch: UpdatePreferencesInput,
  ): Promise<EffectiveNotificationPreferences> {
    const existing = await this.prisma.notificationPreference.findUnique({ where: { userId } });
    const data = {
      emailOrders: patch.emailOrders ?? existing?.emailOrders ?? true,
      emailReminders: patch.emailReminders ?? existing?.emailReminders ?? true,
      emailAnnouncements: patch.emailAnnouncements ?? existing?.emailAnnouncements ?? false,
      smsOrders: patch.smsOrders ?? existing?.smsOrders ?? true,
      pushOrders: patch.pushOrders ?? existing?.pushOrders ?? true,
      pushReminders: patch.pushReminders ?? existing?.pushReminders ?? true,
      inAppAll: patch.inAppAll ?? existing?.inAppAll ?? true,
    };

    if (existing) {
      await this.prisma.notificationPreference.update({ where: { userId }, data });
    } else {
      await this.prisma.notificationPreference.create({ data: { userId, ...data } });
    }

    return {
      userId,
      ...data,
      securityAlertsEmail: true,
      securityAlertsSms: true,
      securityAlertsInApp: true,
    };
  }
}
