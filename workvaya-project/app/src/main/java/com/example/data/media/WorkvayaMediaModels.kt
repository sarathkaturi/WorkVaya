package com.example.data.media

import java.security.MessageDigest

/**
 * Shared domain purposes across the entire WORKVAYA super-app.
 * Determines privacy visibility, size limits, retention rules, and server validation.
 */
enum class MediaPurpose(
  val apiName: String,
  val displayLabel: String,
  val defaultVisibility: MediaVisibility,
  val maxSizeBytes: Long,
  val maxCount: Int,
  val retentionDays: Int,
  val allowMultipleDefault: Boolean = false
) {
  PROFILE_AVATAR("PROFILE_AVATAR", "Profile Photo", MediaVisibility.PUBLIC_PROFILE, 5L * 1024 * 1024, 1, 3650),
  BUSINESS_LOGO("BUSINESS_LOGO", "Business / Shop Photo", MediaVisibility.PUBLIC_PROFILE, 8L * 1024 * 1024, 6, 1825, true),
  PRODUCT_LISTING("PRODUCT_LISTING", "Product / Menu Photo", MediaVisibility.PUBLIC_PROFILE, 8L * 1024 * 1024, 6, 1825, true),
  VEHICLE_CONDITION("VEHICLE_CONDITION", "Vehicle & Condition Photo", MediaVisibility.SCOPED_TRANSACTION, 10L * 1024 * 1024, 4, 365, true),
  PROPERTY_TRAVEL("PROPERTY_TRAVEL", "Property / Stay Photo", MediaVisibility.PUBLIC_PROFILE, 10L * 1024 * 1024, 6, 1825, true),
  WORKPLACE_JOB("WORKPLACE_JOB", "Employer / Workplace Photo", MediaVisibility.PUBLIC_PROFILE, 8L * 1024 * 1024, 4, 1095, true),
  PORTFOLIO_ITEM("PORTFOLIO_ITEM", "Portfolio / Project Sample", MediaVisibility.PRIVATE_EVIDENCE, 10L * 1024 * 1024, 6, 1825, true),
  COURSE_MATERIAL("COURSE_MATERIAL", "Tutor / Learning Material", MediaVisibility.PUBLIC_PROFILE, 10L * 1024 * 1024, 4, 1825, true),
  VENUE_EVENT("VENUE_EVENT", "Venue / Event Photo", MediaVisibility.PUBLIC_PROFILE, 10L * 1024 * 1024, 6, 1095, true),
  SERVICE_BEFORE("SERVICE_BEFORE", "Before Work Photo", MediaVisibility.SCOPED_TRANSACTION, 10L * 1024 * 1024, 4, 730, true),
  SERVICE_AFTER("SERVICE_AFTER", "After Work Photo", MediaVisibility.SCOPED_TRANSACTION, 10L * 1024 * 1024, 4, 730, true),
  REPAIR_EVIDENCE("REPAIR_EVIDENCE", "Repair / Maintenance Evidence", MediaVisibility.SCOPED_TRANSACTION, 10L * 1024 * 1024, 4, 730, true),
  DELIVERY_PICKUP("DELIVERY_PICKUP", "Parcel Pickup Proof", MediaVisibility.PRIVATE_EVIDENCE, 10L * 1024 * 1024, 3, 730, true),
  DELIVERY_DROPOFF("DELIVERY_DROPOFF", "Delivery Drop-off Proof", MediaVisibility.PRIVATE_EVIDENCE, 10L * 1024 * 1024, 3, 730, true),
  WORK_COMPLETION("WORK_COMPLETION", "Work Completion Photo", MediaVisibility.SCOPED_TRANSACTION, 10L * 1024 * 1024, 4, 730, true),
  BOOKING_REFERENCE("BOOKING_REFERENCE", "Booking Reference Photo", MediaVisibility.SCOPED_TRANSACTION, 10L * 1024 * 1024, 4, 365, true),
  CHAT_ATTACHMENT("CHAT_ATTACHMENT", "Chat Photo", MediaVisibility.SCOPED_TRANSACTION, 10L * 1024 * 1024, 4, 365, true),
  INCIDENT_REPORT("INCIDENT_REPORT", "Incident Evidence", MediaVisibility.PRIVATE_EVIDENCE, 15L * 1024 * 1024, 4, 1095, true),
  RETURN_DISPUTE("RETURN_DISPUTE", "Return / Dispute Evidence", MediaVisibility.PRIVATE_EVIDENCE, 15L * 1024 * 1024, 4, 1095, true),
  VERIFICATION_DOC("VERIFICATION_DOC", "Verification Document", MediaVisibility.RESTRICTED_DOCUMENT, 15L * 1024 * 1024, 2, 1825, true),
  HEALTHCARE_PRIVATE("HEALTHCARE_PRIVATE", "Private Healthcare Image", MediaVisibility.RESTRICTED_HEALTHCARE, 10L * 1024 * 1024, 3, 2555, true)
}

