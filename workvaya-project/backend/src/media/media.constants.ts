import { MediaPurpose, MediaVisibility } from '@prisma/client';

export const ALLOWED_IMAGE_MIMES = new Set(['image/jpeg', 'image/png', 'image/webp']);

export const MAX_BYTES_BY_PURPOSE: Record<MediaPurpose, number> = {
  PROFILE_AVATAR: 5 * 1024 * 1024,
  BUSINESS_LOGO: 8 * 1024 * 1024,
  PRODUCT_LISTING: 8 * 1024 * 1024,
  VEHICLE_CONDITION: 10 * 1024 * 1024,
  PROPERTY_TRAVEL: 10 * 1024 * 1024,
  WORKPLACE_JOB: 8 * 1024 * 1024,
  PORTFOLIO_ITEM: 10 * 1024 * 1024,
  COURSE_MATERIAL: 10 * 1024 * 1024,
  VENUE_EVENT: 10 * 1024 * 1024,
  SERVICE_BEFORE: 10 * 1024 * 1024,
  SERVICE_AFTER: 10 * 1024 * 1024,
  REPAIR_EVIDENCE: 10 * 1024 * 1024,
  DELIVERY_PICKUP: 10 * 1024 * 1024,
  DELIVERY_DROPOFF: 10 * 1024 * 1024,
  WORK_COMPLETION: 10 * 1024 * 1024,
  BOOKING_REFERENCE: 10 * 1024 * 1024,
  CHAT_ATTACHMENT: 10 * 1024 * 1024,
  INCIDENT_REPORT: 15 * 1024 * 1024,
  RETURN_DISPUTE: 15 * 1024 * 1024,
  VERIFICATION_DOC: 15 * 1024 * 1024,
  HEALTHCARE_PRIVATE: 10 * 1024 * 1024,
};

export const RETENTION_DAYS_BY_PURPOSE: Record<MediaPurpose, number> = {
  PROFILE_AVATAR: 3650,
  BUSINESS_LOGO: 1825,
  PRODUCT_LISTING: 1825,
  VEHICLE_CONDITION: 365,
  PROPERTY_TRAVEL: 1825,
  WORKPLACE_JOB: 1095,
  PORTFOLIO_ITEM: 1825,
  COURSE_MATERIAL: 1825,
  VENUE_EVENT: 1095,
  SERVICE_BEFORE: 730,
  SERVICE_AFTER: 730,
  REPAIR_EVIDENCE: 730,
  DELIVERY_PICKUP: 730,
  DELIVERY_DROPOFF: 730,
  WORK_COMPLETION: 730,
  BOOKING_REFERENCE: 365,
  CHAT_ATTACHMENT: 365,
  INCIDENT_REPORT: 1095,
  RETURN_DISPUTE: 1095,
  VERIFICATION_DOC: 1825,
  HEALTHCARE_PRIVATE: 2555,
};

/**
 * Forces sensitive purposes into private/restricted visibility buckets so private evidence,
 * verification docs, and healthcare images can never accidentally become public.
 */
export function enforceMediaVisibility(
  purpose: MediaPurpose,
  requested?: MediaVisibility,
): MediaVisibility {
  switch (purpose) {
    case MediaPurpose.INCIDENT_REPORT:
    case MediaPurpose.RETURN_DISPUTE:
    case MediaPurpose.DELIVERY_PICKUP:
    case MediaPurpose.DELIVERY_DROPOFF:
      return MediaVisibility.PRIVATE_EVIDENCE;
    case MediaPurpose.VERIFICATION_DOC:
      return MediaVisibility.RESTRICTED_DOCUMENT;
    case MediaPurpose.HEALTHCARE_PRIVATE:
      return MediaVisibility.RESTRICTED_HEALTHCARE;
    case MediaPurpose.SERVICE_BEFORE:
    case MediaPurpose.SERVICE_AFTER:
    case MediaPurpose.REPAIR_EVIDENCE:
    case MediaPurpose.WORK_COMPLETION:
    case MediaPurpose.BOOKING_REFERENCE:
    case MediaPurpose.CHAT_ATTACHMENT:
    case MediaPurpose.VEHICLE_CONDITION:
      return MediaVisibility.SCOPED_TRANSACTION;
    default:
      return requested === MediaVisibility.PUBLIC_PROFILE
        ? MediaVisibility.PUBLIC_PROFILE
        : requested ?? MediaVisibility.PUBLIC_PROFILE;
  }
}

/**
 * Validates actual file magic bytes so spoofed MIME types/extensions are rejected server-side.
 */
export function sniffImageMime(buffer: Buffer): string | null {
  if (!buffer || buffer.length < 12) return null;
  if (buffer[0] === 0xff && buffer[1] === 0xd8 && buffer[2] === 0xff) {
    return 'image/jpeg';
  }
  const pngSig = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
  if (buffer.subarray(0, 8).equals(pngSig)) {
    return 'image/png';
  }
  if (
    buffer.subarray(0, 4).toString('ascii') === 'RIFF' &&
    buffer.subarray(8, 12).toString('ascii') === 'WEBP'
  ) {
    return 'image/webp';
  }
  return null;
}

export function extForMime(mime: string): string {
  switch (mime) {
    case 'image/png':
      return 'png';
    case 'image/webp':
      return 'webp';
    default:
      return 'jpg';
  }
}
