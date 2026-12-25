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
  val channel: String // EMAIL, PHONE_OTP, GOOGLE
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponseDto(
  val accessToken: String,
  val userId: String,
  val workVayaId: String,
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


