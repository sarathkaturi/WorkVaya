package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

enum class BackendConnectionState(val label: String) {
  UNCONFIGURED_LOCAL_SANDBOX("Local Sandbox (No live backend URL configured)"),
  CONNECTING("Connecting to WORKVAYA API..."),
  CONNECTED("Connected to Live Backend"),
  UNREACHABLE("Backend Unreachable (Fallback Active)")
}

/**
 * Retrofit + OkHttp + Moshi client for the external WORKVAYA /api/v1/ server.
 * Zero hardcoded secrets — auth tokens are injected in-memory per session.
 */
object WorkvayaApiClient {

  private val _connectionState = MutableStateFlow(BackendConnectionState.UNCONFIGURED_LOCAL_SANDBOX)
  val connectionState: StateFlow<BackendConnectionState> = _connectionState.asStateFlow()

  @Volatile
  private var sessionBearerToken: String? = null

  @Volatile
  var configuredBaseUrl: String = ""
    private set

  fun configureBaseUrl(baseUrl: String) {
    configuredBaseUrl = baseUrl.trim()
  }

  fun setSessionToken(token: String?) {
    sessionBearerToken = token?.takeIf { it.isNotBlank() }
  }

  fun clearSession() {
    sessionBearerToken = null
  }

  fun buildService(baseUrl: String, enableBodyLogs: Boolean = false, firebaseBearer: String? = null): WorkvayaApiService {
    val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
    val logging = HttpLoggingInterceptor().apply {
      level = if (enableBodyLogs) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
      redactHeader("Authorization")
    }
    val okHttp = OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .addInterceptor { chain ->
        val reqBuilder = chain.request().newBuilder()
          .header("Accept", "application/json")
        (firebaseBearer ?: sessionBearerToken)?.let { token ->
          reqBuilder.header("Authorization", "Bearer $token")
        }
        chain.proceed(reqBuilder.build())
      }
      .addInterceptor(logging)
      .build()

    val moshi = Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()

    return Retrofit.Builder()
      .baseUrl(normalized)
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(WorkvayaApiService::class.java)
  }

  /**
   * Honest connectivity check — never reports CONNECTED unless the server responds HTTP 2xx.
   */
  suspend fun probeHealth(baseUrl: String): Result<HealthResponseDto> {
    if (baseUrl.isBlank()) {
      _connectionState.value = BackendConnectionState.UNCONFIGURED_LOCAL_SANDBOX
      return Result.failure(IllegalStateException("WORKVAYA_API_BASE_URL is not configured."))
    }
    _connectionState.value = BackendConnectionState.CONNECTING
    return try {
      val response = buildService(baseUrl).checkHealth()
      val body = response.body()
      if (response.isSuccessful && body != null) {
        _connectionState.value = BackendConnectionState.CONNECTED
        Result.success(body)
      } else {
        _connectionState.value = BackendConnectionState.UNREACHABLE
        Result.failure(IllegalStateException("Backend returned HTTP ${response.code()}"))
      }
    } catch (e: Exception) {
      _connectionState.value = BackendConnectionState.UNREACHABLE
      Result.failure(e)
    }
  }
}
