import { DeliveryStatus } from '@prisma/client';

export interface SmsMessage {
  to: string;
  body: string;
  eventType: string;
  templateKey?: 'OTP' | 'ORDER_UPDATE' | 'SECURITY_ALERT';
  otpCode?: string;
}

export interface SmsDeliveryResult {
  provider: string;
  status: DeliveryStatus;
  providerMessageId?: string;
  error?: string;
}

export const SMS_PROVIDER = Symbol('SMS_PROVIDER');

export interface SmsProvider {
  readonly name: string;
  send(message: SmsMessage): Promise<SmsDeliveryResult>;
}

export class UnconfiguredSmsProvider implements SmsProvider {
  readonly name = 'UNCONFIGURED';

  async send(): Promise<SmsDeliveryResult> {
    return {
      provider: this.name,
      status: DeliveryStatus.SKIPPED_UNCONFIGURED,
      error: 'SMS provider credentials (MSG91_AUTH_KEY or TWOFACTOR_API_KEY) are not configured.',
    };
  }
}

/**
 * MSG91 India-first DLT-compatible SMS/OTP adapter.
 */
export class Msg91SmsProvider implements SmsProvider {
  readonly name = 'MSG91';

  async send(message: SmsMessage): Promise<SmsDeliveryResult> {
    const authKey = process.env.MSG91_AUTH_KEY?.trim();
    const senderId = process.env.MSG91_SENDER_ID?.trim() || 'WRKVYA';
    const templateId =
      message.templateKey === 'OTP'
        ? process.env.MSG91_TEMPLATE_ID_OTP?.trim()
        : process.env.MSG91_TEMPLATE_ID_ORDER?.trim();

    if (!authKey || !templateId) {
      return {
        provider: this.name,
        status: DeliveryStatus.SKIPPED_UNCONFIGURED,
        error: 'MSG91_AUTH_KEY or DLT template ID is not configured.',
      };
    }

    try {
      const mobileDigits = message.to.replace(/[^\d]/g, '');
      const response = await fetch('https://control.msg91.com/api/v5/flow/', {
        method: 'POST',
        headers: {
          authkey: authKey,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          template_id: templateId,
          sender: senderId,
          recipients: [
            {
              mobiles: mobileDigits,
              otp: message.otpCode,
              message: message.body,
            },
          ],
        }),
      });
      if (!response.ok) {
        return {
          provider: this.name,
          status: DeliveryStatus.FAILED,
          error: `MSG91 HTTP ${response.status}`,
        };
      }
      const data = (await response.json()) as { request_id?: string };
      return {
        provider: this.name,
        status: DeliveryStatus.SENT,
        providerMessageId: data.request_id,
      };
    } catch (err) {
      return {
        provider: this.name,
        status: DeliveryStatus.FAILED,
        error: err instanceof Error ? err.message : 'MSG91 delivery error',
      };
    }
  }
}

/**
 * 2Factor.in India-first OTP/SMS adapter.
 */
export class TwoFactorSmsProvider implements SmsProvider {
  readonly name = 'TWOFACTOR';

  async send(message: SmsMessage): Promise<SmsDeliveryResult> {
    const apiKey = process.env.TWOFACTOR_API_KEY?.trim();
    if (!apiKey) {
      return {
        provider: this.name,
        status: DeliveryStatus.SKIPPED_UNCONFIGURED,
        error: 'TWOFACTOR_API_KEY is not configured.',
      };
    }
    if (message.templateKey === 'OTP' && message.otpCode) {
      try {
        const phone = encodeURIComponent(message.to.replace(/[^\d+]/g, ''));
        const otp = encodeURIComponent(message.otpCode);
        const url = `https://2factor.in/API/V1/${encodeURIComponent(apiKey)}/SMS/${phone}/${otp}`;
        const response = await fetch(url, { method: 'GET' });
        if (!response.ok) {
          return {
            provider: this.name,
            status: DeliveryStatus.FAILED,
            error: `2Factor HTTP ${response.status}`,
          };
        }
        const data = (await response.json()) as { Details?: string };
        return {
          provider: this.name,
          status: DeliveryStatus.SENT,
          providerMessageId: data.Details,
        };
      } catch (err) {
        return {
          provider: this.name,
          status: DeliveryStatus.FAILED,
          error: err instanceof Error ? err.message : '2Factor delivery error',
        };
      }
    }
    return {
      provider: this.name,
      status: DeliveryStatus.SKIPPED_UNCONFIGURED,
      error: '2Factor transactional non-OTP SMS requires DLT template setup.',
    };
  }
}

export function createConfiguredSmsProvider(): SmsProvider {
  const mode = (process.env.SMS_PROVIDER ?? '').trim().toLowerCase();
  if (mode === 'msg91' || (!mode && process.env.MSG91_AUTH_KEY?.trim())) {
    return new Msg91SmsProvider();
  }
  if (mode === 'twofactor' || (!mode && process.env.TWOFACTOR_API_KEY?.trim())) {
    return new TwoFactorSmsProvider();
  }
  return new UnconfiguredSmsProvider();
}
