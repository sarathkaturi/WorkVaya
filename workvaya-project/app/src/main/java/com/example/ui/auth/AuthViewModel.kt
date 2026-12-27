package com.example.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import kotlinx.coroutines.flow.StateFlow

class AuthViewModel : ViewModel() {
  val currentUser: StateFlow<User?> = WorkvayaRepository.currentUser
  val activeWorkspace: StateFlow<WorkspaceMode> = WorkvayaRepository.activeWorkspace
  val isDigitalIdAvailable: StateFlow<Boolean> = WorkvayaRepository.isDigitalIdAvailable
  val isDemoMode: StateFlow<Boolean> = WorkvayaRepository.isDemoMode
  val users: StateFlow<List<User>> = WorkvayaRepository.users
  val emailLogs: StateFlow<List<EmailLog>> = WorkvayaRepository.emailLogs
  val notifications: StateFlow<List<AppNotification>> = WorkvayaRepository.notifications

  fun loginWithEmail(email: String): Result<User> = WorkvayaRepository.loginWithEmail(email)
  fun loginWithPhone(phone: String): Result<User> = WorkvayaRepository.loginWithPhone(phone)
  fun loginWithGoogle(
    email: String,
    name: String,
    onboardingCompletedOverride: Boolean? = null,
    preferredRole: UserRole? = null
  ): User = WorkvayaRepository.loginWithGoogle(email, name, onboardingCompletedOverride, preferredRole)
  fun restoreFirebaseUser(
    email: String,
    name: String,
    emailVerified: Boolean,
    googleLinked: Boolean,
    onboardingCompletedOverride: Boolean? = null,
    preferredRole: UserRole? = null
  ): User = WorkvayaRepository.restoreFirebaseUser(
    email = email,
    name = name,
    emailVerified = emailVerified,
    googleLinked = googleLinked,
    onboardingCompletedOverride = onboardingCompletedOverride,
    preferredRole = preferredRole
  )
  fun applyBackendSession(
    userId: String,
    workVayaId: String,
    email: String,
    name: String,
    accountType: String,
    partnerCapabilities: List<String>,
    staffProfile: String,
    onboardingCompletedOverride: Boolean? = null,
    googleLinked: Boolean = true
  ): User = WorkvayaRepository.applyBackendSession(
    userId = userId,
    workVayaId = workVayaId,
    email = email,
    name = name,
    accountType = accountType,
    partnerCapabilities = partnerCapabilities,
    staffProfile = staffProfile,
    onboardingCompletedOverride = onboardingCompletedOverride,
    googleLinked = googleLinked
  )
  fun register(name: String, email: String, phone: String): Result<User> =
    WorkvayaRepository.registerAccount(name, email, phone)
  fun markEmailVerified() = WorkvayaRepository.markEmailVerified()
  fun applyAsPartner(businessName: String, category: String, experience: String) =
    WorkvayaRepository.applyAsPartner(businessName, category, experience)
  fun updateProfileDetails(name: String, phone: String, headline: String, bio: String) =
    WorkvayaRepository.updateProfileDetails(name, phone, headline, bio)

  fun completeOnboarding(
    name: String,
    email: String,
    language: AppLanguage,
    location: UserLocation,
    selectedRoles: List<UserRole>,
    headline: String,
    education: String,
    experience: String,
    expectedSalary: String,
    companyName: String,
    skills: List<String>,
    verifyIdConsent: Boolean
  ) {
    WorkvayaRepository.completeOnboarding(
      name = name,
      email = email,
      language = language,
      location = location,
      selectedRoles = selectedRoles,
      headline = headline,
      education = education,
      experience = experience,
      expectedSalary = expectedSalary,
      companyName = companyName,
      skills = skills,
      verifyIdConsent = verifyIdConsent
    )
  }

  fun switchRole(role: UserRole) = WorkvayaRepository.switchRole(role)
  fun switchWorkspace(mode: WorkspaceMode): Boolean = WorkvayaRepository.switchWorkspace(mode)
  fun persistWorkspaceSelection(context: Context) = WorkvayaRepository.persistWorkspaceSelectionAsync(context)
  fun activateWorkspace(
    mode: WorkspaceMode,
    headline: String = "",
    businessName: String = "",
    category: String = "",
    experience: String = ""
  ) = WorkvayaRepository.activateWorkspace(mode, headline, businessName, category, experience)
  fun hydrateWorkspaceAndAreas(
    authorizedWorkspaces: List<String>,
    activeWorkspace: WorkspaceMode,
    serviceAreas: List<ServiceArea>? = null
  ) = WorkvayaRepository.hydrateWorkspaceAndAreas(authorizedWorkspaces, activeWorkspace, serviceAreas)
  fun addRole(role: UserRole) = WorkvayaRepository.addRoleToCurrentUser(role)
  fun updateLanguage(language: AppLanguage) = WorkvayaRepository.updateLanguage(language)
  fun updateLocation(location: UserLocation) = WorkvayaRepository.updateLocation(location)
  fun addServiceArea(area: ServiceArea) = WorkvayaRepository.addServiceArea(area)
  fun updateServiceArea(area: ServiceArea) = WorkvayaRepository.updateServiceArea(area)
  fun removeServiceArea(areaId: String) = WorkvayaRepository.removeServiceArea(areaId)
  fun logout() = WorkvayaRepository.logout()
}
