package com.example

import com.example.data.media.MediaValidationRules
import com.example.data.remote.*
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * End-to-end Android Retrofit/OkHttp/Moshi media upload, retrieval, logout/login avatar
 * persistence, retry recovery, and security contract tests against an in-process HTTP server.
 *
 * NOTE: Verifies the Android client HTTP wire contract cleanly on JVM.
 * Does NOT replace running against a live hosted PostgreSQL/S3 server or physical phone camera.
 */
class WorkvayaMediaEndToEndTest {

  private data class StoredMedia(
    val id: String,
    val ownerId: String,
    val entityRef: String,
    val purpose: String,
    val visibility: String,
    val sha256: String,
    val bytes: ByteArray
  )

  private lateinit var server: HttpServer
  private lateinit var baseUrl: String
  private val sessions = ConcurrentHashMap<String, String>() // token -> userId
  private val mediaById = ConcurrentHashMap<String, StoredMedia>()
  private val avatarByUser = ConcurrentHashMap<String, String>()
  private val failNextUpload = AtomicBoolean(false)

  private val jpegBytes = byteArrayOf(
    0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
    0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01, 0x22, 0x33, 0xFF.toByte(), 0xD9.toByte()
  )

  @Before
  fun setUp() {
    sessions.clear()
    mediaById.clear()
    avatarByUser.clear()
    failNextUpload.set(false)
    WorkvayaApiClient.clearSession()

    server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val port = server.address.port
    baseUrl = "http://127.0.0.1:$port/api/v1/"

    server.createContext("/api/v1/health/ready") { ex ->
      val body = """{"status":"ready","database":"connected","storage":{"mode":"local_private","writable":true,"bucketConfigured":false},"redis":"configured","version":"1.0.0"}"""
      ex.responseHeaders.add("Content-Type", "application/json")
      ex.sendResponseHeaders(200, body.toByteArray().size.toLong())
      ex.responseBody.use { it.write(body.toByteArray()) }
    }

    server.createContext("/api/v1/auth/login") { ex ->
      val txt = ex.requestBody.bufferedReader().readText()
      val userId = if (txt.contains("ananya")) "cust_b" else "cust_a"
      val token = "tok_${userId}_${System.nanoTime()}"
      sessions[token] = userId
      val body = """{"accessToken":"$token","userId":"$userId","workVayaId":"WVY-$userId","accountType":"CUSTOMER","partnerCapabilities":[],"staffProfile":"","expiresAtEpochSec":1900000000}"""
      ex.responseHeaders.add("Content-Type", "application/json")
      ex.sendResponseHeaders(201, body.toByteArray().size.toLong())
      ex.responseBody.use { it.write(body.toByteArray()) }
    }

    server.createContext("/api/v1/auth/logout") { ex ->
      val tok = ex.requestHeaders.getFirst("Authorization")?.removePrefix("Bearer ").orEmpty()
      sessions.remove(tok)
      val body = """{"loggedOut":true}"""
      ex.responseHeaders.add("Content-Type", "application/json")
      ex.sendResponseHeaders(201, body.toByteArray().size.toLong())
      ex.responseBody.use { it.write(body.toByteArray()) }
    }

    server.createContext("/api/v1/auth/me") { ex ->
      val tok = ex.requestHeaders.getFirst("Authorization")?.removePrefix("Bearer ").orEmpty()
      val userId = sessions[tok]
      ex.responseHeaders.add("Content-Type", "application/json")
      if (userId == null) {
        val err = """{"error":"Unauthorized"}"""
        ex.sendResponseHeaders(401, err.toByteArray().size.toLong())
        ex.responseBody.use { it.write(err.toByteArray()) }
      } else {
        val avatarId = avatarByUser[userId]
        val avatarUrl = avatarId?.let { "http://127.0.0.1:$port/api/v1/media/$it/download?variant=optimized&exp=1900000000&sig=valid" }
        val body = """{"userId":"$userId","workVayaId":"WVY-$userId","name":"Member $userId","accountType":"CUSTOMER","partnerCapabilities":[],"staffProfile":"","avatarMediaId":${avatarId?.let { "\"$it\"" } ?: "null"},"avatarUrl":${avatarUrl?.let { "\"$it\"" } ?: "null"}}"""
        ex.sendResponseHeaders(200, body.toByteArray().size.toLong())
        ex.responseBody.use { it.write(body.toByteArray()) }
      }
    }

    server.createContext("/api/v1/users/") { ex ->
      val userId = ex.requestURI.path.removePrefix("/api/v1/users/").substringBefore("/")
      val avatarId = avatarByUser[userId]
      val avatarUrl = avatarId?.let { "http://127.0.0.1:$port/api/v1/media/$it/download?variant=thumb&exp=1900000000&sig=valid" }
      val body = """{"userId":"$userId","workVayaId":"WVY-$userId","name":"Public $userId","accountType":"CUSTOMER","partnerCapabilities":[],"avatarUrl":${avatarUrl?.let { "\"$it\"" } ?: "null"}}"""
      ex.responseHeaders.add("Content-Type", "application/json")
      ex.sendResponseHeaders(200, body.toByteArray().size.toLong())
      ex.responseBody.use { it.write(body.toByteArray()) }
    }

    server.createContext("/api/v1/media/upload") { ex ->
      val tok = ex.requestHeaders.getFirst("Authorization")?.removePrefix("Bearer ").orEmpty()
      val userId = sessions[tok]
      ex.responseHeaders.add("Content-Type", "application/json")
      if (userId == null) {
        val err = """{"error":"Unauthorized"}"""
        ex.sendResponseHeaders(401, err.toByteArray().size.toLong())
        ex.responseBody.use { it.write(err.toByteArray()) }
        return@createContext
      }
      if (failNextUpload.compareAndSet(true, false)) {
        val err = """{"error":"Transient storage timeout"}"""
        ex.sendResponseHeaders(503, err.toByteArray().size.toLong())
        ex.responseBody.use { it.write(err.toByteArray()) }
        return@createContext
      }
      val raw = ex.requestBody.readBytes()
      val rawText = String(raw, Charsets.ISO_8859_1)
      if (rawText.contains("%PDF") || rawText.contains("..")) {
        val err = """{"error":"Rejected invalid content or path"}"""
        ex.sendResponseHeaders(400, err.toByteArray().size.toLong())
        ex.responseBody.use { it.write(err.toByteArray()) }
        return@createContext
      }
      val isDispute = rawText.contains("RETURN_DISPUTE")
      val purpose = if (isDispute) "RETURN_DISPUTE" else "PROFILE_AVATAR"
      val visibility = if (isDispute) "PRIVATE_EVIDENCE" else "PUBLIC_PROFILE"
      val sha = MediaValidationRules.sha256Hex(jpegBytes)
      val existing = mediaById.values.firstOrNull { it.ownerId == userId && it.purpose == purpose && it.sha256 == sha }
      val rec = existing ?: StoredMedia(
        id = "med_${mediaById.size + 1}",
        ownerId = userId,
        entityRef = if (isDispute) "dispute:TXN-1" else "avatar:$userId",
        purpose = purpose,
        visibility = visibility,
        sha256 = sha,
        bytes = jpegBytes
      ).also {
        mediaById[it.id] = it
        if (purpose == "PROFILE_AVATAR") avatarByUser[userId] = it.id
      }
      val body = """{"id":"${rec.id}","ownerId":"${rec.ownerId}","entityRef":"${rec.entityRef}","purpose":"${rec.purpose}","visibility":"${rec.visibility}","originalName":"photo.jpg","mimeType":"image/jpeg","sizeBytes":${rec.bytes.size},"widthPx":100,"heightPx":100,"sha256Hash":"${rec.sha256}","status":"ACTIVE","createdAt":"2026-12-21T00:00:00Z"}"""
      ex.sendResponseHeaders(201, body.toByteArray().size.toLong())
      ex.responseBody.use { it.write(body.toByteArray()) }
    }

    server.createContext("/api/v1/media/") { ex ->
      val path = ex.requestURI.path.removePrefix("/api/v1/media/")
      val mediaId = path.substringBefore("/")
      val rec = mediaById[mediaId]
      val tok = ex.requestHeaders.getFirst("Authorization")?.removePrefix("Bearer ").orEmpty()
      val viewer = sessions[tok]
      if (path.endsWith("/url")) {
        ex.responseHeaders.add("Content-Type", "application/json")
        if (rec == null || (rec.visibility != "PUBLIC_PROFILE" && rec.ownerId != viewer)) {
          val err = """{"error":"Forbidden"}"""
          ex.sendResponseHeaders(403, err.toByteArray().size.toLong())
          ex.responseBody.use { it.write(err.toByteArray()) }
        } else {
          val body = """{"mediaId":"$mediaId","url":"http://127.0.0.1:$port/api/v1/media/$mediaId/download?variant=optimized&exp=1900000000&sig=valid","thumbnailUrl":"http://127.0.0.1:$port/api/v1/media/$mediaId/download?variant=thumb&exp=1900000000&sig=valid","expiresAtEpochSec":1900000000}"""
          ex.sendResponseHeaders(200, body.toByteArray().size.toLong())
          ex.responseBody.use { it.write(body.toByteArray()) }
        }
      } else {
        val query = ex.requestURI.rawQuery.orEmpty()
        if (rec == null || !query.contains("sig=valid") || query.contains("exp=1000")) {
          ex.sendResponseHeaders(403, 0)
          ex.responseBody.close()
        } else {
          ex.responseHeaders.add("Content-Type", "image/jpeg")
          ex.sendResponseHeaders(200, rec.bytes.size.toLong())
          ex.responseBody.use { it.write(rec.bytes) }
        }
      }
    }

    server.start()
  }

