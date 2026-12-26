export enum OrderEventType {
  NEW_BOOKING = 'NEW_BOOKING',
  ORDER_ACCEPTED = 'ORDER_ACCEPTED',
  ORDER_REJECTED = 'ORDER_REJECTED',
  SERVICE_STARTED = 'SERVICE_STARTED',
  SERVICE_COMPLETED = 'SERVICE_COMPLETED',
  PAYMENT_SUCCESS = 'PAYMENT_SUCCESS',
  ORDER_CANCELLED = 'ORDER_CANCELLED',
  REFUND_ISSUED = 'REFUND_ISSUED',
}

export interface ChannelPlan {
  email: boolean;
  sms: boolean;
  push: boolean;
  inApp: boolean;
}

export interface OrderEventMatrixEntry {
  customerTitle: string;
  customerBody: (orderRef: string) => string;
  customer: ChannelPlan;
  partnerTitle: string;
  partnerBody: (orderRef: string) => string;
  partner: ChannelPlan;
}

/**
 * Exact 8-event Customer & Service Partner notification matrix.
 */
export const ORDER_EVENT_MATRIX: Record<OrderEventType, OrderEventMatrixEntry> = {
  [OrderEventType.NEW_BOOKING]: {
    customerTitle: 'Booking received',
    customerBody: (ref) => `Your WORKVAYA booking ${ref} has been placed and sent to the service partner.`,
    customer: { email: true, sms: false, push: false, inApp: true },
    partnerTitle: 'New booking request',
    partnerBody: (ref) => `You received a new booking request ${ref}. Please accept or reject it promptly.`,
    partner: { email: true, sms: true, push: true, inApp: true },
  },
  [OrderEventType.ORDER_ACCEPTED]: {
    customerTitle: 'Booking accepted',
    customerBody: (ref) => `Your service partner accepted booking ${ref}.`,
    customer: { email: true, sms: true, push: true, inApp: true },
    partnerTitle: 'Order confirmed',
    partnerBody: (ref) => `You accepted booking ${ref}.`,
    partner: { email: false, sms: false, push: false, inApp: true },
  },
  [OrderEventType.ORDER_REJECTED]: {
    customerTitle: 'Booking declined',
    customerBody: (ref) => `Your booking ${ref} could not be accepted by the partner. Please choose another slot or partner.`,
    customer: { email: true, sms: true, push: true, inApp: true },
    partnerTitle: 'Order declined',
    partnerBody: (ref) => `Booking ${ref} was marked as declined.`,
    partner: { email: false, sms: false, push: false, inApp: true },
  },
  [OrderEventType.SERVICE_STARTED]: {
    customerTitle: 'Service started',
    customerBody: (ref) => `Your service for booking ${ref} has started.`,
    customer: { email: false, sms: true, push: true, inApp: true },
    partnerTitle: 'Job in progress',
    partnerBody: (ref) => `Booking ${ref} is now in progress.`,
    partner: { email: false, sms: false, push: false, inApp: true },
  },
  [OrderEventType.SERVICE_COMPLETED]: {
    customerTitle: 'Service completed',
    customerBody: (ref) => `Booking ${ref} is marked complete. View your receipt or share feedback in WORKVAYA.`,
    customer: { email: true, sms: false, push: true, inApp: true },
    partnerTitle: 'Job completed',
    partnerBody: (ref) => `Booking ${ref} has been completed successfully.`,
    partner: { email: true, sms: false, push: false, inApp: true },
  },
  [OrderEventType.PAYMENT_SUCCESS]: {
    customerTitle: 'Payment successful',
    customerBody: (ref) => `Your payment receipt for ${ref} is ready.`,
    customer: { email: true, sms: true, push: false, inApp: true },
    partnerTitle: 'Payment received',
    partnerBody: (ref) => `Payment for booking ${ref} has been confirmed.`,
    partner: { email: true, sms: false, push: true, inApp: true },
  },
  [OrderEventType.ORDER_CANCELLED]: {
    customerTitle: 'Booking cancelled',
    customerBody: (ref) => `Booking ${ref} has been cancelled. Check the app for any applicable refund status.`,
    customer: { email: true, sms: true, push: true, inApp: true },
    partnerTitle: 'Booking cancelled',
    partnerBody: (ref) => `Booking ${ref} has been cancelled.`,
    partner: { email: true, sms: true, push: true, inApp: true },
  },
  [OrderEventType.REFUND_ISSUED]: {
    customerTitle: 'Refund processed',
    customerBody: (ref) => `A refund has been initiated for ${ref}. It will appear in your original payment method per bank timelines.`,
    customer: { email: true, sms: true, push: false, inApp: true },
    partnerTitle: 'Refund adjustment',
    partnerBody: (ref) => `A refund adjustment was recorded for booking ${ref}.`,
    partner: { email: true, sms: false, push: false, inApp: true },
  },
};