/**
 * Privacy classification — private evidence, healthcare images, and documents
 * are NEVER exposed on public profiles.
 */
enum class MediaVisibility(val label: String, val isPublicSafe: Boolean) {
  PUBLIC_PROFILE("Public Listing / Profile", true),
  SCOPED_TRANSACTION("Booking / Chat Participants Only", false),
  PRIVATE_EVIDENCE("Private Evidence • Restricted", false),
  RESTRICTED_DOCUMENT("Sensitive Document • Private", false),
  RESTRICTED_HEALTHCARE("Healthcare • Strict Privacy", false)
}

enum class MediaUploadState(val label: String) {
  LOCAL_READY("Saved on device"),
  UPLOADING("Uploading..."),
  UPLOADED("Synced"),
  FAILED_RETRYABLE("Upload pending — tap Retry")
}

data class MediaAttachment(
  val id: String,
  val ownerUserId: String,
  val entityRef: String,
  val purpose: MediaPurpose,
  val visibility: MediaVisibility = purpose.defaultVisibility,
  val categoryId: String? = null,
  val localPath: String,
  val thumbnailPath: String,
  val fileName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val widthPx: Int = 0,
  val heightPx: Int = 0,
  val rotationDegrees: Int = 0,
  val cropSquare: Boolean = false,
  val sha256Hex: String = "",
  val remoteMediaId: String? = null,
  val uploadState: MediaUploadState = MediaUploadState.LOCAL_READY,
  val uploadProgress: Float = 0f,
  val errorMessage: String? = null,
  val consentConfirmed: Boolean = true,
  val aiAnalysisRequested: Boolean = false,
  val createdAtMs: Long = System.currentTimeMillis()
) {
  val isLockedForRetention: Boolean
    get() = purpose !in listOf(MediaPurpose.PORTFOLIO_ITEM, MediaPurpose.PROFILE_AVATAR) && visibility == MediaVisibility.PRIVATE_EVIDENCE && uploadState == MediaUploadState.UPLOADED
}

object MediaValidationRules {
  val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp")

  /**
   * Validates magic bytes to reject spoofed file extensions or non-image payloads.
   */
  fun sniffImageMimeType(headerBytes: ByteArray): String? {
    if (headerBytes.size < 12) return null
    // JPEG: FF D8 FF
    if ((headerBytes[0].toInt() and 0xFF) == 0xFF &&
      (headerBytes[1].toInt() and 0xFF) == 0xD8 &&
      (headerBytes[2].toInt() and 0xFF) == 0xFF
    ) {
      return "image/jpeg"
    }
    // PNG: 89 50 4E 47 0D 0A 1A 0A
    val pngSig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    if (headerBytes.copyOfRange(0, 8).contentEquals(pngSig)) {
      return "image/png"
    }
    // WebP: RIFF....WEBP
    val isRiff = headerBytes[0] == 'R'.code.toByte() &&
      headerBytes[1] == 'I'.code.toByte() &&
      headerBytes[2] == 'F'.code.toByte() &&
      headerBytes[3] == 'F'.code.toByte()
    val isWebp = headerBytes[8] == 'W'.code.toByte() &&
      headerBytes[9] == 'E'.code.toByte() &&
      headerBytes[10] == 'B'.code.toByte() &&
      headerBytes[11] == 'P'.code.toByte()
    if (isRiff && isWebp) {
      return "image/webp"
    }
    return null
  }

