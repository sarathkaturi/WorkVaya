import {
  ForbiddenException,
  Inject,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import { DeliveryStatus, NotificationChannel } from '@prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import { EmailService } from '../email/email.service';
import { NotificationLogsService } from '../notification-logs/notification-logs.service';
import { NotificationPreferencesService } from '../notification-preferences/notification-preferences.service';
import { SmsService } from '../sms/sms.service';
import { ORDER_EVENT_MATRIX, OrderEventType } from './order-events';
import { PUSH_PROVIDER, PushProvider } from './push.provider';

export interface DispatchOrderEventInput {
  orderRef: string;
  eventType: OrderEventType;
  customerId: string;
  partnerId?: string | null;
}

@Injectable()
export class NotificationsService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly emailService: EmailService,
    private readonly smsService: SmsService,
    private readonly prefsService: NotificationPreferencesService,
    private readonly logsService: NotificationLogsService,
    @Inject(PUSH_PROVIDER) private readonly pushProvider: PushProvider,
  ) {}

  async createInApp(params: {
    userId: string;
    eventType: string;
    title: string;
    body: string;
    orderRef?: string | null;
  }) {
    const rec = await this.prisma.inAppNotification.create({
      data: {
        userId: params.userId,
        eventType: params.eventType,
        title: params.title,
        body: params.body,
        orderRef: params.orderRef ?? null,
      },
    });
    await this.logsService.record({
      userId: params.userId,
      orderRef: params.orderRef ?? null,
      channel: NotificationChannel.IN_APP,
      provider: 'WORKVAYA_IN_APP',
      eventType: params.eventType,
      recipient: params.userId,
      subject: params.title,
      status: DeliveryStatus.DELIVERED,
    });
    return rec;
  }

  async listForUser(userId: string, limit = 50) {
    const safeLimit = Math.min(Math.max(1, limit), 100);
    const items = await this.prisma.inAppNotification.findMany({
      where: { userId },
      orderBy: { createdAt: 'desc' },
      take: safeLimit,
    });
    const unreadCount = items.filter((n) => !n.isRead).length;
    return { notifications: items, unreadCount };
  }

  async markRead(userId: string, notificationId: string) {
    const existing = await this.prisma.inAppNotification.findUnique({
      where: { id: notificationId },
    });
    if (!existing) throw new NotFoundException('Notification not found.');
    if (existing.userId !== userId) {
      throw new ForbiddenException('You can only update your own notifications.');
    }
    return this.prisma.inAppNotification.update({
      where: { id: notificationId },
      data: { isRead: true, readAt: new Date() },
    });
  }

  async markAllRead(userId: string) {
    const result = await this.prisma.inAppNotification.updateMany({
      where: { userId, isRead: false },
      data: { isRead: true, readAt: new Date() },
    });
    return { updatedCount: result.count };
  }

  async sendSecurityAlert(params: {
    userId: string;
    email?: string | null;
    phone?: string | null;
    name: string;
    timestampIso: string;
  }) {
    // Security alerts ALWAYS bypass marketing/order mute preferences.
    const alertText = `WORKVAYA Security Alert: Your password was changed on ${params.timestampIso}. All existing sessions were signed out.`;
    const channelsTriggered: string[] = ['IN_APP'];
    await this.createInApp({
      userId: params.userId,
      eventType: 'PASSWORD_CHANGED_SECURITY_ALERT',
      title: 'Password changed',
      body: 'Your password was changed and all previously active sessions were signed out.',
    });
    if (params.email) {
      await this.emailService.sendPasswordChangedAlert(
        params.userId,
        params.email,
        params.name,
        params.timestampIso,
      );
      channelsTriggered.push('EMAIL');
    }
    if (params.phone) {
      await this.smsService.sendSecurityAlert(params.userId, params.phone, alertText);
      channelsTriggered.push('SMS');
    }
    return { channelsTriggered };
  }

  private async dispatchRecipientPlan(params: {
    userId: string;
    orderRef: string;
    eventType: OrderEventType;
    title: string;
    body: string;
    plan: { email: boolean; sms: boolean; push: boolean; inApp: boolean };
  }) {
    const user = await this.prisma.user.findUnique({ where: { id: params.userId } });
    if (!user) return { userId: params.userId, skipped: 'USER_NOT_FOUND', dispatched: [] as string[] };
    const prefs = await this.prefsService.getForUser(user.id);
    const dispatched: string[] = [];

    if (params.plan.inApp && prefs.inAppAll) {
      await this.createInApp({
        userId: user.id,
        eventType: params.eventType,
        title: params.title,
        body: params.body,
        orderRef: params.orderRef,
      });
      dispatched.push('IN_APP');
    }

    if (params.plan.email && prefs.emailOrders && user.email) {
      await this.emailService.sendOrderEventEmail(
        user.id,
        user.email,
        params.eventType,
        params.title,
        params.body,
        params.orderRef,
      );
      dispatched.push('EMAIL');
    }

    if (params.plan.sms && prefs.smsOrders && user.phone) {
      await this.smsService.sendOrderUpdate(
        user.id,
        user.phone,
        params.eventType,
        `WORKVAYA: ${params.title}. ${params.body}`,
        params.orderRef,
      );
      dispatched.push('SMS');
    }

    if (params.plan.push && prefs.pushOrders) {
      const pushRes = await this.pushProvider.send({
        userId: user.id,
        title: params.title,
        body: params.body,
        eventType: params.eventType,
        orderRef: params.orderRef,
      });
      await this.logsService.record({
        userId: user.id,
        orderRef: params.orderRef,
        channel: NotificationChannel.PUSH,
        provider: pushRes.provider,
        eventType: params.eventType,
        recipient: user.id,
        subject: params.title,
        status: pushRes.status,
        lastError: pushRes.error,
        providerMessageId: pushRes.providerMessageId,
      });
      dispatched.push('PUSH');
    }

    return { userId: user.id, dispatched };
  }

  async dispatchOrderEvent(input: DispatchOrderEventInput) {
    const entry = ORDER_EVENT_MATRIX[input.eventType];
    const results = [];
    results.push(
      await this.dispatchRecipientPlan({
        userId: input.customerId,
        orderRef: input.orderRef,
        eventType: input.eventType,
        title: entry.customerTitle,
        body: entry.customerBody(input.orderRef),
        plan: entry.customer,
      }),
    );

    if (input.partnerId) {
      results.push(
        await this.dispatchRecipientPlan({
          userId: input.partnerId,
          orderRef: input.orderRef,
          eventType: input.eventType,
          title: entry.partnerTitle,
          body: entry.partnerBody(input.orderRef),
          plan: entry.partner,
        }),
      );
    }

    return {
      orderRef: input.orderRef,
      eventType: input.eventType,
      results,
    };
  }
}
