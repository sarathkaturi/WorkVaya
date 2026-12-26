package com.example

import com.example.data.location.IndiaLgdRepository
import com.example.data.location.IndiaPinCodeService
import com.example.data.location.PinLookupResult
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMode
import com.example.data.repository.WorkvayaRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Verifies authoritative India LGD location hierarchy, PIN code validation & multi-match parsing,
 * and secure workspace role switching invariants.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IndiaLocationAndRoleTest {

  @Before
  fun loadBundledLgdAssets() {
    if (!IndiaLgdRepository.isReady()) {
      val base = File("src/main/assets/lgd").takeIf { it.exists() }
        ?: File("app/src/main/assets/lgd")
      assertTrue("Bundled LGD assets directory must exist at ${base.path}", base.exists())
      IndiaLgdRepository.loadFromStreamsForTest(
        statesStream = File(base, "states.json").inputStream(),
        districtsStream = File(base, "districts.json").inputStream(),
        subDistrictsStream = File(base, "subdistricts.json").inputStream(),
        metaStream = File(base, "meta.json").inputStream()
      )
    }
  }

  @Test
  fun lgdDatasetHasAllStatesDistrictsAndSubDistrictsSorted() {
    val states = IndiaLgdRepository.allStates()
    assertEquals(36, states.size)
    assertEquals(states.map { it.name.lowercase() }.sorted(), states.map { it.name.lowercase() })

    val (tg, hyd, nampally) = IndiaLgdRepository.resolveCodes("Telangana", "Hyderabad", "Nampally")
    assertNotNull(tg)
    assertNotNull(hyd)
    assertNotNull(nampally)
    assertEquals("36", tg!!.code)

    val tgDistricts = IndiaLgdRepository.districtsForState(tg.code)
    assertEquals(33, tgDistricts.size)
    assertEquals(tgDistricts.map { it.name.lowercase() }.sorted(), tgDistricts.map { it.name.lowercase() })

    val hydMandals = IndiaLgdRepository.subDistrictsForDistrict(hyd!!.code)
    assertEquals(16, hydMandals.size)
    assertTrue(hydMandals.any { it.name.equals("Ameerpet", ignoreCase = true) })
    assertTrue(hydMandals.any { it.name.equals("Nampally", ignoreCase = true) })
    assertTrue(hydMandals.any { it.name.equals("Shaikpet", ignoreCase = true) })
    assertTrue(IndiaLgdRepository.meta()?.sourceName?.contains("Local Government Directory") == true)
  }

  @Test
  fun pinCodeValidationRejectsMalformedInputs() {
    assertTrue(IndiaPinCodeService.isValidIndianPin("500001"))
    assertTrue(IndiaPinCodeService.isValidIndianPin("110001"))
    assertFalse(IndiaPinCodeService.isValidIndianPin("000001"))
    assertFalse(IndiaPinCodeService.isValidIndianPin("50001"))
    assertFalse(IndiaPinCodeService.isValidIndianPin("5000001"))
    assertFalse(IndiaPinCodeService.isValidIndianPin("50000A"))
    assertFalse(IndiaPinCodeService.isValidIndianPin(""))
  }

  @Test
  fun pinLookupParsesMultipleAreasAndResolvesLgdCodes() {
    val sampleMultiPinJson = """
      [
        {
          "Message": "Number of pincode(s) found:2",
          "Status": "Success",
          "PostOffice": [
            {
              "Name": "Gandhi Bhawan (Hyderabad)",
              "BranchType": "Sub Post Office",
              "DeliveryStatus": "Non-Delivery",
              "Block": "Nampally",
              "District": "Hyderabad",
              "State": "Telangana",
              "Pincode": "500001"
            },
            {
              "Name": "Hyderabad GPO",
              "BranchType": "Head Post Office",
              "DeliveryStatus": "Delivery",
              "Block": "Himayatnagar",
              "District": "Hyderabad",
              "State": "Telangana",
              "Pincode": "500001"
            }
          ]
        }
      ]
    """.trimIndent()

    val res = IndiaPinCodeService.parsePinLookupJson("500001", sampleMultiPinJson)
    assertTrue(res is PinLookupResult.Success)
    val ok = res as PinLookupResult.Success
    assertEquals(2, ok.matches.size)
    assertEquals("36", ok.matches[0].stateCode)
    assertEquals("Hyderabad", ok.matches[0].districtName)
    assertTrue(ok.matches[0].subDistrictCode.isNotBlank())
    assertTrue(ok.matches[1].subDistrictCode.isNotBlank())
  }

  @Test
  fun pinLookupHandlesNotFoundGracefully() {
    val notFoundJson = """[{"Message":"No records found","Status":"Error","PostOffice":null}]"""
    val res = IndiaPinCodeService.parsePinLookupJson("999999", notFoundJson)
    assertTrue(res is PinLookupResult.NotFound)
  }

  @Test
  fun roleSwitchingEnforcesActivationAndBlocksPrivilegeEscalation() {
    WorkvayaRepository.logout()
    val user = WorkvayaRepository.loginWithGoogle("roleswitch.test@workvaya.in", "Role Switch User")
    assertEquals(WorkspaceMode.CUSTOMER, user.activeWorkspace)
    assertEquals(listOf("CUSTOMER"), user.authorizedWorkspaces)

    // Unactivated role cannot be switched directly
    assertFalse(WorkvayaRepository.switchWorkspace(WorkspaceMode.WORKER_PROVIDER))
    assertEquals(WorkspaceMode.CUSTOMER, WorkvayaRepository.currentUser.value?.activeWorkspace)

    // Activate Worker / Provider role -> can switch freely back and forth without logging out
    WorkvayaRepository.activateWorkspace(WorkspaceMode.WORKER_PROVIDER, headline = "Field Technician")
    assertEquals(WorkspaceMode.WORKER_PROVIDER, WorkvayaRepository.currentUser.value?.activeWorkspace)
    assertTrue(WorkvayaRepository.switchWorkspace(WorkspaceMode.CUSTOMER))
    assertTrue(WorkvayaRepository.switchWorkspace(WorkspaceMode.WORKER_PROVIDER))

    // Attempt to inject PLATFORM_STAFF via addRoleToCurrentUser -> blocked
    WorkvayaRepository.addRoleToCurrentUser(UserRole.PLATFORM_STAFF)
    assertFalse(WorkvayaRepository.currentUser.value?.roles?.contains(UserRole.PLATFORM_STAFF) == true)

    // Hydrate strips invalid/privileged workspace keys safely
    WorkvayaRepository.hydrateWorkspaceAndAreas(
      authorizedWorkspaces = listOf("CUSTOMER", "PLATFORM_STAFF", "ADMIN"),
      activeWorkspace = WorkspaceMode.BOTH
    )
    val sanitized = WorkvayaRepository.currentUser.value!!
    assertEquals(listOf("CUSTOMER"), sanitized.authorizedWorkspaces)
    assertEquals(WorkspaceMode.CUSTOMER, sanitized.activeWorkspace)
    WorkvayaRepository.logout()
  }
}
