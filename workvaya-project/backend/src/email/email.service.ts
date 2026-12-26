import { Inject, Injectable } from '@nestjs/common';
import { NotificationChannel } from '@prisma/client';
import { NotificationLogsService } from '../notification-logs/notification-logs.service';
import { EMAIL_PROVIDER, EmailDeliveryResult, EmailProvider } from './email.provider';
import {
  renderEmailVerificationTemplate,
  renderOrderEventTemplate,
  renderPasswordChangedAlertTemplate,
  renderPasswordResetLinkTemplate,
  renderPasswordResetOtpTemplate,
} from './email.templates';

@Injectable()
export class EmailService {
  constructor(
    @Inject(EMAIL_PROVIDER) private readonly provider: EmailProvider,
    private readonly logs: NotificationLogsService,
  ) {}

  private async dispatch(
    userId: string | null,
    to: string,
    eventType: string,
    rendered: { subject: string; text: string; html: string },
    orderRef?: string | null,
  ): Promise<EmailDeliveryResult> {
    const result = await this.provider.send({
      to,
      subject: rendered.subject,
      text: rendered.text,
      html: rendered.html,
      eventType,
    });
    await this.logs.record({
      userId,
      orderRef: orderRef ?? null,
      channel: NotificationChannel.EMAIL,
      provider: result.provider,
      eventType,
      recipient: to,
      subject: rendered.subject,
      status: result.status,
      lastError: result.error,
      providerMessageId: result.providerMessageId,
    });
    return result;
  }

  async sendEmailVerificationOtp(userId: string | null, to: string, name: string, otpCode: string, ttlMinutes: number) {
    return this.dispatch(userId, to, 'EMAIL_VERIFICATION', renderEmailVerificationTemplate(name, otpCode, ttlMinutes));
  }

  async sendPasswordResetLink(userId: string, to: string, name: string, resetUrl: string, ttlMinutes: number) {
    return this.dispatch(userId, to, 'PASSWORD_RESET_LINK', renderPasswordResetLinkTemplate(name, resetUrl, ttlMinutes));
  }

  async sendPasswordResetOtp(userId: string, to: string, name: string, otpCode: string, ttlMinutes: number) {
    return this.dispatch(userId, to, 'PASSWORD_RESET_OTP', renderPasswordResetOtpTemplate(name, otpCode, ttlMinutes));
  }

  async sendPasswordChangedAlert(userId: string, to: string, name: string, timestampIso: string) {
    return this.dispatch(userId, to, 'PASSWORD_CHANGED_SECURITY_ALERT', renderPasswordChangedAlertTemplate(name, timestampIso));
  }

  async sendOrderEventEmail(
    userId: string,
    to: string,
    eventType: string,
    title: string,
    body: string,
    orderRef?: string,
  ) {
    return this.dispatch(userId, to, eventType, renderOrderEventTemplate(title, body, orderRef), orderRef);
  }
}
