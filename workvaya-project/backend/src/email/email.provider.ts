import { DeliveryStatus } from '@prisma/client';

export interface EmailMessage {
  to: string;
  subject: string;
  text: string;
  html: string;
  eventType: string;
}

export interface EmailDeliveryResult {
  provider: string;
  status: DeliveryStatus;
  providerMessageId?: string;
  error?: string;
}

export const EMAIL_PROVIDER = Symbol('EMAIL_PROVIDER');

export interface EmailProvider {
  readonly name: string;
  send(message: EmailMessage): Promise<EmailDeliveryResult>;
}

/**
 * Honest unconfigured fallback — NEVER claims an email was sent when keys are absent.
 */
export class UnconfiguredEmailProvider implements EmailProvider {
  readonly name = 'UNCONFIGURED';

  async send(): Promise<EmailDeliveryResult> {
    return {
      provider: this.name,
      status: DeliveryStatus.SKIPPED_UNCONFIGURED,
      error: 'Email provider credentials (BREVO_API_KEY or SES_REGION/SES_FROM_EMAIL) are not configured.',
    };
  }
}

/**
 * Brevo (Sendinblue) transactional email REST adapter.
 * Server-side only; reads BREVO_API_KEY from process.env.
 */
export class BrevoEmailProvider implements EmailProvider {
  readonly name = 'BREVO';

  async send(message: EmailMessage): Promise<EmailDeliveryResult> {
    const apiKey = process.env.BREVO_API_KEY?.trim();
    const fromEmail = process.env.EMAIL_FROM_ADDRESS?.trim() || 'no-reply@workvaya.in';
    const fromName = process.env.EMAIL_FROM_NAME?.trim() || 'WORKVAYA';
    if (!apiKey) {
      return {
        provider: this.name,
        status: DeliveryStatus.SKIPPED_UNCONFIGURED,
        error: 'BREVO_API_KEY is not configured.',
      };
    }

    try {
      const response = await fetch('https://api.brevo.com/v3/smtp/email', {
        method: 'POST',
        headers: {
          'api-key': apiKey,
          'Content-Type': 'application/json',
          Accept: 'application/json',
        },
        body: JSON.stringify({
          sender: { name: fromName, email: fromEmail },
          to: [{ email: message.to }],
          subject: message.subject,
          htmlContent: message.html,
          textContent: message.text,
          tags: [message.eventType],
        }),
      });
      if (!response.ok) {
        return {
          provider: this.name,
          status: DeliveryStatus.FAILED,
          error: `Brevo HTTP ${response.status}`,
        };
      }
      const data = (await response.json()) as { messageId?: string };
      return {
        provider: this.name,
        status: DeliveryStatus.SENT,
        providerMessageId: data.messageId,
      };
    } catch (err) {
      return {
        provider: this.name,
        status: DeliveryStatus.FAILED,
        error: err instanceof Error ? err.message : 'Brevo delivery error',
      };
    }
  }
}

/**
 * Amazon SES swappable adapter placeholder (uses ap-south-1 India region by default).
 * Plug in @aws-sdk/client-ses + IAM credentials in production deployment.
 */
export class SesEmailProvider implements EmailProvider {
  readonly name = 'AMAZON_SES';

  async send(): Promise<EmailDeliveryResult> {
    const region = process.env.SES_REGION?.trim();
    const fromEmail = process.env.SES_FROM_EMAIL?.trim();
    if (!region || !fromEmail) {
      return {
        provider: this.name,
        status: DeliveryStatus.SKIPPED_UNCONFIGURED,
        error: 'SES_REGION and SES_FROM_EMAIL are required for Amazon SES.',
      };
    }
    return {
      provider: this.name,
      status: DeliveryStatus.SKIPPED_UNCONFIGURED,
      error: 'Amazon SES adapter requires AWS SDK credentials & verified sender identity in production.',
    };
  }
}

export function createConfiguredEmailProvider(): EmailProvider {
  const mode = (process.env.EMAIL_PROVIDER ?? '').trim().toLowerCase();
  if (mode === 'brevo' || (!mode && process.env.BREVO_API_KEY?.trim())) {
    return new BrevoEmailProvider();
  }
  if (mode === 'ses') {
    return new SesEmailProvider();
  }
  return new UnconfiguredEmailProvider();
}
