package com.example.data.remote

import com.example.data.model.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import retrofit2.Response

data class MarketplaceIdentityDto(val id: String, val workVayaId: String, val providerEnabled: Boolean)
data class MarketplacePublicProfileDto(val id: String, val name: String, val area: String, val headline: String,
  val experience: String, val skills: List<String>, val completed: Int)
data class MarketplaceNotificationDto(val id: String, val title: String, val body: String, val eventType: String,
  val createdAt: String, val isRead: Boolean, val orderRef: String? = null)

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
      val message = runCatching { org.json.JSONObject(response.errorBody()?.string().orEmpty()).optString("message") }.getOrNull()
      error(message?.takeIf { it.isNotBlank() } ?: "Marketplace request failed (HTTP ${response.code()}).")
    }
    return response.body() ?: error("The marketplace returned no data.")
  }
}