  fun validateUpload(
    mimeType: String,
    sizeBytes: Long,
    headerBytes: ByteArray?,
    purpose: MediaPurpose
  ): Result<String> {
    if (mimeType !in ALLOWED_MIME_TYPES) {
      return Result.failure(IllegalArgumentException("Unsupported image format ($mimeType). Use JPEG, PNG, or WebP."))
    }
    if (sizeBytes <= 0L) {
      return Result.failure(IllegalArgumentException("Selected image file is empty."))
    }
    if (sizeBytes > purpose.maxSizeBytes) {
      val maxMb = purpose.maxSizeBytes / (1024 * 1024)
      return Result.failure(IllegalArgumentException("Image exceeds ${maxMb} MB limit for ${purpose.displayLabel}."))
    }
    if (headerBytes != null) {
      val sniffed = sniffImageMimeType(headerBytes)
      if (sniffed == null || sniffed !in ALLOWED_MIME_TYPES) {
        return Result.failure(IllegalArgumentException("File content does not match a valid image format."))
      }
    }
    return Result.success(mimeType)
  }

  fun enforceSafeVisibility(purpose: MediaPurpose, requested: MediaVisibility): MediaVisibility {
    return when (purpose) {
      MediaPurpose.INCIDENT_REPORT,
      MediaPurpose.RETURN_DISPUTE,
      MediaPurpose.DELIVERY_PICKUP,
      MediaPurpose.DELIVERY_DROPOFF -> MediaVisibility.PRIVATE_EVIDENCE
      MediaPurpose.VERIFICATION_DOC -> MediaVisibility.RESTRICTED_DOCUMENT
      MediaPurpose.HEALTHCARE_PRIVATE -> MediaVisibility.RESTRICTED_HEALTHCARE
      else -> requested
    }
  }

  fun canViewerAccess(
    attachment: MediaAttachment,
    viewerUserId: String,
    isPlatformStaff: Boolean,
    isTransactionParticipant: Boolean = false
  ): Boolean {
    if (attachment.visibility.isPublicSafe) return true
    if (attachment.ownerUserId == viewerUserId) return true
    return when (attachment.visibility) {
      MediaVisibility.SCOPED_TRANSACTION -> isTransactionParticipant || isPlatformStaff
      MediaVisibility.PRIVATE_EVIDENCE -> isTransactionParticipant || isPlatformStaff
      MediaVisibility.RESTRICTED_DOCUMENT -> isPlatformStaff
      MediaVisibility.RESTRICTED_HEALTHCARE -> isTransactionParticipant // strict patient-provider only; general staff denied
      MediaVisibility.PUBLIC_PROFILE -> true
    }
  }

  fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }

  /**
   * Maps each of the 14 canonical WORKVAYA categories to its recommended media purpose & hint.
   */
  fun purposeForCategory(categoryId: String): Pair<MediaPurpose, String> = when (categoryId) {
    "cat_transport" -> MediaPurpose.VEHICLE_CONDITION to "Attach vehicle, luggage, or ride condition photos (optional)"
    "cat_food" -> MediaPurpose.PRODUCT_LISTING to "Share dish reference, allergy note, or menu photos"
    "cat_grocery" -> MediaPurpose.PRODUCT_LISTING to "Attach grocery list or brand reference photo"
    "cat_delivery" -> MediaPurpose.DELIVERY_PICKUP to "Capture parcel condition before pickup (private evidence)"
    "cat_shopping" -> MediaPurpose.PRODUCT_LISTING to "Attach product style, size, or reference photo"
    "cat_home" -> MediaPurpose.SERVICE_BEFORE to "Share work area, damage, or appliance photos for accurate quotes"
    "cat_wellness" -> MediaPurpose.BOOKING_REFERENCE to "Share style, grooming, or pet care reference photo"
    "cat_travel" -> MediaPurpose.PROPERTY_TRAVEL to "Attach itinerary, luggage, or property reference photo"
    "cat_jobs" -> MediaPurpose.WORKPLACE_JOB to "Attach workplace, resume snapshot, or site photo"
    "cat_freelance" -> MediaPurpose.PORTFOLIO_ITEM to "Share project brief, mockup, or portfolio samples"
    "cat_education" -> MediaPurpose.COURSE_MATERIAL to "Attach assignment page or learning material photo"
    "cat_healthcare" -> MediaPurpose.HEALTHCARE_PRIVATE to "Private clinic or prescription attachment (strictly confidential)"
    "cat_events" -> MediaPurpose.VENUE_EVENT to "Share venue layout, decor, or event reference photos"
    "cat_business" -> MediaPurpose.BUSINESS_LOGO to "Attach site, equipment, or company service photos"
    else -> MediaPurpose.BOOKING_REFERENCE to "Attach optional reference photos"
  }
}
