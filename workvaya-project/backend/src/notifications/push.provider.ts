import { DeliveryStatus } from '@prisma/client';

export interface PushMessage {
  userId: string;
  title: string;
  body: string;
  eventType: string;
  orderRef?: string;
}

export interface PushDeliveryResult {
  provider: string;
  status: DeliveryStatus;
  providerMessageId?: string;
  error?: string;
}

export const PUSH_PROVIDER = Symbol('PUSH_PROVIDER');

export interface PushProvider {
  readonly name: string;
  send(message: PushMessage): Promise<PushDeliveryResult>;
}

export class UnconfiguredPushProvider implements PushProvider {
  readonly name = 'FCM_UNCONFIGURED';

  async send(): Promise<PushDeliveryResult> {
    return {
      provider: this.name,
      status: DeliveryStatus.SKIPPED_UNCONFIGURED,
      error: 'FCM credentials (FCM_SERVER_KEY) are not configured.',
    };
  }
}

/**
 * Firebase Cloud Messaging (FCM) interface stub.
 * Wire service-account HTTP v1 OAuth credentials in production deployment.
 */
export class FcmPushProvider implements PushProvider {
  readonly name = 'FCM';

  async send(): Promise<PushDeliveryResult> {
    const key = process.env.FCM_SERVER_KEY?.trim();
    if (!key) {
      return {
        provider: this.name,
        status: DeliveryStatus.SKIPPED_UNCONFIGURED,
        error: 'FCM_SERVER_KEY is not configured.',
      };
    }
    return {
      provider: this.name,
      status: DeliveryStatus.SKIPPED_UNCONFIGURED,
      error: 'FCM HTTP v1 service-account device-token registry pending deployment.',
    };
  }
}

export function createConfiguredPushProvider(): PushProvider {
  if (process.env.FCM_SERVER_KEY?.trim()) {
    return new FcmPushProvider();
  }
  return new UnconfiguredPushProvider();
}
