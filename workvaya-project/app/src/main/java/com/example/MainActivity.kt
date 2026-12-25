package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.media.WorkvayaMediaManager
import com.example.data.model.AppLanguage
import com.example.data.model.UserRole
import com.example.ui.admin.AdminMainScreen
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.OnboardingScreen
import com.example.ui.auth.RegisterScreen
import com.example.ui.auth.SplashScreen
import com.example.ui.auth.WelcomeScreen
import com.example.ui.customer.CustomerMainScreen
import com.example.ui.theme.WorkvayaTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    WorkvayaMediaManager.init(applicationContext)
    enableEdgeToEdge()
    setContent {
      WorkvayaTheme {
        val authViewModel: AuthViewModel = viewModel()
        val currentUser by authViewModel.currentUser.collectAsState()
        var currentScreen by remember { mutableStateOf("splash") }
        var authLanguage by remember { mutableStateOf(AppLanguage.EN) }

        val effectiveLanguage = currentUser?.language ?: authLanguage
        val layoutDirection = if (effectiveLanguage == AppLanguage.UR) {
          LayoutDirection.Rtl
        } else {
          LayoutDirection.Ltr
        }

        val signOutAction: () -> Unit = {
          authViewModel.logout()
          currentScreen = "welcome"
        }

        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
          when {
            currentScreen == "splash" -> {
              SplashScreen(
                onFinished = {
                  val user = authViewModel.currentUser.value
                  currentScreen = when {
                    user == null -> "welcome"
                    !user.onboardingCompleted -> "onboarding"
                    else -> "main"
                  }
                }
              )
            }
            currentUser == null && currentScreen == "welcome" -> {
              WelcomeScreen(
                viewModel = authViewModel,
                selectedLanguage = authLanguage,
                onLanguageChange = { authLanguage = it },
                onSignInClick = { currentScreen = "login" },
                onSignUpClick = { currentScreen = "register" },
                onGoogleLoginSuccess = {
                  currentScreen = if (authViewModel.currentUser.value?.onboardingCompleted == true) "main" else "onboarding"
                }
              )
            }
            currentScreen == "register" -> {
              RegisterScreen(
                viewModel = authViewModel,
                onRegisterSuccess = { currentScreen = "onboarding" },
                onBackToLogin = { currentScreen = "login" }
              )
            }
            currentUser == null || currentScreen == "login" -> {
              LoginScreen(
                viewModel = authViewModel,
                selectedLanguage = authLanguage,
                onLanguageChange = { authLanguage = it },
                onBackToWelcome = { currentScreen = "welcome" },
                onLoginSuccess = {
                  currentScreen = if (authViewModel.currentUser.value?.onboardingCompleted == true) "main" else "onboarding"
                },
                onNavigateRegister = { currentScreen = "register" }
              )
            }
            currentUser?.onboardingCompleted != true || currentScreen == "onboarding" -> {
              OnboardingScreen(
                viewModel = authViewModel,
                user = currentUser!!,
                onComplete = { currentScreen = "main" },
                onSignOut = signOutAction
              )
            }
            currentUser?.activeRole == UserRole.PLATFORM_STAFF -> {
              AdminMainScreen(authViewModel = authViewModel, onLogout = signOutAction)
            }
            else -> {
              CustomerMainScreen(authViewModel = authViewModel, onLogout = signOutAction)
            }
          }
        }
      }
    }
  }
}
