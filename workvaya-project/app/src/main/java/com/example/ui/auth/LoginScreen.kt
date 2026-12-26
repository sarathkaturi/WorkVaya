package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.remote.LoginRequestDto
import com.example.data.remote.WorkvayaApiClient
import com.example.ui.common.LanguageSelectorDialog
import com.example.ui.common.WorkvayaBrandMark
import com.example.ui.theme.WorkvayaTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.google.firebase.auth.FirebaseAuth
import com.example.data.firebase.WorkvayaFirestoreRepository
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMode
import com.example.data.model.UserLocation
import org.json.JSONObject

/**
 * Clean WORKVAYA Sign-In Screen.
 * Zero pre-filled sample credentials and zero public Quick Demo Sign-In buttons.
 */
@Composable
fun LoginScreen(
  viewModel: AuthViewModel,
  selectedLanguage: AppLanguage = AppLanguage.EN,
  onLanguageChange: (AppLanguage) -> Unit = {},
  onBackToWelcome: (() -> Unit)? = null,
  onForgotPassword: (String) -> Unit = {},
  onLoginSuccess: () -> Unit,
  onNavigateRegister: () -> Unit
) {
  val scope = rememberCoroutineScope()
  val isBackendConfigured = true
  val context = LocalContext.current

  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf("") }
  var showLangDialog by remember { mutableStateOf(false) }

  WorkvayaTheme(darkTheme = true) {
    if (showLangDialog) {
      LanguageSelectorDialog(
        selectedLanguage = selectedLanguage,
        onSelect = onLanguageChange,
        onDismiss = { showLangDialog = false }
      )
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding(),
      contentAlignment = Alignment.TopCenter
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 520.dp)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (onBackToWelcome != null) {
            IconButton(onClick = onBackToWelcome) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
          } else {
            Spacer(modifier = Modifier.size(48.dp))
          }
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clickable { showLangDialog = true }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(Icons.Filled.Language, contentDescription = "Select Language", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
              Text(selectedLanguage.nativeName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            }
          }
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        ) {
          WorkvayaBrandMark(size = 88, onGradient = true)
          Text(
            "Sign in to WORKVAYA",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
          )
          Text(
            text = "Enter your email and password to continue.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

      Spacer(modifier = Modifier.height(4.dp))

      if (!isBackendConfigured) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
          ) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
              text = "Email/password sign-in requires the live WORKVAYA backend (WORKVAYA_API_BASE_URL). Use Continue with Google on the Welcome screen, or create an account / reset your password via Firebase Auth.",
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              style = MaterialTheme.typography.bodySmall
            )
          }
        }
      }

      OutlinedTextField(
        value = email,
        onValueChange = { email = it; errorMessage = "" },
        label = { Text("Email address") },
        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("login_email_input"),
        shape = RoundedCornerShape(16.dp),
        singleLine = true
      )

      OutlinedTextField(
        value = password,
        onValueChange = { password = it; errorMessage = "" },
        label = { Text("Password") },
        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = {
          IconButton(onClick = { passwordVisible = !passwordVisible }) {
            Icon(
              imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
              contentDescription = "Toggle password visibility"
            )
          }
        },
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("login_password_input"),
        shape = RoundedCornerShape(16.dp),
        singleLine = true
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(
          onClick = { onForgotPassword(email.trim()) },
          modifier = Modifier.testTag("login_forgot_password")
        ) {
          Text("Forgot Password?", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
      }

      if (errorMessage.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Text(errorMessage, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
          }
        }
      }

      Button(
        onClick = {
          val trimmedEmail = email.trim()
          when {
            !isBackendConfigured -> {
              errorMessage = "Email/password sign-in is unavailable until WORKVAYA_API_BASE_URL is configured. Please use Continue with Google on the Welcome screen."
            }
            !trimmedEmail.contains("@") || !trimmedEmail.contains(".") -> {
              errorMessage = "Please enter a valid email address."
            }
            password.isBlank() -> {
              errorMessage = "Please enter your password."
            }
            else -> {
              isLoading = true
              errorMessage = ""
              scope.launch {
                try {
                  val fb = FirebaseAuth.getInstance().signInWithEmailAndPassword(trimmedEmail, password).await().user
                    ?: error("Sign-in failed.")
                  fb.reload().await()
                  val profileRepo = WorkvayaFirestoreRepository(context)
                  val profile = if (fb.isEmailVerified) profileRepo.getUserProfile().getOrNull() else null
                  viewModel.restoreFirebaseUser(
                    email = fb.email ?: trimmedEmail,
                    name = profile?.displayName ?: fb.displayName ?: trimmedEmail.substringBefore('@'),
                    emailVerified = fb.isEmailVerified,
                    googleLinked = fb.providerData.any { it.providerId == "google.com" },
                    onboardingCompletedOverride = profile != null,
                    preferredRole = if (profile?.activeRole == "PARTNER") UserRole.PARTNER else UserRole.CUSTOMER
                  )
                  viewModel.updateLanguage(selectedLanguage)
                  if (profile != null) {
                    viewModel.hydrateWorkspaceAndAreas(profile.authorizedWorkspaces, WorkspaceMode.fromKey(profile.activeWorkspace))
                    profileRepo.getPrimaryAddress().getOrNull()?.let { addr ->
                      viewModel.updateLocation(UserLocation(state=addr.stateName,district=addr.districtName,
                        cityOrVillage=addr.villageOrLocality,mandalOrTaluk=addr.subDistrictName,pinCode=addr.pinCode,
                        landmark=addr.landmark,detailedAddress=addr.detailedAddress,latitude=addr.latitude,
                        longitude=addr.longitude,isConfirmed=addr.isConfirmed))
                    }
                  }
                  onLoginSuccess()
                } catch (e: CancellationException) {
                  throw e
                } catch (_: Exception) {
                  errorMessage = "Unable to sign in. Check your email, password and internet connection."
                } finally {
                  isLoading = false
                }
              }
            }
          }
        },
        enabled = !isLoading,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("login_button")
      ) {
        if (isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
          Text("Sign In", fontWeight = FontWeight.Bold)
        }
      }

      if (!isBackendConfigured && onBackToWelcome != null) {
        OutlinedButton(
          onClick = onBackToWelcome,
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("login_use_google_button")
        ) {
          Text("Continue with Google", fontWeight = FontWeight.SemiBold)
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("New to WORKVAYA?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onNavigateRegister, modifier = Modifier.testTag("go_register_button")) {
          Text("Sign Up", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
      }
      }
    }
  }
}