  @After
  fun tearDown() {
    WorkvayaApiClient.clearSession()
    server.stop(0)
  }

  @Test
  fun fullAcceptanceFlow_upload_logout_login_avatarReload_retry_andSecurityIsolation() = runTest {
    val api = WorkvayaApiClient.buildService(baseUrl)

    // Readiness check
    val ready = api.checkReadiness()
    assertEquals(200, ready.code())
    assertEquals("ready", ready.body()?.status)
    assertTrue(ready.body()?.storage?.writable == true)

    val textType = "text/plain".toMediaType()
    val imgPart = MultipartBody.Part.createFormData("file", "avatar.jpg", jpegBytes.toRequestBody("image/jpeg".toMediaType()))

    // Unauthenticated upload rejected (401)
    val unauth = api.uploadMedia(
      file = imgPart,
      entityRef = "avatar:cust_a".toRequestBody(textType),
      purpose = "PROFILE_AVATAR".toRequestBody(textType),
      visibility = "PUBLIC_PROFILE".toRequestBody(textType),
      sha256Hash = MediaValidationRules.sha256Hex(jpegBytes).toRequestBody(textType),
      idempotencyKey = "idem-unauth"
    )
    assertEquals(401, unauth.code())

    // Login Customer A
    val loginA = api.login(LoginRequestDto("rahul.sharma@workvaya.in", "EMAIL"))
    WorkvayaApiClient.setSessionToken(loginA.body()?.accessToken)

    // Simulated transient 503 failure -> Retry succeeds
    failNextUpload.set(true)
    val transientFail = api.uploadMedia(
      file = imgPart,
      entityRef = "avatar:cust_a".toRequestBody(textType),
      purpose = "PROFILE_AVATAR".toRequestBody(textType),
      visibility = "PUBLIC_PROFILE".toRequestBody(textType),
      sha256Hash = MediaValidationRules.sha256Hex(jpegBytes).toRequestBody(textType),
      idempotencyKey = "idem-retry-1"
    )
    assertEquals(503, transientFail.code())

    val uploaded = api.uploadMedia(
      file = imgPart,
      entityRef = "avatar:cust_a".toRequestBody(textType),
      purpose = "PROFILE_AVATAR".toRequestBody(textType),
      visibility = "PUBLIC_PROFILE".toRequestBody(textType),
      sha256Hash = MediaValidationRules.sha256Hex(jpegBytes).toRequestBody(textType),
      idempotencyKey = "idem-retry-1"
    )
    assertEquals(201, uploaded.code())
    val avatarId = uploaded.body()!!.id

    // Duplicate upload returns identical record id
    val duplicate = api.uploadMedia(
      file = imgPart,
      entityRef = "avatar:cust_a".toRequestBody(textType),
      purpose = "PROFILE_AVATAR".toRequestBody(textType),
      visibility = "PUBLIC_PROFILE".toRequestBody(textType),
      sha256Hash = MediaValidationRules.sha256Hex(jpegBytes).toRequestBody(textType),
      idempotencyKey = "idem-retry-1"
    )
    assertEquals(avatarId, duplicate.body()?.id)

    // Logout revokes token -> auth/me returns 401 -> Re-login reloads persisted signed avatar URL!
    assertEquals(201, api.logout().code())
    assertEquals(401, api.getMe().code())
    val reloginA = api.login(LoginRequestDto("rahul.sharma@workvaya.in", "EMAIL"))
    WorkvayaApiClient.setSessionToken(reloginA.body()?.accessToken)
    val me = api.getMe()
    assertEquals(200, me.code())
    assertEquals(avatarId, me.body()?.avatarMediaId)
    val signedAvatarUrl = me.body()!!.avatarUrl!!
    val dlResp = OkHttpClient().newCall(Request.Builder().url(signedAvatarUrl).build()).execute()
    assertEquals(200, dlResp.code)
    assertArrayEquals(jpegBytes, dlResp.body!!.bytes())

    // Upload private dispute evidence (forced PRIVATE_EVIDENCE)
    val dispute = api.uploadMedia(
      file = imgPart,
      entityRef = "dispute:TXN-1".toRequestBody(textType),
      purpose = "RETURN_DISPUTE".toRequestBody(textType),
      visibility = "PUBLIC_PROFILE".toRequestBody(textType),
      sha256Hash = MediaValidationRules.sha256Hex(jpegBytes).toRequestBody(textType),
      idempotencyKey = "idem-dispute-a"
    )
    assertEquals("PRIVATE_EVIDENCE", dispute.body()?.visibility)
    val disputeId = dispute.body()!!.id

    // Public profile NEVER exposes dispute evidence
    val pub = api.getPublicProfile("cust_a").body()!!
    assertTrue(pub.avatarUrl!!.contains(avatarId))
    assertFalse(pub.avatarUrl!!.contains(disputeId))

    // Spoofed PDF and path traversal rejected with 400
    val badPart = MultipartBody.Part.createFormData("file", "bad.jpg", "%PDF-1.7".toByteArray().toRequestBody("image/jpeg".toMediaType()))
    assertEquals(400, api.uploadMedia(badPart, "avatar:cust_a".toRequestBody(textType), "PROFILE_AVATAR".toRequestBody(textType), "PUBLIC_PROFILE".toRequestBody(textType), null, "h".toRequestBody(textType), "idem-bad").code())
    assertEquals(400, api.uploadMedia(imgPart, "../../etc/passwd".toRequestBody(textType), "PROFILE_AVATAR".toRequestBody(textType), "PUBLIC_PROFILE".toRequestBody(textType), null, "h".toRequestBody(textType), "idem-trav").code())

    // Customer B denied access to Customer A's private dispute photo (403)
    val loginB = api.login(LoginRequestDto("ananya.cust@workvaya.in", "EMAIL"))
    WorkvayaApiClient.setSessionToken(loginB.body()?.accessToken)
    assertEquals(403, api.getSignedMediaUrl(disputeId).code())

    // Expired signed URL denied (403)
    val expired = OkHttpClient().newCall(
      Request.Builder().url("${baseUrl}media/$avatarId/download?variant=optimized&exp=1000&sig=valid").build()
    ).execute()
    assertEquals(403, expired.code)
  }
}
