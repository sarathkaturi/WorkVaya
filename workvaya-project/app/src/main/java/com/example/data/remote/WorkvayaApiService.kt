package com.example.data.remote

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

  @PATCH("users/me/avatar")
  suspend fun updateProfilePhoto(
    @Body request: UpdateProfilePhotoRequestDto
  ): Response<Map<String, String>>
}

