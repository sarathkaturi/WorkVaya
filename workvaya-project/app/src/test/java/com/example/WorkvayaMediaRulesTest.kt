package com.example

import com.example.data.media.MediaAttachment
import com.example.data.media.MediaPurpose
import com.example.data.media.MediaUploadState
import com.example.data.media.MediaValidationRules
import com.example.data.media.MediaVisibility
import com.example.data.model.SuperAppCatalog
import com.example.data.repository.WorkvayaRepository
import org.junit.Assert.*
import org.junit.Test

/**
 * Automated JVM tests verifying WORKVAYA's shared Camera & Media validation rules,
 * privacy isolation, SHA-256 deduplication, 14-category mapping, and repository integration.
 */
class WorkvayaMediaRulesTest {

  @Test
  fun magicByteSniffing_acceptsRealImageHeaders_andRejectsSpoofedFiles() {
    val jpegHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)
    val pngHeader = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)
    val webpHeader = "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.ISO_8859_1)
    val spoofedPdf = "%PDF-1.7\nfake-image".toByteArray(Charsets.ISO_8859_1)

    assertEquals("image/jpeg", MediaValidationRules.sniffImageMimeType(jpegHeader))
    assertEquals("image/png", MediaValidationRules.sniffImageMimeType(pngHeader))
    assertEquals("image/webp", MediaValidationRules.sniffImageMimeType(webpHeader))
    assertNull(MediaValidationRules.sniffImageMimeType(spoofedPdf))

    val rejected = MediaValidationRules.validateUpload("image/jpeg", 2048L, spoofedPdf, MediaPurpose.PROFILE_AVATAR)
    assertTrue("Spoofed file disguised as JPEG must be rejected", rejected.isFailure)
  }

  @Test
  fun sizeLimit_andMimeAllowlist_areEnforced() {
    val jpegHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)
    assertTrue(MediaValidationRules.validateUpload("image/svg+xml", 1024L, jpegHeader, MediaPurpose.PRODUCT_LISTING).isFailure)
    assertTrue(MediaValidationRules.validateUpload("image/jpeg", 0L, jpegHeader, MediaPurpose.PRODUCT_LISTING).isFailure)
    assertTrue(MediaValidationRules.validateUpload("image/jpeg", 6L * 1024 * 1024, jpegHeader, MediaPurpose.PROFILE_AVATAR).isFailure)
    assertTrue(MediaValidationRules.validateUpload("image/jpeg", 2L * 1024 * 1024, jpegHeader, MediaPurpose.PROFILE_AVATAR).isSuccess)
  }

  @Test
  fun privateEvidence_healthcare_andDocuments_areNeverExposedPublicly() {
    assertEquals(
      MediaVisibility.PRIVATE_EVIDENCE,
      MediaValidationRules.enforceSafeVisibility(MediaPurpose.INCIDENT_REPORT, MediaVisibility.PUBLIC_PROFILE)
    )
    assertEquals(
      MediaVisibility.PRIVATE_EVIDENCE,
      MediaValidationRules.enforceSafeVisibility(MediaPurpose.RETURN_DISPUTE, MediaVisibility.PUBLIC_PROFILE)
    )
    assertEquals(
      MediaVisibility.PRIVATE_EVIDENCE,
      MediaValidationRules.enforceSafeVisibility(MediaPurpose.DELIVERY_DROPOFF, MediaVisibility.PUBLIC_PROFILE)
    )
    assertEquals(
      MediaVisibility.RESTRICTED_DOCUMENT,
      MediaValidationRules.enforceSafeVisibility(MediaPurpose.VERIFICATION_DOC, MediaVisibility.PUBLIC_PROFILE)
    )
    assertEquals(
      MediaVisibility.RESTRICTED_HEALTHCARE,
      MediaValidationRules.enforceSafeVisibility(MediaPurpose.HEALTHCARE_PRIVATE, MediaVisibility.PUBLIC_PROFILE)
    )

    val healthcare = MediaAttachment(
      id = "med_hc_1",
      ownerUserId = "u_patient",
      entityRef = "booking:hc1",
      purpose = MediaPurpose.HEALTHCARE_PRIVATE,
      localPath = "/tmp/hc.jpg",
      thumbnailPath = "/tmp/hc_t.jpg",
      fileName = "hc.jpg",
      mimeType = "image/jpeg",
      sizeBytes = 1024L,
      uploadState = MediaUploadState.LOCAL_READY
    )
    assertTrue(MediaValidationRules.canViewerAccess(healthcare, viewerUserId = "u_patient", isPlatformStaff = false))
    assertFalse("Unrelated user must not access healthcare photo", MediaValidationRules.canViewerAccess(healthcare, viewerUserId = "u_other", isPlatformStaff = false))
    assertFalse("General platform staff must not bypass patient-doctor privacy", MediaValidationRules.canViewerAccess(healthcare, viewerUserId = "u_staff", isPlatformStaff = true))
    assertTrue(MediaValidationRules.canViewerAccess(healthcare, viewerUserId = "u_doctor", isPlatformStaff = false, isTransactionParticipant = true))
  }

  @Test
  fun allFourteenCategories_mapToDedicatedMediaPurposes_andRepositoryPersistsAttachments() {
    assertEquals(14, SuperAppCatalog.categories.size)
    SuperAppCatalog.categories.forEach { cat ->
      val (purpose, hint) = MediaValidationRules.purposeForCategory(cat.id)
      assertNotNull(purpose)
      assertTrue("Hint missing for ${cat.id}", hint.isNotBlank())
    }
    assertEquals(
      MediaVisibility.RESTRICTED_HEALTHCARE,
      MediaValidationRules.purposeForCategory("cat_healthcare").first.defaultVisibility
    )

    val hashA = MediaValidationRules.sha256Hex("sample-image-bytes".toByteArray())
    val hashB = MediaValidationRules.sha256Hex("sample-image-bytes".toByteArray())
    val hashC = MediaValidationRules.sha256Hex("different-bytes".toByteArray())
    assertEquals(hashA, hashB)
    assertNotEquals(hashA, hashC)

    // Verify profile photo persists cleanly in repository using an isolated test fixture
    WorkvayaRepository.logout()
    val fixture = WorkvayaRepository.registerAccount(
      name = "Media Fixture",
      email = "media.fixture@workvaya.in",
      phone = "9999911111"
    )
    assertTrue(fixture.isSuccess)
    val userId = fixture.getOrThrow().id
    WorkvayaRepository.updateProfilePhoto(userId, "/private/avatar_test.jpg")
    assertEquals("/private/avatar_test.jpg", WorkvayaRepository.currentUser.value?.profilePhotoUri)
    assertEquals(
      "/private/avatar_test.jpg",
      WorkvayaRepository.users.value.firstOrNull { it.id == userId }?.profilePhotoUri
    )

    WorkvayaRepository.updateProfilePhoto(userId, null)
    assertNull(WorkvayaRepository.currentUser.value?.profilePhotoUri)
    assertNull(WorkvayaRepository.users.value.firstOrNull { it.id == userId }?.profilePhotoUri)
    WorkvayaRepository.logout()
  }
}
