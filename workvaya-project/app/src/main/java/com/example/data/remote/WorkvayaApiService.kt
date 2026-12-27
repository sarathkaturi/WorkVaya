package com.example.data.remote

import com.example.data.model.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Versioned REST API contract (/api/v1/) for connecting Android to the external
 * NestJS + PostgreSQL backend. Android NEVER connects directly to PostgreSQL.
 */
interface WorkvayaApiService {

  @GET("health")
  suspend fun checkHealth(): Response<HealthResponseDto>

  @GET("health/ready")
  suspend fun checkReadiness(): Response<HealthReadinessResponseDto>

  @POST("auth/login")
  suspend fun login(@Body request: LoginRequestDto): Response<AuthSessionResponseDto>

  @POST("auth/google")
  suspend fun authenticateWithGoogle(@Body request: GoogleAuthRequestDto): Response<AuthSessionResponseDto>

  @POST("auth/logout")
  suspend fun logout(): Response<Map<String, Boolean>>

  @GET("auth/me")
  suspend fun getMe(): Response<AuthMeResponseDto>

  @GET("users/{userId}/public-profile")
  suspend fun getPublicProfile(@Path("userId") userId: String): Response<PublicProfileResponseDto>

  @GET("categories")
  suspend fun getCategories(): Response<List<CategoryDto>>

  @GET("serviceability")
  suspend fun checkServiceability(@Query("pin") pinCode: String): Response<Map<String, Boolean>>

  @POST("cart/checkout")
  suspend fun checkoutCart(
    @Header("Idempotency-Key") idempotencyKey: String,
    @Body request: CartCheckoutRequestDto
  ): Response<TransactionResponseDto>

  @POST("bookings")
  suspend fun createServiceBooking(
    @Header("Idempotency-Key") idempotencyKey: String,
    @Body request: ServiceBookingRequestDto
  ): Response<TransactionResponseDto>

  @POST("payments/verify")
  suspend fun verifyPayment(
    @Body request: PaymentVerifyRequestDto
  ): Response<PaymentVerifyResponseDto>

  @PATCH("admin/flags")
  suspend fun toggleAdminFlag(
    @Body request: AdminFlagToggleRequestDto
  ): Response<AdminFlagResponseDto>

  // ---------------- Centralized Media Management ----------------

  @Multipart
  @POST("media/upload")
  suspend fun uploadMedia(
    @Part file: MultipartBody.Part,
    @Part("entityRef") entityRef: RequestBody,
    @Part("purpose") purpose: RequestBody,
    @Part("visibility") visibility: RequestBody,
    @Part("categoryId") categoryId: RequestBody? = null,
    @Part("sha256Hash") sha256Hash: RequestBody,
    @Header("Idempotency-Key") idempotencyKey: String
  ): Response<MediaMetadataDto>

  @GET("media")
  suspend fun listMedia(
    @Query("entityRef") entityRef: String? = null,
    @Query("purpose") purpose: String? = null
  ): Response<List<MediaMetadataDto>>

  @GET("media/{mediaId}/url")
  suspend fun getSignedMediaUrl(
    @Path("mediaId") mediaId: String
  ): Response<MediaSignedUrlResponseDto>

  @DELETE("media/{mediaId}")
  suspend fun deleteMedia(
    @Path("mediaId") mediaId: String
  ): Response<MediaDeleteResponseDto>

  @PATCH("media/{mediaId}/visibility")
  suspend fun updateMediaVisibility(
    @Path("mediaId") mediaId: String,
    @Body request: Map<String, Boolean>
  ): Response<Map<String, String>>

  @GET("digital-id/me")
  suspend fun getMyDigitalId(): Response<DigitalIdMeDto>

  @POST("digital-id/regenerate-token")
  suspend fun regenerateDigitalIdToken(): Response<DigitalIdTokenDto>

  @POST("digital-id/revoke")
  suspend fun revokeDigitalIdToken(): Response<Map<String, Boolean>>

  @PATCH("digital-id/privacy")
  suspend fun updateDigitalIdPrivacy(@Body request: Map<String, Boolean>): Response<Map<String, Boolean>>

  @PATCH("users/me/avatar")
  suspend fun updateProfilePhoto(
    @Body request: UpdateProfilePhotoRequestDto
  ): Response<Map<String, String>>

  // ---------------- Account Recovery, OTP & Notifications ----------------

  @POST("auth/otp/send")
  suspend fun sendOtp(@Body request: SendOtpRequestDto): Response<SendOtpResponseDto>

