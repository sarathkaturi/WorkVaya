package com.example.ui.auth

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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.firebase.WorkvayaFirestoreRepository
import com.example.ui.common.WorkvayaBrandMark
import com.example.ui.theme.WorkvayaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Clean WORKVAYA Sign-Up Screen backed by Firebase Authentication.
 * Registers users strictly as Customer by default with full field validation and Terms acceptance.
 * Works directly with Firebase Auth even when WORKVAYA_API_BASE_URL is not configured.
 */
@Composable
fun RegisterScreen(
  viewModel: AuthViewModel,
  onRegisterSuccess: (String) -> Unit,
  onBackToLogin: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var name by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var termsAccepted by remember { mutableStateOf(false) }
  var isLoading by remember { mutableStateOf(false) }
  var errorMsg by remember { mutableStateOf("") }

  WorkvayaTheme(darkTheme = true) {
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        IconButton(onClick = onBackToLogin) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          WorkvayaBrandMark(size = 80, onGradient = true)
          Text("Create Account", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
          Text(
            text = "Join WORKVAYA as a customer. You can apply separately to become a service provider.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
          )
        }

      Spacer(modifier = Modifier.height(2.dp))

      OutlinedTextField(
        value = name,
        onValueChange = { name = it; errorMsg = "" },
        label = { Text("Full name") },
        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.fillMaxWidth().testTag("register_name_input"),
        shape = RoundedCornerShape(16.dp),
        singleLine = true
      )
      OutlinedTextField(
        value = email,
        onValueChange = { email = it; errorMsg = "" },
        label = { Text("Email address") },
        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth().testTag("register_email_input"),
        shape = RoundedCornerShape(16.dp),
        singleLine = true
      )
      OutlinedTextField(
        value = phone,
        onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' }.take(13); errorMsg = "" },
        label = { Text("Mobile number") },
        leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth().testTag("register_phone_input"),
        shape = RoundedCornerShape(16.dp),
        singleLine = true
      )
      OutlinedTextField(
        value = password,
        onValueChange = { password = it; errorMsg = "" },
        label = { Text("Password (min 8 characters)") },
        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = {
          IconButton(onClick = { passwordVisible = !passwordVisible }) {
            Icon(
              if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
              contentDescription = "Toggle password visibility"
            )
          }
        },
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth().testTag("register_password_input"),
        shape = RoundedCornerShape(16.dp),
        singleLine = true
      )
      OutlinedTextField(
        value = confirmPassword,
        onValueChange = { confirmPassword = it; errorMsg = "" },
        label = { Text("Confirm password") },
        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth().testTag("register_confirm_password_input"),
        shape = RoundedCornerShape(16.dp),
        singleLine = true
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { termsAccepted = !termsAccepted },
        verticalAlignment = Alignment.CenterVertically
      ) {
        Checkbox(checked = termsAccepted, onCheckedChange = { termsAccepted = it; errorMsg = "" })
        Text(
          text = "I agree to the WORKVAYA Terms of Service and Privacy Policy.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      if (errorMsg.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Text(errorMsg, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
          }
        }
      }

      Button(
        onClick = {
          val trimmedName = name.trim()
          val trimmedEmail = email.trim()
          val phoneDigits = phone.filter { it.isDigit() }
          when {
            trimmedName.length < 2 -> errorMsg = "Please enter your full name."
            !trimmedEmail.contains("@") || !trimmedEmail.contains(".") -> errorMsg = "Please enter a valid email address."
            phoneDigits.length < 10 -> errorMsg = "Please enter a valid 10-digit mobile number."
            password.length < 8 -> errorMsg = "Password must be at least 8 characters."
            password != confirmPassword -> errorMsg = "Passwords do not match."
            !termsAccepted -> errorMsg = "Please accept the Terms and Privacy Policy to continue."
            else -> {
              isLoading = true
              errorMsg = ""
              scope.launch {
                try {
                  val authResult = Firebase.auth
                    .createUserWithEmailAndPassword(trimmedEmail, password)
                    .await()
                  val fbUser = authResult.user
                    ?: throw IllegalStateException("Firebase account creation did not return a user.")
                  try {
                    fbUser.updateProfile(
                      userProfileChangeRequest { displayName = trimmedName }
                    ).await()
                  } catch (_: Exception) {
                    // Display name is also saved in Firestore profile below.
                  }
                  fbUser.sendEmailVerification().await()
                  WorkvayaFirestoreRepository(context).ensureUserProfile(
                    displayName = trimmedName,
                    email = trimmedEmail,
                    activeRole = "CUSTOMER"
                  )
                  viewModel.register(trimmedName, trimmedEmail, phone)
                  onRegisterSuccess(trimmedEmail)
                } catch (e: CancellationException) {
                  throw e
                } catch (e: FirebaseAuthUserCollisionException) {
                  errorMsg = "An account with this email already exists. Please sign in or reset your password."
                } catch (e: FirebaseAuthWeakPasswordException) {
                  errorMsg = "Password is too weak. Use at least 8 characters with letters and numbers."
                } catch (e: FirebaseAuthInvalidCredentialsException) {
                  errorMsg = "Please enter a valid email address."
                } catch (e: FirebaseAuthException) {
                  errorMsg = when (e.errorCode) {
                    "ERROR_OPERATION_NOT_ALLOWED" ->
                      "Email/Password registration is not enabled in Firebase Console yet. Enable it under Authentication > Sign-in method."
                    "ERROR_NETWORK_REQUEST_FAILED" ->
                      "Network error while creating your account. Check your connection and try again."
                    else -> "Registration failed (${e.errorCode}): ${e.localizedMessage ?: "Please try again."}"
                  }
                } catch (e: Exception) {
                  val raw = e.localizedMessage ?: "Unable to create account."
                  errorMsg = if (raw.contains("API key not valid", ignoreCase = true)) {
                    "Firebase API key configuration error. Rebuild with the latest google-services.json and verify Identity Toolkit API is enabled on workvaya2028."
                  } else {
                    raw
                  }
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
          .testTag("register_submit_button")
      ) {
        if (isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
          Text("Create Account", fontWeight = FontWeight.Bold)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Already have an account?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onBackToLogin) {
          Text("Sign In", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
      }
      }
    }
  }
}
