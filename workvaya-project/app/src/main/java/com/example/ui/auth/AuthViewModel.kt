package com.example.ui.auth

import androidx.lifecycle.ViewModel
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import kotlinx.coroutines.flow.StateFlow

class AuthViewModel : ViewModel() {
  val currentUser: StateFlow<User?> = WorkvayaRepository.currentUser
  val users: StateFlow<List<User>> = WorkvayaRepository.users
  val emailLogs: StateFlow<List<EmailLog>> = WorkvayaRepository.emailLogs
  val notifications: StateFlow<List<AppNotification>> = WorkvayaRepository.notifications

  fun loginWithEmail(email: String): Result<User> = WorkvayaRepository.loginWithEmail(email)
  fun loginWithPhone(phone: String): Result<User> = WorkvayaRepository.loginWithPhone(phone)
  fun loginWithGoogle(email: String, name: String): User = WorkvayaRepository.loginWithGoogle(email, name)
  fun register(name: String, email: String, phone: String): Result<User> =
    WorkvayaRepository.registerAccount(name, email, phone)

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
  fun addRole(role: UserRole) = WorkvayaRepository.addRoleToCurrentUser(role)
  fun updateLanguage(language: AppLanguage) = WorkvayaRepository.updateLanguage(language)
  fun updateLocation(location: UserLocation) = WorkvayaRepository.updateLocation(location)
  fun logout() = WorkvayaRepository.logout()
}
