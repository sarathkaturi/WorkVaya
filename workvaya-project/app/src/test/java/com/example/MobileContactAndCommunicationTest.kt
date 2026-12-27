package com.example

import com.example.data.media.WorkvayaMediaManager
import com.example.data.model.BookingStatus
import com.example.data.remote.MarketplaceRemote
import com.example.data.remote.WorkvayaApiClient
import com.example.ui.common.QrCodeGenerator
import com.example.ui.common.formatIndianPhoneDisplay
import com.example.ui.common.isBookingContactEligible
import com.example.ui.common.isValidIndianMobileDigits
import com.example.ui.common.normalizeIndianMobileDigits
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

class MobileContactAndCommunicationTest {

  @Test
  fun bookingContactEligibility_matchesStatusRules() {
    assertFalse(isBookingContactEligible(BookingStatus.REQUESTED))
    assertFalse(isBookingContactEligible(BookingStatus.SCHEDULED))
    assertTrue(isBookingContactEligible(BookingStatus.ACCEPTED))
    assertTrue(isBookingContactEligible(BookingStatus.PROVIDER_ARRIVING))
    assertTrue(isBookingContactEligible(BookingStatus.IN_PROGRESS))
    assertFalse(isBookingContactEligible(BookingStatus.COMPLETED))
    assertFalse(isBookingContactEligible(BookingStatus.REVIEWED))
    assertFalse(isBookingContactEligible(BookingStatus.CANCELLED))
    assertFalse(isBookingContactEligible(BookingStatus.REFUNDED))
  }

  @Test
  fun contactEndpoints_parseConsentAndEnforceDeniedStates() = runTest {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    try {
      server.createContext("/api/v1/me/contact") { ex ->
        ex.responseHeaders.add("Content-Type", "application/json")
        val json = if (ex.requestMethod == "PATCH") {
          """{"phone":"+919876543210","mobileVerified":true,"bookingContactConsent":true,"publicQrContactConsent":false}"""
        } else {
          """{"phone":"+919876543210","mobileVerified":true,"bookingContactConsent":false,"publicQrContactConsent":false}"""
        }
        ex.sendResponseHeaders(200, json.toByteArray().size.toLong())
        ex.responseBody.use { it.write(json.toByteArray()) }
      }
      server.createContext("/api/v1/bookings/b-accepted/contact") { ex ->
        ex.responseHeaders.add("Content-Type", "application/json")
        val ok = """{"bookingId":"b-accepted","status":"ACCEPTED","otherRole":"WORKER","name":"Ravi","phone":"+919876543211","callUri":"tel:+919876543211","address":""}"""
        ex.sendResponseHeaders(200, ok.toByteArray().size.toLong())
        ex.responseBody.use { it.write(ok.toByteArray()) }
      }
      server.createContext("/api/v1/bookings/b-completed/contact") { ex ->
        ex.responseHeaders.add("Content-Type", "application/json")
        val err = """{"message":"Contact details are only available while a booking is accepted or in progress.","statusCode":403}"""
        ex.sendResponseHeaders(403, err.toByteArray().size.toLong())
        ex.responseBody.use { it.write(err.toByteArray()) }
      }
      server.start()
      val api = WorkvayaApiClient.buildService("http://127.0.0.1:${server.address.port}/api/v1/")

      val initial = MarketplaceRemote.checked(api.getMyContact())
      assertTrue(initial.mobileVerified)
      assertFalse(initial.bookingContactConsent)
      assertFalse(initial.publicQrContactConsent)

      val updated = MarketplaceRemote.checked(api.updateMyContact(mapOf("bookingContactConsent" to true)))
      assertTrue(updated.bookingContactConsent)

      val acceptedContact = MarketplaceRemote.checked(api.getBookingContact("b-accepted"))
      assertEquals("tel:+919876543211", acceptedContact.callUri)

      val deniedEx = runCatching { MarketplaceRemote.checked(api.getBookingContact("b-completed")) }.exceptionOrNull()
      assertTrue(deniedEx?.message?.contains("accepted or in progress", ignoreCase = true) == true)
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun indianMobileNormalizationAndDigitalIdIstDate_preventDuplicateCountryCode() {
    assertEquals("9876543210", normalizeIndianMobileDigits("+91 +919876543210"))
    assertEquals("9876543210", normalizeIndianMobileDigits("+91 98765 43210"))
    assertEquals("+919876543210", formatIndianPhoneDisplay("+919876543210"))
    assertTrue(isValidIndianMobileDigits("9876543210"))
    assertTrue(isValidIndianMobileDigits("6123456789"))
    assertFalse(isValidIndianMobileDigits("5876543210"))
    assertFalse(isValidIndianMobileDigits("98765"))

    assertEquals("27 Dec 2026", QrCodeGenerator.formatMemberSinceIst("2026-12-27T10:00:00Z"))
    assertEquals("28 Dec 2026", QrCodeGenerator.formatMemberSinceIst("2026-12-27T18:35:00Z"))

    WorkvayaMediaManager.clearSessionAvatarState()
    assertEquals(null, WorkvayaMediaManager.resolveProfilePhotoPath("provider-other", isCurrentAccount = false))
    assertEquals(null, WorkvayaMediaManager.resolveRemoteProfilePhotoUrl("provider-other", isCurrentAccount = false))
  }
}
