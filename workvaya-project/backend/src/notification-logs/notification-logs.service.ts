import {
  BadRequestException,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import { DeliveryStatus, NotificationChannel } from '@prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import { maskRecipient } from '../common/auth-session.util';

export interface RecordNotificationLogInput {
  userId?: string | null;
  orderRef?: string | null;
  channel: NotificationChannel;
  provider: string;
  eventType: string;
  recipient: string;
  subject?: string | null;
  status: DeliveryStatus;
  lastError?: string | null;
  providerMessageId?: string | null;
}

@Injectable()
export class NotificationLogsService {
  constructor(private readonly prisma: PrismaService) {}

  async record(input: RecordNotificationLogInput) {
    return this.prisma.notificationLog.create({
      data: {
        userId: input.userId ?? null,
        orderRef: input.orderRef ?? null,
        channel: input.channel,
        provider: input.provider,
        eventType: input.eventType,
        recipientMasked: maskRecipient(input.channel, input.recipient),
        subject: input.subject ?? null,
        status: input.status,
        attempts: 1,
        lastError: input.lastError ?? null,
        providerMessageId: input.providerMessageId ?? null,
      },
    });
  }

  async listForUser(userId: string, limit = 50) {
    const safeLimit = Math.min(Math.max(1, limit), 100);
    return this.prisma.notificationLog.findMany({
      where: { userId },
      orderBy: { createdAt: 'desc' },
      take: safeLimit,
    });
  }

  async listAll(status?: DeliveryStatus, channel?: NotificationChannel, limit = 100) {
    const safeLimit = Math.min(Math.max(1, limit), 200);
    const where: Record<string, unknown> = {};
    if (status) where.status = status;
    if (channel) where.channel = channel;
    return this.prisma.notificationLog.findMany({
      where,
      orderBy: { createdAt: 'desc' },
      take: safeLimit,
    });
  }

  async markRetryAttempt(logId: string, actorId: string) {
    const existing = await this.prisma.notificationLog.findUnique({ where: { id: logId } });
    if (!existing) throw new NotFoundException('Notification log not found.');
    if (existing.status === DeliveryStatus.DELIVERED || existing.status === DeliveryStatus.SENT) {
      throw new BadRequestException('Already delivered/sent notifications cannot be retried.');
    }
    const updated = await this.prisma.notificationLog.update({
      where: { id: logId },
      data: {
        attempts: existing.attempts + 1,
        status: DeliveryStatus.QUEUED,
        lastError: existing.lastError ? `Queued for retry (previous: ${existing.lastError})` : 'Queued for retry',
      },
    });
    await this.prisma.auditLog.create({
      data: {
        actorId,
        action: 'NOTIFICATION_RETRY_QUEUED',
        targetRef: logId,
        metadata: { channel: existing.channel, eventType: existing.eventType, attempt: updated.attempts },
      },
    });
    return updated;
  }
}
