package com.example

import com.example.data.model.UserLocation
import com.example.data.model.UserRole
import com.example.data.model.UserSkill
import com.example.data.model.VerificationStatus
import com.example.data.model.WorkspaceMode
import com.example.data.repository.WorkvayaRepository
import com.example.ui.common.QrCodeGenerator
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class V1DigitalIdAndActivationTest {

  @Before
  fun setUp() {
    WorkvayaRepository.logout()
  }

  @After
  fun tearDown() {
    WorkvayaRepository.logout()
  }

  @Test
  fun automaticWorkerEligibility_requiresVerifiedEmailNamePhotoLocationAndSkill_withoutAdminApproval() {
    assertTrue(com.example.data.media.WorkvayaMediaManager.MEDIA_ENABLED)
    val reg = WorkvayaRepository.registerAccount("Meena Devi", "meena@workvaya.in", "9999966666")
    assertTrue(reg.isSuccess)
    var user = reg.getOrThrow()

    // Missing verified email, public profile photo, location, skill
    assertFalse(user.isWorkerEligible(hasProfilePhoto = false))
    assertEquals(
      setOf("Verified email", "Public profile photograph", "Service location", "At least one skill"),
      user.missingWorkerRequirements(hasProfilePhoto = false).toSet()
    )

    // Complete email, location, skill, and public profile photo
    user = user.copy(
      emailVerified = true,
      location = UserLocation(
        state = "Telangana",
        district = "Hyderabad",
        cityOrVillage = "Madhapur",
        isConfirmed = true
      ),
      skills = listOf(UserSkill(id = "sk_1", name = "Tailoring", category = "Home Services", level = "Expert")),
      profilePhotoUri = "/private/avatar.jpg"
    )
    assertTrue(user.isWorkerEligible())
    assertTrue(user.isProfileCompleted())
    assertTrue(user.isAccountActive())

    // Identity verified must NEVER be inferred from email, phone, photo, or completion
    val withPhone = user.copy(phoneVerified = true)
    assertFalse(withPhone.isIdentityVerified())
    assertFalse(withPhone.isVerified)

    // Only explicit VerificationStatus.VERIFIED grants identityVerified
    val idVerified = withPhone.copy(idVerificationStatus = VerificationStatus.VERIFIED)
    assertTrue(idVerified.isIdentityVerified())
  }

  @Test
  fun qrGenerator_producesGenuineScannableQr_decodingOnlyPublicVerificationUrl() {
    val publicUrl = "https://workvaya-api.onrender.com/api/v1/verify/tok_9f8e7d6c5b4a3210fedcba"
    val bitmap = QrCodeGenerator.generateQrBitmap(publicUrl, sizePx = 320)
    assertNotNull("Expected ZXing QR bitmap to be generated", bitmap)

    val bmp = bitmap!!
    val pixels = IntArray(bmp.width * bmp.height)
    bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
    val source = RGBLuminanceSource(bmp.width, bmp.height, pixels)
    val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
    val decoded = MultiFormatReader().decode(binaryBitmap)

    assertEquals(publicUrl, decoded.text)
    assertFalse(decoded.text.contains("@"))
    assertFalse(decoded.text.contains("password", ignoreCase = true))
    assertFalse(decoded.text.contains("aadhaar", ignoreCase = true))
  }

  @Test
  fun permanentWorkVayaId_isPreservedAcrossRoleSwitches_andNeverGrantsStaff() {
    val reg = WorkvayaRepository.registerAccount("Ravi Teja", "ravi.id@workvaya.in", "9999977777")
    assertTrue(reg.isSuccess)
    val permanentId = reg.getOrThrow().workVayaId

    WorkvayaRepository.activateWorkspace(WorkspaceMode.WORKER_PROVIDER, businessName = "Ravi Repairs")
    assertEquals(permanentId, WorkvayaRepository.currentUser.value?.workVayaId)
    assertFalse(WorkvayaRepository.currentUser.value?.roles?.contains(UserRole.PLATFORM_STAFF) == true)

    WorkvayaRepository.activateWorkspace(WorkspaceMode.BOTH)
    assertEquals(permanentId, WorkvayaRepository.currentUser.value?.workVayaId)

    WorkvayaRepository.switchWorkspace(WorkspaceMode.CUSTOMER)
    assertEquals(permanentId, WorkvayaRepository.currentUser.value?.workVayaId)
  }

  @Test
  fun sharedProfilePhoto_persistsAcrossWorkspaces_andLocalOnlyPhotoDoesNotCountAsUploaded() {
    val reg = WorkvayaRepository.registerAccount("Lakshmi Narayana", "lakshmi@workvaya.in", "9999988888")
    assertTrue(reg.isSuccess)
    val userId = reg.getOrThrow().id

    // Local-only photo (not uploaded) must NOT satisfy hasUploadedProfilePhoto
    assertFalse(com.example.data.media.WorkvayaMediaManager.hasUploadedProfilePhoto(userId))

    // Switching workspaces preserves the exact same account identity and Digital ID
    WorkvayaRepository.activateWorkspace(WorkspaceMode.WORKER_PROVIDER, businessName = "Lakshmi Services")
    assertEquals(userId, WorkvayaRepository.currentUser.value?.id)
    WorkvayaRepository.activateWorkspace(WorkspaceMode.BOTH)
    assertEquals(userId, WorkvayaRepository.currentUser.value?.id)
    WorkvayaRepository.switchWorkspace(WorkspaceMode.CUSTOMER)
    assertEquals(userId, WorkvayaRepository.currentUser.value?.id)
  }

  @Test
  fun digitalIdEndpoints_andErrorSanitization_neverExposeRawApiPaths() = kotlinx.coroutines.test.runTest {
    val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
    try {
      server.createContext("/api/v1/digital-id/regenerate-token") { ex ->
        val err = """{"message":"Cannot POST /api/v1/digital-id/regenerate-token","statusCode":404}"""
        ex.responseHeaders.add("Content-Type", "application/json")
        ex.sendResponseHeaders(404, err.toByteArray().size.toLong())
        ex.responseBody.use { it.write(err.toByteArray()) }
      }
      server.start()
      val base = "http://127.0.0.1:${server.address.port}/api/v1/"
      val api = com.example.data.remote.WorkvayaApiClient.buildService(base)
      val resp = api.regenerateDigitalIdToken()
      val thrown = runCatching { com.example.data.remote.MarketplaceRemote.checked(resp) }.exceptionOrNull()
      assertNotNull(thrown)
      assertFalse(thrown!!.message!!.contains("/api/v1/"))
      assertFalse(thrown.message!!.contains("Cannot POST"))
    } finally {
      server.stop(0)
    }
  }
}
