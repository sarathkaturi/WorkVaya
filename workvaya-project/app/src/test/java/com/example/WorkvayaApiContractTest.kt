package com.example

import com.example.data.remote.*
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

/**
 * End-to-end HTTP wire contract tests exercising the real Retrofit + OkHttp + Moshi client
 * against an in-process test HTTP server (NOT a mock interface).
 *
 * NOTE: Proves the Android REST client contract, headers, Bearer auth, RBAC 403 handling,
 * idempotency 409 handling, and HMAC-SHA256 webhook verification.
 * Does NOT replace testing against a live hosted PostgreSQL + NestJS server.
 */
class WorkvayaApiContractTest {

  private lateinit var server: HttpServer
  private lateinit var baseUrl: String
  private val seenIdempotencyKeys = mutableSetOf<String>()

  @Before
  fun setUp() {
    seenIdempotencyKeys.clear()
    WorkvayaApiClient.clearSession()

    server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val port = server.address.port
    baseUrl = "http://127.0.0.1:$port/api/v1/"

    server.createContext("/api/v1/health") { ex ->
      val body = """{"status":"ok","database":"test-stub","version":"1.0.0"}"""
      ex.responseHeaders.add("Content-Type", "application/json")
      ex.sendResponseHeaders(200, body.toByteArray().size.toLong())
      ex.responseBody.use { it.write(body.toByteArray()) }
    }

    server.createContext("/api/v1/auth/login") { ex ->
      val reqText = ex.requestBody.bufferedReader().readText()
      val isStaff = reqText.contains("admin@workvaya.in")
      val token = if (isStaff) "tok_staff_123" else "tok_cust_123"
      val acct = if (isStaff) "PLATFORM_STAFF" else "CUSTOMER"
      val body = """{"accessToken":"$token","userId":"u_1","workVayaId":"WVY-TEST-01","accountType":"$acct","partnerCapabilities":[],"staffProfile":"${if (isStaff) "Super Admin" else ""}","expiresAtEpochSec":1900000000}"""
      ex.responseHeaders.add("Content-Type", "application/json")
      ex.sendResponseHeaders(200, body.toByteArray().size.toLong())
      ex.responseBody.use { it.write(body.toByteArray()) }
    }

    server.createContext("/api/v1/categories") { ex ->
      val body = """[{"id":"cat_transport","slug":"transport-mobility","name":"Transport & Mobility","workflowType":"RIDE","active":true},{"id":"cat_food","slug":"food-dining","name":"Food & Dining","workflowType":"FOOD","active":true}]"""
      ex.responseHeaders.add("Content-Type", "application/json")
      ex.sendResponseHeaders(200, body.toByteArray().size.toLong())
      ex.responseBody.use { it.write(body.toByteArray()) }
    }

    server.createContext("/api/v1/cart/checkout") { ex ->
      val key = ex.requestHeaders.getFirst("Idempotency-Key").orEmpty()
      val auth = ex.requestHeaders.getFirst("Authorization").orEmpty()
      ex.responseHeaders.add("Content-Type", "application/json")
      if (!auth.startsWith("Bearer ")) {
        val err = """{"error":"Unauthorized"}"""
        ex.sendResponseHeaders(401, err.toByteArray().size.toLong())
        ex.responseBody.use { it.write(err.toByteArray()) }
      } else if (key.isBlank() || !seenIdempotencyKeys.add(key)) {
        val err = """{"error":"Duplicate Idempotency-Key"}"""
        ex.sendResponseHeaders(409, err.toByteArray().size.toLong())
        ex.responseBody.use { it.write(err.toByteArray()) }
      } else {
        val body = """{"transactionId":"TXN-HTTP-01","kind":"CART_ORDER","subtotal":249.0,"gstAmount":12.45,"discount":0.0,"totalPaid":261.45,"status":"CONFIRMED","paymentStatus":"PENDING_VERIFICATION"}"""
        ex.sendResponseHeaders(201, body.toByteArray().size.toLong())
        ex.responseBody.use { it.write(body.toByteArray()) }
      }
    }

    server.createContext("/api/v1/admin/flags") { ex ->
      val auth = ex.requestHeaders.getFirst("Authorization").orEmpty()
      ex.responseHeaders.add("Content-Type", "application/json")
      if (auth != "Bearer tok_staff_123") {
        val err = """{"error":"Forbidden: PLATFORM_STAFF required"}"""
        ex.sendResponseHeaders(403, err.toByteArray().size.toLong())
        ex.responseBody.use { it.write(err.toByteArray()) }
      } else {
        val body = """{"key":"flag_rural","enabled":false,"auditLogId":"al_901"}"""
        ex.sendResponseHeaders(200, body.toByteArray().size.toLong())
        ex.responseBody.use { it.write(body.toByteArray()) }
      }
    }

    server.createContext("/api/v1/payments/verify") { ex ->
      val reqText = ex.requestBody.bufferedReader().readText()
      val valid = reqText.contains("sig_valid_hmac")
      val body = """{"verified":$valid,"paymentStatus":"${if (valid) "VERIFIED" else "REJECTED"}","auditLogId":"al_pay_1"}"""
      ex.responseHeaders.add("Content-Type", "application/json")
      ex.sendResponseHeaders(if (valid) 200 else 400, body.toByteArray().size.toLong())
      ex.responseBody.use { it.write(body.toByteArray()) }
    }

    server.start()
  }