  @POST("auth/otp/verify")
  suspend fun verifyOtp(@Body request: VerifyOtpRequestDto): Response<VerifyOtpResponseDto>

  @POST("auth/password/forgot")
  suspend fun forgotPassword(@Body request: ForgotPasswordRequestDto): Response<ForgotPasswordResponseDto>

  @POST("auth/password/verify-otp")
  suspend fun verifyRecoveryOtp(@Body request: VerifyRecoveryOtpRequestDto): Response<VerifyRecoveryOtpResponseDto>

  @POST("auth/password/reset")
  suspend fun resetPassword(@Body request: ResetPasswordRequestDto): Response<ResetPasswordResponseDto>

  @POST("auth/password/change")
  suspend fun changePassword(@Body request: ChangePasswordRequestDto): Response<Map<String, @JvmSuppressWildcards Any>>

  @GET("notifications")
  suspend fun getNotifications(@Query("limit") limit: Int = 50): Response<NotificationListResponseDto>

  @PATCH("notifications/{id}/read")
  suspend fun markNotificationRead(@Path("id") id: String): Response<InAppNotificationDto>

  @POST("notifications/read-all")
  suspend fun markAllNotificationsRead(): Response<Map<String, Int>>

  @GET("notification-preferences")
  suspend fun getNotificationPreferences(): Response<NotificationPreferencesDto>

  @PATCH("notification-preferences")
  suspend fun updateNotificationPreferences(
    @Body request: NotificationPreferencesDto
  ): Response<NotificationPreferencesDto>

  @GET("notification-logs/me")
  suspend fun getMyNotificationLogs(@Query("limit") limit: Int = 50): Response<NotificationLogsResponseDto>

  @GET("services")
  suspend fun getServices(): Response<List<ServiceListing>>

  @POST("services")
  suspend fun createService(@Body request: Map<String, @JvmSuppressWildcards Any>): Response<ServiceListing>

  @GET("services/requirements")
  suspend fun getServiceRequirements(): Response<List<ServiceRequirement>>

  @POST("services/requirements")
  suspend fun postServiceRequirement(@Body request: Map<String, @JvmSuppressWildcards Any>): Response<ServiceRequirement>

  @GET("bookings")
  suspend fun getBookings(): Response<List<Booking>>

  @PATCH("bookings/{id}/status")
  suspend fun updateBookingStatus(@Path("id") id: String, @Body request: Map<String, String>): Response<Booking>

  @POST("payments/order")
  suspend fun createPaymentOrder(@Body request: Map<String, @JvmSuppressWildcards Any>): Response<PaymentOrderResponseDto>

  @POST("services/profile")
  suspend fun syncMarketplaceProfile(@Body request: Map<String, @JvmSuppressWildcards Any>): Response<MarketplaceIdentityDto>
  @POST("bookings")
  suspend fun requestMarketplaceBooking(@Body request: Map<String, @JvmSuppressWildcards Any>): Response<Booking>
  @POST("services/requirements/{id}/respond")
  suspend fun respondMarketplaceRequirement(@Path("id") id: String,
    @Body request: Map<String, @JvmSuppressWildcards Any>): Response<Map<String, Boolean>>
  @DELETE("services/requirements/{id}/respond")
  suspend fun withdrawQuote(@Path("id") id:String): Response<Map<String, Boolean>>
  @PATCH("services/requirements/{id}")
  suspend fun editRequest(@Path("id") id:String,
    @Body request: Map<String, @JvmSuppressWildcards Any>): Response<Map<String, Boolean>>
  @POST("services/requirements/{id}/confirm")
  suspend fun confirmQuote(@Path("id") id:String, @Body request: Map<String,String>):Response<Booking>
  @GET("services/requirements/{id}/photos/{photo}")
  suspend fun requestPhoto(@Path("id") id:String, @Path("photo") photo:String):Response<okhttp3.ResponseBody>
  @GET("services/public-profile/{id}")
  suspend fun marketplacePublicProfile(@Path("id") id: String): Response<MarketplacePublicProfileDto>
  @GET("marketplace/notifications")
  suspend fun marketplaceNotifications(): Response<List<MarketplaceNotificationDto>>

  @GET("me/contact")
  suspend fun getMyContact(): Response<ContactPrivacyDto>

  @PATCH("me/contact")
  suspend fun updateMyContact(@Body request: Map<String, @JvmSuppressWildcards Any>): Response<ContactPrivacyDto>

  @GET("bookings/{id}/contact")
  suspend fun getBookingContact(@Path("id") id: String): Response<BookingContactDto>
}


