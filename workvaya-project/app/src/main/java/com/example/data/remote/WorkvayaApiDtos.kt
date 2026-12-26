package com.example.data.remote

import com.squareup.moshi.JsonClass

/**
 * Strongly typed REST DTOs matching WORKVAYA /api/v1/ contract.
 * Never embeds server secrets, raw passwords in logs, or direct DB credentials.
 */

@JsonClass(generateAdapter = true)
data class HealthResponseDto(
  val status: String,
  val database: String,
  val version: String
)

@JsonClass(generateAdapter = true)
data class LoginRequestDto(
  val identifier: String,
  val channel: String, // EMAIL, PHONE_OTP
  val password: String? = null
)

@JsonClass(generateAdapter = true)
data class GoogleAuthRequestDto(
  val idToken: String
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponseDto(
  val accessToken: String,
  val userId: String,
  val workVayaId: String,
  val email: String? = null,
  val name: String? = null,
  val accountType: String, // CUSTOMER, PARTNER, PLATFORM_STAFF
  val partnerCapabilities: List<String> = emptyList(),
  val staffProfile: String = "",
  val expiresAtEpochSec: Long
)

@JsonClass(generateAdapter = true)
data class CategoryDto(
  val id: String,
  val slug: String,
  val name: String,
  val workflowType: String,
  val active: Boolean
)

@JsonClass(generateAdapter = true)
data class CartCheckoutRequestDto(
  val addressId: String,
  val pinCode: String,
  val couponCode: String? = null,
  val items: List<CartLineDto>
)

@JsonClass(generateAdapter = true)
data class CartLineDto(
  val offerId: String,
  val variant: String,
  val quantity: Int
)

@JsonClass(generateAdapter = true)
data class TransactionResponseDto(
  val transactionId: String,
  val kind: String,
  val subtotal: Double,
  val gstAmount: Double,
  val discount: Double,
  val totalPaid: Double,
  val status: String,
  val paymentStatus: String
)

@JsonClass(generateAdapter = true)
data class ServiceBookingRequestDto(
  val categoryId: String,
  val serviceName: String,
  val addressLabel: String,
  val baseAmount: Double,
  val workflowType: String
)

@JsonClass(generateAdapter = true)
data class PaymentVerifyRequestDto(
  val transactionId: String,
  val gatewayOrderId: String,
  val gatewayPaymentId: String,
  val gatewaySignature: String
)

@JsonClass(generateAdapter = true)
data class PaymentVerifyResponseDto(
  val verified: Boolean,
  val paymentStatus: String,
  val auditLogId: String
)

@JsonClass(generateAdapter = true)
data class AdminFlagToggleRequestDto(
  val key: String,
  val enabled: Boolean
)

@JsonClass(generateAdapter = true)
data class AdminFlagResponseDto(
  val key: String,
  val enabled: Boolean,
  val auditLogId: String
)

@JsonClass(generateAdapter = true)
data class MediaMetadataDto(
  val id: String,
  val ownerId: String,
  val entityRef: String,
  val purpose: String,
  val visibility: String,
  val categoryId: String? = null,
  val originalName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val widthPx: Int = 0,
  val heightPx: Int = 0,
  val sha256Hash: String,
  val status: String,
  val retentionUntil: String? = null,
  val createdAt: String
)

@JsonClass(generateAdapter = true)
data class MediaSignedUrlResponseDto(
  val mediaId: String,
  val url: String,
  val thumbnailUrl: String? = null,
  val expiresAtEpochSec: Long
)

@JsonClass(generateAdapter = true)
data class MediaDeleteResponseDto(
  val mediaId: String,
  val deleted: Boolean,
  val auditLogId: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdateProfilePhotoRequestDto(
  val mediaId: String?
)

@JsonClass(generateAdapter = true)
data class StorageReadinessDto(
  val mode: String,
  val writable: Boolean,
  val bucketConfigured: Boolean
)

@JsonClass(generateAdapter = true)
data class HealthReadinessResponseDto(
  val status: String,
  val database: String,
  val storage: StorageReadinessDto,
  val redis: String,
  val version: String
)

@JsonClass(generateAdapter = true)
data class AuthMeResponseDto(
  val userId: String,
  val workVayaId: String,
  val name: String,
  val accountType: String,
  val partnerCapabilities: List<String> = emptyList(),
  val staffProfile: String = "",
  val avatarMediaId: String? = null,
  val avatarUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class PublicProfileResponseDto(
  val userId: String,
  val workVayaId: String,
  val name: String,
  val accountType: String,
  val partnerCapabilities: List<String> = emptyList(),
  val avatarUrl: String? = null
)

// ---------------- Account Recovery, OTP & Notifications ----------------

@JsonClass(generateAdapter = true)
data class SendOtpRequestDto(
  val recipient: String,
  val channel: String, // EMAIL | SMS
  val purpose: String  // EMAIL_VERIFY | PHONE_VERIFY | LOGIN_OTP
)

@JsonClass(generateAdapter = true)
data class SendOtpResponseDto(
  val sent: Boolean,
  val expiresAt: String? = null,
  val deliveryStatus: String? = null,
  val message: String
)

@JsonClass(generateAdapter = true)
data class VerifyOtpRequestDto(
  val recipient: String,
  val channel: String,
  val purpose: String,
  val code: String
)

@JsonClass(generateAdapter = true)
data class VerifyOtpResponseDto(
  val verified: Boolean,
  val purpose: String
)

@JsonClass(generateAdapter = true)
data class ForgotPasswordRequestDto(
  val identifier: String,
  val channel: String, // EMAIL | SMS
  val mode: String? = null // LINK | OTP
)

@JsonClass(generateAdapter = true)
data class ForgotPasswordResponseDto(
  val accepted: Boolean,
  val message: String
)

@JsonClass(generateAdapter = true)
data class VerifyRecoveryOtpRequestDto(
  val identifier: String,
  val channel: String,
  val otp: String
)

@JsonClass(generateAdapter = true)
data class VerifyRecoveryOtpResponseDto(
  val verified: Boolean,
  val resetToken: String,
  val expiresAt: String
)

@JsonClass(generateAdapter = true)
data class ResetPasswordRequestDto(
  val token: String? = null,
  val identifier: String? = null,
  val channel: String? = null,
  val otp: String? = null,
  val newPassword: String
)

@JsonClass(generateAdapter = true)
data class ResetPasswordResponseDto(
  val reset: Boolean,
  val sessionsRevoked: Int,
  val message: String
)

@JsonClass(generateAdapter = true)
data class ChangePasswordRequestDto(
  val currentPassword: String? = null,
  val newPassword: String
)

@JsonClass(generateAdapter = true)
data class InAppNotificationDto(
  val id: String,
  val userId: String,
  val orderRef: String? = null,
  val eventType: String,
  val title: String,
  val body: String,
  val isRead: Boolean,
  val createdAt: String
)

@JsonClass(generateAdapter = true)
data class NotificationListResponseDto(
  val notifications: List<InAppNotificationDto>,
  val unreadCount: Int
)

@JsonClass(generateAdapter = true)
data class NotificationPreferencesDto(
  val userId: String? = null,
  val emailOrders: Boolean? = null,
  val emailReminders: Boolean? = null,
  val emailAnnouncements: Boolean? = null,
  val smsOrders: Boolean? = null,
  val pushOrders: Boolean? = null,
  val pushReminders: Boolean? = null,
  val inAppAll: Boolean? = null,
  val securityAlertsEmail: Boolean? = null,
  val securityAlertsSms: Boolean? = null,
  val securityAlertsInApp: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class NotificationLogDto(
  val id: String,
  val orderRef: String? = null,
  val channel: String,
  val provider: String,
  val eventType: String,
  val recipientMasked: String,
  val subject: String? = null,
  val status: String,
  val attempts: Int,
  val createdAt: String
)

@JsonClass(generateAdapter = true)
data class NotificationLogsResponseDto(
  val logs: List<NotificationLogDto>
)

@JsonClass(generateAdapter = true)
data class PaymentOrderResponseDto(
  val orderId: String,
  val amountInr: Double,
  val currency: String,
  val keyId: String
)




