package com.example.data.remote

import com.example.data.model.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import retrofit2.Response

data class MarketplaceIdentityDto(val id: String, val workVayaId: String, val providerEnabled: Boolean)
data class MarketplacePublicWorkProofDto(val mediaId: String, val url: String)
data class MarketplacePublicProfileDto(
  val id: String,
  val workVayaId: String = "",
  val name: String,
  val area: String,
  val headline: String,
  val experience: String,
  val skills: List<String>,
  val completed: Int,
  val avatarUrl: String? = null,
  val publicWorkProofs: List<MarketplacePublicWorkProofDto> = emptyList(),
  val emailVerified: Boolean = false,
  val mobileVerified: Boolean = false,
  val identityVerified: Boolean = false
)
data class MarketplaceNotificationDto(val id: String, val title: String, val body: String, val eventType: String,
  val createdAt: String, val isRead: Boolean, val orderRef: String? = null)
data class DigitalIdBadgesDto(
  val emailVerified: Boolean = false,
  val mobileVerified: Boolean = false,
  val profileCompleted: Boolean = false,
  val accountActive: Boolean = false,
  val identityVerified: Boolean = false
)
data class DigitalIdMeDto(
  val id: String,
  val workVayaId: String,
  val name: String,
  val providerEnabled: Boolean,
  val publicArea: String = "",
  val publicHeadline: String = "",
  val publicSkills: List<String> = emptyList(),
  val publicVerifyToken: String = "",
  val verificationUrl: String = "",
  val isRevoked: Boolean = false,
  val customerPublicOptIn: Boolean = false,
  val joinedAt: String = "",
  val badges: DigitalIdBadgesDto = DigitalIdBadgesDto(),
  val accountStatus: String = "Active Account"
)
data class DigitalIdTokenDto(
  val publicVerifyToken: String,
  val verificationUrl: String,
  val isRevoked: Boolean = false
)
data class ContactPrivacyDto(
  val phone: String = "",
  val mobileVerified: Boolean = false,
  val bookingContactConsent: Boolean = false,
  val publicQrContactConsent: Boolean = false
)
data class BookingContactDto(
  val bookingId: String = "",
  val status: String = "",
  val otherRole: String = "",
  val name: String = "",
  val phone: String = "",
  val callUri: String = "",
  val address: String = ""
)

object MarketplaceRemote {
  suspend fun service(): WorkvayaApiService {
    val base = WorkvayaApiClient.configuredBaseUrl
    require(base.isNotBlank()) { "Marketplace server is not configured." }
    require(base.startsWith("https://")) { "Marketplace requires a secure HTTPS backend." }
    val user = FirebaseAuth.getInstance().currentUser ?: error("Please sign in with Firebase again.")
    val token = user.getIdToken(false).await().token ?: error("Your sign-in session expired.")
    return WorkvayaApiClient.buildService(base, firebaseBearer = token)
  }
  fun uid(): String? = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
  fun <T> checked(response: Response<T>): T {
    if (!response.isSuccessful) {
      val raw = runCatching { response.errorBody()?.string().orEmpty() }.getOrDefault("")
      val rawMessage = runCatching { org.json.JSONObject(raw).optString("message") }.getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: Regex(""""message"\s*:\s*"([^"]+)"""").find(raw)?.groupValues?.getOrNull(1).orEmpty()
      runCatching {
        android.util.Log.w("WorkvayaRemote", "HTTP ${response.code()} on ${response.raw().request.url.encodedPath}: ${rawMessage.take(120)}")
      }
      val safeMessage = rawMessage
        .takeIf { it.isNotBlank() && !it.contains("/api/") && !it.contains("Cannot ") && !it.contains("<html", ignoreCase = true) }
      val requestPath = runCatching { response.raw().request.url.encodedPath }.getOrDefault("")
      val isLegacyDateOnlyTimeError = response.code() == 400 &&
        rawMessage.equals("Invalid time", ignoreCase = true) &&
        requestPath.contains("/services/requirements") &&
        !requestPath.endsWith("/confirm")
      val friendly = when {
        isLegacyDateOnlyTimeError -> "Date-only scheduling is temporarily unavailable on the server. Please try again later."
        response.code() == 401 -> "Your sign-in session expired. Please sign in again."
        response.code() == 403 -> safeMessage ?: "You do not have permission for this action."
        response.code() == 404 -> "This feature is temporarily unavailable on the server. Please try again later."
        response.code() == 503 -> safeMessage ?: "Service is temporarily unavailable. Please try again shortly."
        else -> safeMessage ?: "Request could not be completed (code ${response.code()}). Please try again."
      }
      error(friendly)
    }
    return response.body() ?: error("The server returned no data. Please try again.")
  }
}
