package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.firebase.GoogleSignInResult
import com.example.data.firebase.WorkvayaFirestoreRepository
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.signOutFromFirebase
import com.example.data.location.IndiaLgdRepository
import com.example.data.media.WorkvayaMediaManager
import com.example.data.model.AppLanguage
import com.example.data.model.ServiceArea
import com.example.data.model.UserLocation
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMode
import com.example.data.remote.GoogleAuthRequestDto
import com.example.data.remote.WorkvayaApiClient
import com.example.ui.admin.AdminMainScreen
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.EmailOtpVerificationScreen
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.OnboardingScreen
import com.example.ui.auth.PasswordRecoveryScreen
import com.example.ui.auth.RegisterScreen
import com.example.ui.auth.SplashScreen
import com.example.ui.auth.WelcomeScreen
import com.example.ui.customer.CustomerMainScreen
import com.example.ui.employer.EmployerMainScreen
import com.example.ui.provider.ProviderMainScreen
import com.example.ui.theme.WorkvayaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    WorkvayaMediaManager.init(applicationContext)
    com.example.data.repository.WorkvayaRepository.initWorkspaceStorage(applicationContext)
    WorkvayaApiClient.configureBaseUrl(BuildConfig.WORKVAYA_API_BASE_URL)
    enableEdgeToEdge()
    setContent {
      WorkvayaTheme {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val credentialManager = remember(context) { CredentialManager.create(context) }
        val authViewModel: AuthViewModel = viewModel()
        val currentUser by authViewModel.currentUser.collectAsState()
        val activeWorkspace by authViewModel.activeWorkspace.collectAsState()
        var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
        var hadVerifiedFirebaseSession by remember { mutableStateOf(Firebase.auth.currentUser != null) }
        var isGoogleExchangeRunning by remember { mutableStateOf(false) }
        var currentScreen by remember { mutableStateOf("splash") }
        var authLanguage by remember { mutableStateOf(AppLanguage.EN) }
        var pendingVerifyEmail by remember { mutableStateOf("") }
        var recoveryInitialEmail by remember { mutableStateOf("") }
        var sessionChecked by remember { mutableStateOf(false) }

        fun parseBackendError(raw: String?, fallback: String): String {
          if (raw.isNullOrBlank()) return fallback
          return try {
            val json = JSONObject(raw)
            val msg = json.optString("message")
            msg.takeIf { it.isNotBlank() } ?: fallback
          } catch (_: Exception) {
            fallback
          }
        }

        suspend fun completeGoogleSession(
          fbUser: FirebaseUser,
          googleIdToken: String?,
          selectedLanguage: AppLanguage,
          onDone: (String?) -> Unit
        ) {
          val email = fbUser.email?.trim().orEmpty()
          if (email.isBlank()) {
            Firebase.auth.signOut()
            onDone("Your Google account did not share a verified email address.")
            return
          }
          val fallbackName = fbUser.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore('@')
          val firestoreRepo = WorkvayaFirestoreRepository(context)
          val existingProfile = firestoreRepo.getUserProfile().getOrNull()
          val returningCompleted = existingProfile != null
          val savedLang = existingProfile?.languageCode?.let { code ->
            AppLanguage.entries.firstOrNull { it.name == code }
          } ?: selectedLanguage
          val firestoreRole = when (existingProfile?.activeRole) {
            "PARTNER" -> UserRole.PARTNER
            else -> UserRole.CUSTOMER
          }

          // Marketplace calls validate the actual Firebase ID token, not a second Google identity.
          val restored = authViewModel.loginWithGoogle(
            email = email,
            name = fallbackName,
            onboardingCompletedOverride = if (returningCompleted) true else null,
            preferredRole = firestoreRole
          )
          authViewModel.updateLanguage(savedLang)
          if (existingProfile != null) {
            val savedAreas = firestoreRepo.getServiceAreas().getOrNull()?.map { a ->
              ServiceArea(
                id = a.id,
                label = a.label,
                latitude = a.latitude,
                longitude = a.longitude,
                radiusKm = a.radiusKm,
                isPrimary = a.isPrimary
              )
            }
            authViewModel.hydrateWorkspaceAndAreas(
              authorizedWorkspaces = existingProfile.authorizedWorkspaces,
              activeWorkspace = WorkspaceMode.fromKey(existingProfile.activeWorkspace),
              serviceAreas = savedAreas
            )
            firestoreRepo.getPrimaryAddress().getOrNull()?.let { addr ->
              authViewModel.updateLocation(
                UserLocation(
                  country = "India",
                  state = addr.stateName,
                  district = addr.districtName,
                  cityOrVillage = addr.villageOrLocality,
                  mandalOrTaluk = addr.subDistrictName,
                  pinCode = addr.pinCode,
                  stateCode = addr.stateCode,
                  districtCode = addr.districtCode,
                  subDistrictCode = addr.subDistrictCode,
                  postOffice = addr.postOffice,
                  landmark = addr.landmark,
                  detailedAddress = addr.detailedAddress,
                  latitude = addr.latitude,
                  longitude = addr.longitude,
                  isConfirmed = addr.isConfirmed
                )
              )
            }
          }
          firestoreRepo.ensureUserProfile(
            displayName = existingProfile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName,
            email = email,
            languageCode = savedLang.name,
            city = existingProfile?.city.orEmpty(),
            activeRole = if (restored.activeRole == UserRole.PARTNER) "PARTNER" else "CUSTOMER",
            activeWorkspace = existingProfile?.activeWorkspace ?: "CUSTOMER",
            authorizedWorkspaces = existingProfile?.authorizedWorkspaces ?: listOf("CUSTOMER")
          )
          firebaseUser = fbUser
          hadVerifiedFirebaseSession = true
          sessionChecked = true
          currentScreen = if (restored.onboardingCompleted) "main" else "onboarding"
          onDone(null)
        }

        DisposableEffect(Unit) {
          val listener = FirebaseAuth.AuthStateListener { auth ->
            val nextUser = auth.currentUser
            firebaseUser = nextUser
            if (nextUser != null) {
              hadVerifiedFirebaseSession = true
            } else if (
              hadVerifiedFirebaseSession &&
              sessionChecked &&
              !isGoogleExchangeRunning
            ) {
              // Force back to welcome only if an active verified Firebase session actually disappeared.
              hadVerifiedFirebaseSession = false
              authViewModel.logout()
              WorkvayaApiClient.clearSession()
              currentScreen = "welcome"
            }
          }
          Firebase.auth.addAuthStateListener(listener)
          onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }

        // Preload authoritative India LGD directory off the main thread & restore existing session.
        LaunchedEffect(Unit) {
          scope.launch { IndiaLgdRepository.ensureLoaded(context) }
          attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { fbUser ->
              isGoogleExchangeRunning = true
              scope.launch {
                try {
                  val isGoogleProvider = fbUser.providerData.any { it.providerId == "google.com" }
                  if (!isGoogleProvider) {
                    try {
                      fbUser.reload().await()
                    } catch (_: FirebaseAuthInvalidUserException) {
                      Firebase.auth.signOut()
                      firebaseUser = null
                      hadVerifiedFirebaseSession = false
                      authViewModel.logout()
                      WorkvayaApiClient.clearSession()
                      if (currentScreen != "splash") currentScreen = "welcome"
                      return@launch
                    } catch (_: Exception) {
                      // Preserve cached state when temporarily offline.
                    }
                  }
                  val email = fbUser.email?.takeIf { it.isNotBlank() }
                  if (email == null) {
                    sessionChecked = true
                    return@launch
                  }
                  val idToken = if (isGoogleProvider) {
                    try {
                      fbUser.getIdToken(false).await().token
                    } catch (_: Exception) {
                      null
                    }
                  } else null
                  val firestoreRepo = WorkvayaFirestoreRepository(context)
                  val existingProfile = firestoreRepo.getUserProfile().getOrNull()
                  val returningCompleted = existingProfile != null
                  val fallbackName = existingProfile?.displayName?.takeIf { it.isNotBlank() }
                    ?: fbUser.displayName?.takeIf { it.isNotBlank() }
                    ?: email.substringBefore('@')
                  val savedLang = existingProfile?.languageCode?.let { code ->
                    AppLanguage.entries.firstOrNull { it.name == code }
                  } ?: authLanguage
                  val preferredRole = when (existingProfile?.activeRole) {
                    "PARTNER" -> UserRole.PARTNER
                    else -> UserRole.CUSTOMER
                  }

                  val restored = if (isGoogleProvider) {
                    authViewModel.loginWithGoogle(
                      email = email,
                      name = fallbackName,
                      onboardingCompletedOverride = if (returningCompleted) true else null,
                      preferredRole = preferredRole
                    )
                  } else {
                    authViewModel.restoreFirebaseUser(
                      email = email,
                      name = fallbackName,
                      emailVerified = fbUser.isEmailVerified,
                      googleLinked = false,
                      onboardingCompletedOverride = if (returningCompleted) true else null,
                      preferredRole = preferredRole
                    )
                  }
                  authViewModel.updateLanguage(savedLang)
                  if (existingProfile != null && (isGoogleProvider || fbUser.isEmailVerified)) {
                    val savedAreas = firestoreRepo.getServiceAreas().getOrNull()?.map { a ->
                      ServiceArea(
                        id = a.id,
                        label = a.label,
                        latitude = a.latitude,
                        longitude = a.longitude,
                        radiusKm = a.radiusKm,
                        isPrimary = a.isPrimary
                      )
                    }
                    authViewModel.hydrateWorkspaceAndAreas(
                      authorizedWorkspaces = existingProfile.authorizedWorkspaces,
                      activeWorkspace = WorkspaceMode.fromKey(existingProfile.activeWorkspace),
                      serviceAreas = savedAreas
                    )
                    firestoreRepo.getPrimaryAddress().getOrNull()?.let { addr ->
                      authViewModel.updateLocation(
                        UserLocation(
                          country = "India",
                          state = addr.stateName,
                          district = addr.districtName,
                          cityOrVillage = addr.villageOrLocality,
                          mandalOrTaluk = addr.subDistrictName,
                          pinCode = addr.pinCode,
                          stateCode = addr.stateCode,
                          districtCode = addr.districtCode,
                          subDistrictCode = addr.subDistrictCode,
                          postOffice = addr.postOffice,
                          landmark = addr.landmark,
                          detailedAddress = addr.detailedAddress,
                          latitude = addr.latitude,
                          longitude = addr.longitude,
                          isConfirmed = addr.isConfirmed
                        )
                      )
                    }
                  }
                  if (isGoogleProvider || fbUser.isEmailVerified) {
                    firestoreRepo.ensureUserProfile(
                      displayName = fallbackName,
                      email = email,
                      languageCode = savedLang.name,
                      city = existingProfile?.city.orEmpty(),
                      activeRole = if (restored.activeRole == UserRole.PARTNER) "PARTNER" else "CUSTOMER",
                      activeWorkspace = existingProfile?.activeWorkspace ?: "CUSTOMER",
                      authorizedWorkspaces = existingProfile?.authorizedWorkspaces ?: listOf("CUSTOMER")
                    )
                  }
                  firebaseUser = fbUser
                  hadVerifiedFirebaseSession = true
                  if (!isGoogleProvider && !fbUser.isEmailVerified) {
                    pendingVerifyEmail = email
                    if (currentScreen == "welcome" || currentScreen == "login") {
                      currentScreen = "email_otp"
                    }
                  } else if (currentScreen == "welcome" || currentScreen == "login") {
                    currentScreen = if (authViewModel.currentUser.value?.onboardingCompleted == true) "main" else "onboarding"
                  }
                } finally {
                  isGoogleExchangeRunning = false
                  sessionChecked = true
                }
              }
            },
            onUnauthenticated = {
              if (!isGoogleExchangeRunning && hadVerifiedFirebaseSession) {
                hadVerifiedFirebaseSession = false
                authViewModel.logout()
                WorkvayaApiClient.clearSession()
              }
              sessionChecked = true
            },
            scope = scope
          )
        }

        LaunchedEffect(currentScreen, firebaseUser?.uid, activeWorkspace, currentUser?.location?.publicAreaLabel()) {
          if (currentScreen == "main" && firebaseUser != null && currentUser?.onboardingCompleted == true) {
            while (true) {
              com.example.data.repository.WorkvayaRepository.refreshMarketplace()
              kotlinx.coroutines.delay(15000)
            }
          }
        }

        val effectiveLanguage = currentUser?.language ?: authLanguage
        val layoutDirection = if (effectiveLanguage == AppLanguage.UR) {
          LayoutDirection.Rtl
        } else {
          LayoutDirection.Ltr
        }

        val signOutAction: () -> Unit = {
          WorkvayaApiClient.clearSession()
          hadVerifiedFirebaseSession = false
          signOutFromFirebase(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = {
              authViewModel.logout()
              firebaseUser = null
              pendingVerifyEmail = ""
              recoveryInitialEmail = ""
              currentScreen = "welcome"
            }
          )
        }

        // Prevent returning to any protected dashboard via Back button after signing out.
        if (currentUser == null && (currentScreen == "welcome" || currentScreen == "login")) {
          BackHandler {
            if (currentScreen == "login") {
              currentScreen = "welcome"
            } else {
              finish()
            }
          }
        }

        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
          when {
            currentScreen == "splash" -> {
              SplashScreen(
                onFinished = {
                  val user = authViewModel.currentUser.value
                  currentScreen = when {
                    user == null -> "welcome"
                    !user.emailVerified && !user.googleLinked -> {
                      pendingVerifyEmail = user.email
                      "email_otp"
                    }
                    !user.onboardingCompleted -> "onboarding"
                    else -> "main"
                  }
                }
              )
            }
            currentScreen == "password_recovery" -> {
              PasswordRecoveryScreen(
                initialEmail = recoveryInitialEmail,
                onBack = { currentScreen = "login" },
                onResetComplete = { currentScreen = "login" }
              )
            }
            currentScreen == "register" -> {
              RegisterScreen(
                viewModel = authViewModel,
                onRegisterSuccess = { registeredEmail ->
                  pendingVerifyEmail = registeredEmail
                  currentScreen = "email_otp"
                },
                onBackToLogin = { currentScreen = "login" }
              )
            }
            currentScreen == "email_otp" -> {
              EmailOtpVerificationScreen(
                email = pendingVerifyEmail.ifBlank { currentUser?.email.orEmpty() },
                onVerified = {
                  authViewModel.markEmailVerified()
                  currentScreen = if (authViewModel.currentUser.value?.onboardingCompleted == true) "main" else "onboarding"
                },
                onBack = {
                  signOutAction()
                }
              )
            }
            currentUser == null && currentScreen == "welcome" -> {
              WelcomeScreen(
                selectedLanguage = authLanguage,
                onLanguageChange = { authLanguage = it },
                onSignInClick = { currentScreen = "login" },
                onSignUpClick = { currentScreen = "register" },
                onGoogleAuthResult = { result, selectedLang, onDone ->
                  isGoogleExchangeRunning = true
                  scope.launch {
                    try {
                      completeGoogleSession(
                        fbUser = result.firebaseUser,
                        googleIdToken = result.googleIdToken,
                        selectedLanguage = selectedLang,
                        onDone = onDone
                      )
                    } finally {
                      isGoogleExchangeRunning = false
                    }
                  }
                }
              )
            }
            currentUser == null -> {
              LoginScreen(
                viewModel = authViewModel,
                selectedLanguage = authLanguage,
                onLanguageChange = { authLanguage = it },
                onBackToWelcome = { currentScreen = "welcome" },
                onForgotPassword = { prefill ->
                  recoveryInitialEmail = prefill
                  currentScreen = "password_recovery"
                },
                onLoginSuccess = {
                  val user = authViewModel.currentUser.value
                  currentScreen = when {
                    user == null -> "welcome"
                    !user.emailVerified && !user.googleLinked -> {
                      pendingVerifyEmail = user.email
                      "email_otp"
                    }
                    !user.onboardingCompleted -> "onboarding"
                    else -> "main"
                  }
                },
                onNavigateRegister = { currentScreen = "register" }
              )
            }
            currentUser?.onboardingCompleted != true || currentScreen == "onboarding" -> {
              key(firebaseUser?.uid ?: currentUser?.id ?: "onboarding") {
                OnboardingScreen(
                  viewModel = authViewModel,
                  user = currentUser!!,
                  onComplete = { currentScreen = "main" },
                  onSignOut = signOutAction
                )
              }
            }
            // Strict role-based dashboard routing (never accessible without authenticated currentUser).
            currentUser?.activeRole == UserRole.PLATFORM_STAFF -> {
              key(firebaseUser?.uid ?: currentUser?.id ?: "staff", activeWorkspace) {
                AdminMainScreen(authViewModel = authViewModel, onLogout = signOutAction)
              }
            }
            activeWorkspace == WorkspaceMode.WORKER_PROVIDER ||
              activeWorkspace == WorkspaceMode.BOTH -> {
              key(firebaseUser?.uid ?: currentUser?.id ?: "provider", activeWorkspace) {
                ProviderMainScreen(authViewModel = authViewModel, onLogout = signOutAction)
              }
            }
            else -> {
              key(firebaseUser?.uid ?: currentUser?.id ?: "customer", activeWorkspace) {
                CustomerMainScreen(authViewModel = authViewModel, onLogout = signOutAction)
              }
            }
          }
        }
      }
    }
  }
}