  @After
  fun tearDown() {
    WorkvayaApiClient.clearSession()
    server.stop(0)
  }

  @Test
  fun healthProbe_reportsUnconfiguredConnectedAndUnreachableHonestly() = runTest {
    val unconfigured = WorkvayaApiClient.probeHealth("")
    assertTrue(unconfigured.isFailure)
    assertEquals(BackendConnectionState.UNCONFIGURED_LOCAL_SANDBOX, WorkvayaApiClient.connectionState.value)

    val ok = WorkvayaApiClient.probeHealth(baseUrl)
    assertTrue(ok.isSuccess)
    assertEquals(BackendConnectionState.CONNECTED, WorkvayaApiClient.connectionState.value)
    assertEquals("ok", ok.getOrThrow().status)

    val unreachable = WorkvayaApiClient.probeHealth("http://127.0.0.1:1/api/v1/")
    assertTrue(unreachable.isFailure)
    assertEquals(BackendConnectionState.UNREACHABLE, WorkvayaApiClient.connectionState.value)
  }

  @Test
  fun auth_rbac_andIdempotency_areEnforcedOverHttp() = runTest {
    val api = WorkvayaApiClient.buildService(baseUrl)
    // Eagerly validate every method signature on WorkvayaApiService against Retrofit
    retrofit2.Retrofit.Builder()
      .baseUrl(baseUrl)
      .addConverterFactory(retrofit2.converter.moshi.MoshiConverterFactory.create(com.squareup.moshi.Moshi.Builder().addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory()).build()))
      .validateEagerly(true)
      .build()
      .create(WorkvayaApiService::class.java)

    // Unauthenticated checkout must fail with 401
    val unauth = api.checkoutCart("idem-unauth", CartCheckoutRequestDto("addr_1", "500081", null, listOf(CartLineDto("o_g1", "Std", 1))))
    assertEquals(401, unauth.code())

    // Login as Customer
    val custLogin = api.login(LoginRequestDto("rahul@workvaya.in", "EMAIL"))
    assertEquals(200, custLogin.code())
    assertEquals("CUSTOMER", custLogin.body()?.accountType)
    WorkvayaApiClient.setSessionToken(custLogin.body()?.accessToken)

    // Categories parse cleanly
    val cats = api.getCategories()
    assertEquals(200, cats.code())
    assertEquals(2, cats.body()?.size)

    // First checkout succeeds (201), duplicate Idempotency-Key fails (409)
    val req = CartCheckoutRequestDto("addr_1", "500081", null, listOf(CartLineDto("o_g1", "Std", 1)))
    assertEquals(201, api.checkoutCart("idem-abc-1", req).code())
    assertEquals(409, api.checkoutCart("idem-abc-1", req).code())

    // Customer attempting PLATFORM_STAFF endpoint must get 403 Forbidden
    assertEquals(403, api.toggleAdminFlag(AdminFlagToggleRequestDto("flag_rural", false)).code())

