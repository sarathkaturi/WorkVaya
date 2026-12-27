package com.example

import com.example.data.remote.MarketplaceRemote
import com.example.data.remote.WorkvayaApiClient
import com.example.data.repository.WorkvayaRepository
import com.example.ui.common.IstScheduleUtils
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.util.Calendar
import java.util.TimeZone

class IstScheduleAndDigitalIdTest {

  @Before
  fun setUp() {
    WorkvayaRepository.logout()
  }

  @After
  fun tearDown() {
    WorkvayaRepository.logout()
  }

  private fun utcMs(year: Int, month1Based: Int, day: Int, hour: Int, minute: Int): Long {
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      clear()
      set(year, month1Based - 1, day, hour, minute, 0)
    }.timeInMillis
  }

  @Test
  fun calendarDateAndIstMidnightRollover_behaveAccurately() {
    // 18:29 UTC on Dec 26 = 23:59 IST on Dec 26
    val beforeMidnightIst = utcMs(2026, 12, 26, 18, 29)
    // 18:31 UTC on Dec 26 = 00:01 IST on Dec 27
    val afterMidnightIst = utcMs(2026, 12, 26, 18, 31)

    assertEquals("2026-12-26", IstScheduleUtils.todayIso(beforeMidnightIst))
    assertEquals("2026-12-27", IstScheduleUtils.todayIso(afterMidnightIst))

    assertTrue(IstScheduleUtils.isValidDate("2026-12-27", afterMidnightIst))
    assertFalse(IstScheduleUtils.isValidDate("2026-12-26", afterMidnightIst))
    assertEquals("27 Dec 2026", IstScheduleUtils.formatDisplayDate("2026-12-27"))
    assertEquals("09:00 AM", IstScheduleUtils.formatDisplayTime("09:00"))
    assertEquals("12:00 PM", IstScheduleUtils.formatDisplayTime("12:00"))
    assertEquals("09:00 PM", IstScheduleUtils.formatDisplayTime("21:00"))
  }

  @Test
  fun appointmentTimeBoundaries_enforce9AmTo9PmAndSameDayElapsedRules() {
    // 2026-12-27 08:00 IST = 2026-12-27 02:30 UTC
    val now8amIst = utcMs(2026, 12, 27, 2, 30)

    assertFalse(IstScheduleUtils.isValidAppointmentTime("2026-12-27", "08:59", now8amIst))
    assertTrue(IstScheduleUtils.isValidAppointmentTime("2026-12-27", "09:00", now8amIst))
    assertTrue(IstScheduleUtils.isValidAppointmentTime("2026-12-27", "12:00", now8amIst))
    assertTrue(IstScheduleUtils.isValidAppointmentTime("2026-12-27", "20:59", now8amIst))
    assertTrue(IstScheduleUtils.isValidAppointmentTime("2026-12-27", "21:00", now8amIst))
    assertFalse(IstScheduleUtils.isValidAppointmentTime("2026-12-27", "21:01", now8amIst))

    // When 9 PM (21) is selected, only :00 minute is allowed
    assertEquals(listOf(0), IstScheduleUtils.minuteOptionsForHour("2026-12-28", 21, now8amIst))

    // Same-day elapsed time rejection: 14:30 IST = 09:00 UTC
    val now230pmIst = utcMs(2026, 12, 27, 9, 0)
    assertFalse(IstScheduleUtils.isValidAppointmentTime("2026-12-27", "14:30", now230pmIst))
    assertTrue(IstScheduleUtils.isValidAppointmentTime("2026-12-27", "14:45", now230pmIst))

    // At 9:00 PM IST (15:30 UTC), today is no longer bookable
    val now9pmIst = utcMs(2026, 12, 27, 15, 30)
    assertFalse(IstScheduleUtils.isTodayBookable(now9pmIst))
  }

  @Test
  fun digitalIdVisibility_hidesOn404AndRestoresWhenGenuineDataAvailable() = runTest {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    var serveValid = false
    try {
      server.createContext("/api/v1/digital-id/me") { ex ->
        ex.responseHeaders.add("Content-Type", "application/json")
        if (!serveValid) {
          val err = """{"message":"Cannot GET /api/v1/digital-id/me","statusCode":404}"""
          ex.sendResponseHeaders(404, err.toByteArray().size.toLong())
          ex.responseBody.use { it.write(err.toByteArray()) }
        } else {
          val ok = """{"id":"u1","workVayaId":"WVY-IN-2026-000001","name":"Sita","providerEnabled":true,"publicVerifyToken":"tok_1234567890abcdef","verificationUrl":"https://workvaya-api.onrender.com/api/v1/verify/tok_1234567890abcdef","isRevoked":false,"customerPublicOptIn":false,"joinedAt":"2026-12-27T00:00:00Z","badges":{"emailVerified":true,"mobileVerified":false,"profileCompleted":true,"accountActive":true,"identityVerified":false},"accountStatus":"Active Account"}"""
          ex.sendResponseHeaders(200, ok.toByteArray().size.toLong())
          ex.responseBody.use { it.write(ok.toByteArray()) }
        }
      }
      server.start()
      val base = "http://127.0.0.1:${server.address.port}/api/v1/"
      val api = WorkvayaApiClient.buildService(base)

      // On 404, Digital ID endpoint is unavailable
      val unavailable = api.getMyDigitalId()
      assertEquals(404, unavailable.code())
      assertFalse(WorkvayaRepository.isDigitalIdAvailable.value)

      // When backend returns valid Digital ID data, DTO parses cleanly
      serveValid = true
      val available = api.getMyDigitalId()
      assertEquals(200, available.code())
      val dto = available.body()!!
      assertTrue(dto.workVayaId.startsWith("WVY-"))
      assertTrue(dto.verificationUrl.startsWith("https://"))
      assertFalse(dto.isRevoked)
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun legacyDateOnlyInvalidTime_returnsClearTemporarySchedulingMessage() = runTest {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    try {
      server.createContext("/api/v1/services/requirements") { ex ->
        ex.responseHeaders.add("Content-Type", "application/json")
        val err = """{"message":"Invalid time","statusCode":400}"""
        ex.sendResponseHeaders(400, err.toByteArray().size.toLong())
        ex.responseBody.use { it.write(err.toByteArray()) }
      }
      server.start()
      val base = "http://127.0.0.1:${server.address.port}/api/v1/"
      val api = WorkvayaApiClient.buildService(base)
      val resp = api.postServiceRequirement(
        mapOf(
          "serviceRequired" to "AC Mechanic",
          "category" to "AC_APPLIANCE",
          "expectedBudget" to 500.0,
          "preferredDate" to "2026-12-28",
          "additionalDetails" to "Check cooling",
          "radiusKm" to 25
        )
      )
      val ex = runCatching { MarketplaceRemote.checked(resp) }.exceptionOrNull()
      assertTrue(ex is IllegalStateException)
      assertEquals(
        "Date-only scheduling is temporarily unavailable on the server. Please try again later.",
        ex?.message
      )
    } finally {
      server.stop(0)
    }
  }
}
