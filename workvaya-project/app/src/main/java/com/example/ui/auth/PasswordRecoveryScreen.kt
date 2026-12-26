package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.remote.ForgotPasswordRequestDto
import com.example.data.remote.ResetPasswordRequestDto
import com.example.data.remote.VerifyRecoveryOtpRequestDto
import com.example.data.remote.WorkvayaApiClient
import com.example.ui.common.WorkvayaBrandMark
import com.example.ui.theme.WorkvayaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Password recovery screen:
 * - Uses Firebase Authentication sendPasswordResetEmail() when WORKVAYA_API_BASE_URL is not configured.
 * - Uses backend 6-digit recovery OTP flow when WORKVAYA_API_BASE_URL is configured.
 * Never simulates a successful password reset.
 */
@Composable
fun PasswordRecoveryScreen(
  initialEmail: String = "",
  onBack: () -> Unit,
  onResetComplete: () -> Unit
) {
  BackHandler(onBack = onBack)

  val scope = rememberCoroutineScope()
  val apiBaseUrl = remember { "" }
  val api = remember(apiBaseUrl) {
    if (apiBaseUrl.isNotBlank()) WorkvayaApiClient.buildService(apiBaseUrl) else null
  }
  val isFirebaseMode = api == null

  var step by remember { mutableIntStateOf(0) } // 0=email, 1=code+newPassword (backend only), 2=done
  var email by remember { mutableStateOf(initialEmail) }
  var otpCode by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var isLoading by remember { mutableStateOf(false) }
  var errorMsg by remember { mutableStateOf("") }
  var statusMsg by remember { mutableStateOf("") }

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
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("recovery_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
          }
          WorkvayaBrandMark(size = 40, onGradient = true)
          Text(
            "Reset Password",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
          )
        }

      when (step) {
        0 -> {
          Text(
            text = if (isFirebaseMode) {
              "Enter your registered email address. If an account exists, Firebase Authentication will send a secure password reset link."
            } else {
              "Enter your registered email address. If an account exists, our server will email a secure verification code to reset your password."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          OutlinedTextField(
            value = email,
            onValueChange = { email = it; errorMsg = "" },
            label = { Text("Email address") },
            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("recovery_email_input")
          )
          Button(
            onClick = {
              val trimmed = email.trim()
              if (!trimmed.contains("@") || !trimmed.contains(".")) {
                errorMsg = "Please enter a valid email address."
                return@Button
              }
              isLoading = true
              errorMsg = ""
              scope.launch {
                try {
                  if (isFirebaseMode) {
                    Firebase.auth.sendPasswordResetEmail(trimmed).await()
                    statusMsg = "If an account exists for $trimmed, a password reset link has been sent."
                    step = 2
                  } else {
                    val resp = api.forgotPassword(ForgotPasswordRequestDto(identifier = trimmed, channel = "EMAIL", mode = "OTP"))
                    if (resp.isSuccessful) {
                      statusMsg = resp.body()?.message?.takeIf { it.isNotBlank() }
                        ?: "If registered, a verification code has been emailed to $trimmed."
                      step = 1
                    } else {
                      errorMsg = "Password recovery request failed (HTTP ${resp.code()}). Please try again."
                    }
                  }
                } catch (e: CancellationException) {
                  throw e
                } catch (e: Exception) {
                  errorMsg = if (isFirebaseMode) {
                    e.localizedMessage ?: "Unable to send password reset email. Check your connection and try again."
                  } else {
                    "Unable to reach the password recovery server. Email reset requires a live backend connection."
                  }
                } finally {
                  isLoading = false
                }
              }
            },
            enabled = !isLoading,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("recovery_send_button")
          ) {
            if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else Text(if (isFirebaseMode) "Send Reset Link" else "Send Verification Code", fontWeight = FontWeight.Bold)
          }
        }
        1 -> {
          if (statusMsg.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
              Text(statusMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(12.dp))
            }
          }
          OutlinedTextField(
            value = otpCode,
            onValueChange = { otpCode = it.filter { c -> c.isDigit() }.take(6); errorMsg = "" },
            label = { Text("6-Digit Verification Code") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = newPassword,
            onValueChange = { newPassword = it; errorMsg = "" },
            label = { Text("New Password (min 8 characters)") },
            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            trailingIcon = {
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = "Toggle password visibility")
              }
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; errorMsg = "" },
            label = { Text("Confirm New Password") },
            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
          )
          Button(
            onClick = {
              when {
                otpCode.length != 6 -> errorMsg = "Enter the 6-digit verification code."
                newPassword.length < 8 -> errorMsg = "Password must be at least 8 characters."
                newPassword != confirmPassword -> errorMsg = "Passwords do not match."
                api == null -> errorMsg = "Password recovery backend is not configured."
                else -> {
                  isLoading = true
                  errorMsg = ""
                  scope.launch {
                    try {
                      val verifyResp = api.verifyRecoveryOtp(VerifyRecoveryOtpRequestDto(identifier = email.trim(), channel = "EMAIL", otp = otpCode))
                      val resetToken = verifyResp.body()?.resetToken
                      if (!verifyResp.isSuccessful || resetToken.isNullOrBlank()) {
                        errorMsg = "Invalid or expired verification code."
                      } else {
                        val resetResp = api.resetPassword(ResetPasswordRequestDto(token = resetToken, newPassword = newPassword))
                        if (resetResp.isSuccessful && resetResp.body()?.reset == true) {
                          step = 2
                        } else {
                          errorMsg = "Password reset failed (HTTP ${resetResp.code()})."
                        }
                      }
                    } catch (_: Exception) {
                      errorMsg = "Could not connect to the backend to complete password reset."
                    } finally {
                      isLoading = false
                    }
                  }
                }
              }
            },
            enabled = !isLoading,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
          ) {
            if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else Text("Update Password", fontWeight = FontWeight.Bold)
          }
        }
        2 -> {
          Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
              Text("Password updated", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text("Existing sessions have been revoked. Please sign in with your new password.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          Button(
            onClick = onResetComplete,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
          ) {
            Text("Back to Sign In", fontWeight = FontWeight.Bold)
          }
        }
      }

      if (errorMsg.isNotEmpty()) {
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
          Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Text(errorMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
          }
        }
      }
      }
    }
  }
}