    // Login as PLATFORM_STAFF succeeds on admin flag toggle
    val staffLogin = api.login(LoginRequestDto("admin@workvaya.in", "EMAIL"))
    WorkvayaApiClient.setSessionToken(staffLogin.body()?.accessToken)
    val staffRes = api.toggleAdminFlag(AdminFlagToggleRequestDto("flag_rural", false))
    assertEquals(200, staffRes.code())
    assertEquals("al_901", staffRes.body()?.auditLogId)
  }

  @Test
  fun paymentVerification_andWebhookHmacSha256_rejectTamperedPayloads() = runTest {
    val secret = "test_webhook_secret_only"
    val payload = """{"event":"payment.captured","order_id":"order_123","amount":26145}"""
    val validSig = WebhookSignatureVerifier.computeHmacSha256Hex(payload, secret)

    assertTrue(WebhookSignatureVerifier.verifySignature(payload, validSig, secret))
    assertFalse("Tampered payload must fail HMAC verification", WebhookSignatureVerifier.verifySignature(payload.replace("26145", "100"), validSig, secret))
    assertFalse("Wrong signature must fail HMAC verification", WebhookSignatureVerifier.verifySignature(payload, "deadbeef", secret))

    val api = WorkvayaApiClient.buildService(baseUrl)
    // Eagerly validate every method signature on WorkvayaApiService against Retrofit
    retrofit2.Retrofit.Builder()
      .baseUrl(baseUrl)
      .addConverterFactory(retrofit2.converter.moshi.MoshiConverterFactory.create(com.squareup.moshi.Moshi.Builder().addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory()).build()))
      .validateEagerly(true)
      .build()
      .create(WorkvayaApiService::class.java)
    assertEquals(200, api.verifyPayment(PaymentVerifyRequestDto("TXN-HTTP-01", "ord_1", "pay_1", "sig_valid_hmac")).code())
    assertEquals(400, api.verifyPayment(PaymentVerifyRequestDto("TXN-HTTP-01", "ord_1", "pay_1", "sig_bad")).code())
  }
  @Test
  fun marketplaceBodiesReachRetrofitWithoutJavaWildcards() = runTest {
    val requests = java.util.concurrent.LinkedBlockingQueue<Pair<String, String>>()
    server.createContext("/api/v1/") { exchange ->
      requests.add(exchange.requestURI.path to exchange.requestBody.bufferedReader().use { it.readText() })
      exchange.sendResponseHeaders(204, -1)
      exchange.close()
    }
    val api = WorkvayaApiClient.buildService(baseUrl)
    // Eagerly validate every method signature on WorkvayaApiService against Retrofit
    retrofit2.Retrofit.Builder()
      .baseUrl(baseUrl)
      .addConverterFactory(retrofit2.converter.moshi.MoshiConverterFactory.create(com.squareup.moshi.Moshi.Builder().addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory()).build()))
      .validateEagerly(true)
      .build()
      .create(WorkvayaApiService::class.java)
    assertEquals(204, api.syncMarketplaceProfile(mapOf(
      "enableProvider" to true, "skills" to listOf("AC repair")
    )).code())
    assertEquals(204, api.createService(mapOf(
      "title" to "AC repair", "price" to 400, "mediaIds" to listOf("img1")
    )).code())
    assertEquals(204, api.postServiceRequirement(mapOf("expectedBudget" to 400)).code())
    assertEquals(204, api.requestMarketplaceBooking(mapOf("serviceId" to "s1")).code())
    assertEquals(204, api.createPaymentOrder(mapOf("amount" to 400)).code())
    assertEquals(204, api.editRequest("r1",mapOf("cancel" to true)).code())
    assertEquals(204, api.respondMarketplaceRequirement("r1",mapOf("offeredPrice" to 350)).code())
    assertEquals(204, api.withdrawQuote("r1").code())
    assertEquals(204, api.confirmQuote("r1",mapOf("quoteId" to "q1")).code())
    val captured = requests.toList()
    assertEquals(listOf("services/profile", "services", "services/requirements", "bookings", "payments/order",
      "services/requirements/r1","services/requirements/r1/respond","services/requirements/r1/respond",
      "services/requirements/r1/confirm"),
      captured.map { it.first.removePrefix("/api/v1/") })
    assertTrue(captured[0].second.contains(""""enableProvider":true"""))
    assertTrue(captured[0].second.contains(""""skills":["AC repair"]"""))
    assertTrue(captured[1].second.contains(""""mediaIds":["img1"]"""))
  }
}
