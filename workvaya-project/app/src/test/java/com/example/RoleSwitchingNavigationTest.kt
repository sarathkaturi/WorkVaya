package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMode
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.customer.CustomerMainScreen
import com.example.ui.provider.ProviderMainScreen
import com.example.ui.theme.WorkvayaTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoleSwitchingNavigationTest {

  @get:Rule
  val composeRule = createComposeRule()

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    WorkvayaRepository.logout()
    WorkvayaRepository.initWorkspaceStorage(context)
  }

  @After
  fun tearDown() {
    WorkvayaRepository.logout()
  }

  @Test
  fun allRoleTransitions_preserveAccountData_andPreventStaleOverwrite() {
    val reg = WorkvayaRepository.registerAccount(
      name = "Asha Devi",
      email = "asha.switch@workvaya.in",
      phone = "9999944444"
    )
    assertTrue(reg.isSuccess)
    val initialId = reg.getOrThrow().id
    val initialWorkVayaId = reg.getOrThrow().workVayaId

    // Unauthorized switch to WORKER_PROVIDER is blocked until activated
    assertFalse(WorkvayaRepository.switchWorkspace(WorkspaceMode.WORKER_PROVIDER))
    assertEquals(WorkspaceMode.CUSTOMER, WorkvayaRepository.activeWorkspace.value)

    // Activate WORKER_PROVIDER and BOTH (never grants PLATFORM_STAFF)
    WorkvayaRepository.activateWorkspace(
      mode = WorkspaceMode.WORKER_PROVIDER,
      headline = "Electrician",
      businessName = "Asha Electricals",
      category = "Home Services",
      experience = "4 years"
    )
    assertEquals(WorkspaceMode.WORKER_PROVIDER, WorkvayaRepository.activeWorkspace.value)
    assertFalse(WorkvayaRepository.currentUser.value?.roles?.contains(UserRole.PLATFORM_STAFF) == true)

    WorkvayaRepository.activateWorkspace(mode = WorkspaceMode.BOTH)
    assertEquals(WorkspaceMode.BOTH, WorkvayaRepository.activeWorkspace.value)

    // Verify all 6 transitions on the same account
    val transitions = listOf(
      WorkspaceMode.CUSTOMER,        // Both -> Customer
      WorkspaceMode.WORKER_PROVIDER, // Customer -> Worker
      WorkspaceMode.CUSTOMER,        // Worker -> Customer
      WorkspaceMode.BOTH,            // Customer -> Both
      WorkspaceMode.WORKER_PROVIDER, // Both -> Worker
      WorkspaceMode.BOTH             // Worker -> Both
    )
    for (target in transitions) {
      assertTrue("Expected switch to $target to succeed", WorkvayaRepository.switchWorkspace(target))
      assertEquals(target, WorkvayaRepository.activeWorkspace.value)
      assertEquals(target, WorkvayaRepository.currentUser.value?.activeWorkspace)
      assertEquals(initialId, WorkvayaRepository.currentUser.value?.id)
      assertEquals(initialWorkVayaId, WorkvayaRepository.currentUser.value?.workVayaId)
      assertFalse(WorkvayaRepository.currentUser.value?.roles?.contains(UserRole.PLATFORM_STAFF) == true)
    }

    // Switch to CUSTOMER, then simulate stale Firestore hydration: must NOT overwrite explicit switch
    assertTrue(WorkvayaRepository.switchWorkspace(WorkspaceMode.CUSTOMER))
    WorkvayaRepository.hydrateWorkspaceAndAreas(
      authorizedWorkspaces = listOf("CUSTOMER", "WORKER_PROVIDER", "BOTH"),
      activeWorkspace = WorkspaceMode.WORKER_PROVIDER
    )
    assertEquals(WorkspaceMode.CUSTOMER, WorkvayaRepository.activeWorkspace.value)

    // Simulate app restart: persisted local workspace is restored if no stale override conflicts
    WorkvayaRepository.logout()
    WorkvayaRepository.restoreFirebaseUser(
      email = "asha.switch@workvaya.in",
      name = "Asha Devi",
      emailVerified = true,
      googleLinked = false,
      onboardingCompletedOverride = true
    )
    WorkvayaRepository.hydrateWorkspaceAndAreas(
      authorizedWorkspaces = listOf("CUSTOMER", "WORKER_PROVIDER", "BOTH"),
      activeWorkspace = WorkspaceMode.WORKER_PROVIDER
    )
    assertEquals(WorkspaceMode.CUSTOMER, WorkvayaRepository.activeWorkspace.value)
  }

  @Test
  fun rootNavigation_switchesDashboardAndBottomNavImmediately_onAllTransitions() {
    WorkvayaRepository.registerAccount(
      name = "Kiran Rao",
      email = "kiran.nav@workvaya.in",
      phone = "9999955555"
    )
    WorkvayaRepository.activateWorkspace(
      mode = WorkspaceMode.WORKER_PROVIDER,
      headline = "Plumber",
      businessName = "Kiran Plumbing",
      category = "Home Services",
      experience = "3 years"
    )
    WorkvayaRepository.activateWorkspace(mode = WorkspaceMode.BOTH)
    assertTrue(WorkvayaRepository.switchWorkspace(WorkspaceMode.CUSTOMER))

    val viewModel = AuthViewModel()

    composeRule.setContent {
      WorkvayaTheme {
        val user by viewModel.currentUser.collectAsState()
        val activeWorkspace by viewModel.activeWorkspace.collectAsState()
        if (user != null) {
          when (activeWorkspace) {
            WorkspaceMode.WORKER_PROVIDER, WorkspaceMode.BOTH -> {
              key(user!!.id, activeWorkspace) {
                ProviderMainScreen(authViewModel = viewModel, onLogout = {})
              }
            }
            WorkspaceMode.CUSTOMER -> {
              key(user!!.id, activeWorkspace) {
                CustomerMainScreen(authViewModel = viewModel, onLogout = {})
              }
            }
          }
        }
      }
    }

    fun assertCustomerShellDisplayed() {
      composeRule.waitForIdle()
      composeRule.onNodeWithText("WORKVAYA").assertIsDisplayed()
      composeRule.onNodeWithText("Customer").assertIsDisplayed()
      composeRule.onNodeWithText("Home").assertIsDisplayed()
      composeRule.onNodeWithText("Services").assertIsDisplayed()
      composeRule.onNodeWithText("Profile").assertIsDisplayed()
      assertTrue(composeRule.onAllNodesWithText("Provider Dashboard").fetchSemanticsNodes().isEmpty())
      assertTrue(composeRule.onAllNodesWithText("Earnings").fetchSemanticsNodes().isEmpty())
      assertTrue(composeRule.onAllNodesWithText("Requests").fetchSemanticsNodes().isEmpty())
    }

    fun assertProviderShellDisplayed(expectedBadge: String) {
      composeRule.waitForIdle()
      composeRule.onNodeWithText("Provider Dashboard").assertIsDisplayed()
      composeRule.onNodeWithText(expectedBadge).assertIsDisplayed()
      composeRule.onNodeWithText("Dashboard").assertIsDisplayed()
      composeRule.onNodeWithText("Requests").assertIsDisplayed()
      composeRule.onNodeWithText("Services").assertIsDisplayed()
      composeRule.onNodeWithText("Earnings").assertIsDisplayed()
      composeRule.onNodeWithText("Profile").assertIsDisplayed()
    }

    // Start in Customer mode
    assertCustomerShellDisplayed()

    // 1. Customer -> Worker
    composeRule.runOnUiThread { assertTrue(viewModel.switchWorkspace(WorkspaceMode.WORKER_PROVIDER)) }
    assertProviderShellDisplayed(WorkspaceMode.WORKER_PROVIDER.shortLabel)

    // Navigate to Earnings tab in Worker mode, then switch Worker -> Customer and verify reset
    composeRule.onNodeWithText("Earnings").performClick()
    composeRule.waitForIdle()

    // 2. Worker -> Customer (bug scenario: badge AND dashboard/bottom nav must switch immediately)
    composeRule.runOnUiThread { assertTrue(viewModel.switchWorkspace(WorkspaceMode.CUSTOMER)) }
    assertCustomerShellDisplayed()

    // 3. Customer -> Both
    composeRule.runOnUiThread { assertTrue(viewModel.switchWorkspace(WorkspaceMode.BOTH)) }
    assertProviderShellDisplayed("Both")

    // 4. Both -> Customer
    composeRule.runOnUiThread { assertTrue(viewModel.switchWorkspace(WorkspaceMode.CUSTOMER)) }
    assertCustomerShellDisplayed()

    // 5. Customer -> Both -> Worker
    composeRule.runOnUiThread { assertTrue(viewModel.switchWorkspace(WorkspaceMode.BOTH)) }
    assertProviderShellDisplayed("Both")
    composeRule.onNodeWithText("Requests").performClick()
    composeRule.waitForIdle()

    composeRule.runOnUiThread { assertTrue(viewModel.switchWorkspace(WorkspaceMode.WORKER_PROVIDER)) }
    assertProviderShellDisplayed(WorkspaceMode.WORKER_PROVIDER.shortLabel)

    // 6. Worker -> Both
    composeRule.runOnUiThread { assertTrue(viewModel.switchWorkspace(WorkspaceMode.BOTH)) }
    assertProviderShellDisplayed("Both")
  }
}
