import { Inject, Injectable } from '@nestjs/common';
import { NotificationChannel } from '@prisma/client';
import { NotificationLogsService } from '../notification-logs/notification-logs.service';
import { SMS_PROVIDER, SmsDeliveryResult, SmsProvider } from './sms.provider';

@Injectable()
export class SmsService {
  constructor(
    @Inject(SMS_PROVIDER) private readonly provider: SmsProvider,
    private readonly logs: NotificationLogsService,
  ) {}

  private async dispatch(
    userId: string | null,
    to: string,
    eventType: string,
    body: string,
    templateKey: 'OTP' | 'ORDER_UPDATE' | 'SECURITY_ALERT',
    otpCode?: string,
    orderRef?: string | null,
  ): Promise<SmsDeliveryResult> {
    const result = await this.provider.send({
      to,
      body,
      eventType,
      templateKey,
      otpCode,
    });
    await this.logs.record({
      userId,
      orderRef: orderRef ?? null,
      channel: NotificationChannel.SMS,
      provider: result.provider,
      eventType,
      recipient: to,
      subject: null,
      status: result.status,
      lastError: result.error,
      providerMessageId: result.providerMessageId,
    });
    return result;
  }

  async sendOtp(
    userId: string | null,
    to: string,
    purposeLabel: string,
    otpCode: string,
    ttlMinutes: number,
  ) {
    return this.dispatch(
      userId,
      to,
      `OTP_${purposeLabel}`,
      `WORKVAYA: Your ${purposeLabel} code is ${otpCode}. Valid for ${ttlMinutes} minutes. Do not share this code.`,
      'OTP',
      otpCode,
    );
  }

  async sendSecurityAlert(userId: string, to: string, body: string) {
    return this.dispatch(userId, to, 'PASSWORD_CHANGED_SECURITY_ALERT', body, 'SECURITY_ALERT');
  }

  async sendOrderUpdate(userId: string, to: string, eventType: string, body: string, orderRef?: string) {
    return this.dispatch(userId, to, eventType, body, 'ORDER_UPDATE', undefined, orderRef);
  }
}
