package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.remote.SendOtpRequestDto
import com.example.data.remote.VerifyOtpRequestDto
import com.example.data.remote.WorkvayaApiClient
import com.example.ui.common.WorkvayaBrandMark
import com.example.ui.theme.WorkvayaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Email verification screen:
 * - Uses Firebase Authentication email verification links when WORKVAYA_API_BASE_URL is not configured.
 * - Uses real 6-digit backend OTP (/api/v1/auth/otp/send & /verify) when WORKVAYA_API_BASE_URL is configured.
 * Never bypasses verification or accepts dummy OTP codes.
 */
@Composable
fun EmailOtpVerificationScreen(
  email: String,
  onVerified: () -> Unit,
  onBack: () -> Unit
) {
  BackHandler(onBack = onBack)

  val scope = rememberCoroutineScope()
  val apiBaseUrl = remember { "" }
  val api = remember(apiBaseUrl) {
    if (apiBaseUrl.isNotBlank()) WorkvayaApiClient.buildService(apiBaseUrl) else null
  }
  val isFirebaseLinkMode = api == null

  var otpCode by remember { mutableStateOf("") }
  var isSending by remember { mutableStateOf(false) }
  var isVerifying by remember { mutableStateOf(false) }
  var errorMsg by remember { mutableStateOf("") }
  var infoMsg by remember { mutableStateOf("") }
  var expirySeconds by remember { mutableIntStateOf(0) }
  var cooldownSeconds by remember { mutableIntStateOf(0) }
  var failedAttempts by remember { mutableIntStateOf(0) }
  val maxAttempts = 5

  // Countdown tickers
  LaunchedEffect(expirySeconds) {
    if (expirySeconds > 0) {
      delay(1000)
      expirySeconds -= 1
    }
  }
  LaunchedEffect(cooldownSeconds) {
    if (cooldownSeconds > 0) {
      delay(1000)
      cooldownSeconds -= 1
    }
  }

  fun sendCode() {
    if (isSending || cooldownSeconds > 0) return
    isSending = true
    errorMsg = ""
    infoMsg = ""
    scope.launch {
      try {
        if (isFirebaseLinkMode) {
          val fbUser = Firebase.auth.currentUser
          if (fbUser == null) {
            errorMsg = "No active Firebase session found. Please register or sign in again."
          } else if (fbUser.isEmailVerified) {
            onVerified()
          } else {
            fbUser.sendEmailVerification().await()
            cooldownSeconds = 60
            infoMsg = "Verification email sent to $email. Open the link in your inbox, then tap \"I've Verified My Email\"."
          }
        } else {
          val resp = api.sendOtp(SendOtpRequestDto(recipient = email, channel = "EMAIL", purpose = "EMAIL_VERIFY"))
          val body = resp.body()
          if (resp.isSuccessful && body?.sent == true && body.deliveryStatus.equals("SENT", ignoreCase = true)) {
            expirySeconds = 600
            cooldownSeconds = 60
            failedAttempts = 0
            infoMsg = "Verification code sent to $email."
          } else if (resp.isSuccessful && body != null) {
            errorMsg = when (body.deliveryStatus?.uppercase()) {
              "SKIPPED_UNCONFIGURED" -> "Email delivery provider is not configured on the server. No verification code was sent."
              else -> body.message.takeIf { it.isNotBlank() }
                ?: "Email delivery failed (${body.deliveryStatus ?: "UNKNOWN"}). Please try again."
            }
          } else {
            errorMsg = "Could not send verification email right now (HTTP ${resp.code()})."
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        errorMsg = if (isFirebaseLinkMode) {
          e.localizedMessage ?: "Unable to send Firebase verification email. Check your connection and try again."
        } else {
          "Verification server is not reachable. Check your connection and try again."
        }
      } finally {
        isSending = false
      }
    }
  }

  fun verifyCode() {
    if (isVerifying) return
    isVerifying = true
    errorMsg = ""
    infoMsg = ""
    scope.launch {
      try {
        if (isFirebaseLinkMode) {
          val fbUser = Firebase.auth.currentUser
          if (fbUser == null) {
            errorMsg = "No active Firebase session found. Please register or sign in again."
          } else {
            fbUser.reload().await()
            if (fbUser.isEmailVerified) {
              onVerified()
            } else {
              errorMsg = "Your email is not verified yet. Open the verification link sent to $email and try again."
            }
          }
        } else {
          if (failedAttempts >= maxAttempts) {
            errorMsg = "Too many incorrect attempts. Please request a new verification code."
            return@launch
          }
          if (otpCode.length != 6) {
            errorMsg = "Enter the 6-digit code sent to your email."
            return@launch
          }
          val resp = api.verifyOtp(VerifyOtpRequestDto(recipient = email, channel = "EMAIL", purpose = "EMAIL_VERIFY", code = otpCode))
          if (resp.isSuccessful && resp.body()?.verified == true) {
            onVerified()
          } else {
            failedAttempts += 1
            val left = (maxAttempts - failedAttempts).coerceAtLeast(0)
            errorMsg = if (left > 0) {
              "Invalid or expired code. $left attempt(s) remaining."
            } else {
              "Maximum attempts reached. Please resend a new code."
            }
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        errorMsg = if (isFirebaseLinkMode) {
          e.localizedMessage ?: "Unable to check verification status. Check your connection and try again."
        } else {
          "Unable to reach the verification backend. Dummy codes are disabled for security."
        }
      } finally {
        isVerifying = false
      }
    }
  }

  // Trigger initial send on arrival only in backend OTP mode; in Firebase mode RegisterScreen already sent the link.
  LaunchedEffect(email, isFirebaseLinkMode) {
    if (isFirebaseLinkMode) {
      infoMsg = "A verification link was sent to $email via Firebase Authentication. Open it, then tap \"I've Verified My Email\"."
      cooldownSeconds = 60
    } else {
      sendCode()
    }
  }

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
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("otp_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
          }
          WorkvayaBrandMark(size = 40, onGradient = true)
          Text(
            text = "Verify Email",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
          )
        }

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Filled.MarkEmailRead,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp)
          )
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              if (isFirebaseLinkMode) "Verify your email address" else "Check your inbox",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = if (isFirebaseLinkMode) {
                "Open the verification link sent to $email, then tap the button below to confirm."
              } else {
                "Verify $email with a real 6-digit OTP. Dummy codes are disabled."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      if (!isFirebaseLinkMode) {
        OutlinedTextField(
          value = otpCode,
          onValueChange = {
            otpCode = it.filter { ch -> ch.isDigit() }.take(6)
            errorMsg = ""
          },
          label = { Text("6-Digit Verification Code") },
          placeholder = { Text("000000") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          enabled = failedAttempts < maxAttempts && !isVerifying,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("otp_code_input")
        )

        if (expirySeconds > 0) {
          val mins = expirySeconds / 60
          val secs = expirySeconds % 60
          Text(
            text = "Code expires in %d:%02d".format(mins, secs),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
          )
        }
      }

      if (infoMsg.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
            Text(infoMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
          }
        }
      }

      if (errorMsg.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Text(errorMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
          }
        }
      }

      Button(
        onClick = { verifyCode() },
        enabled = if (isFirebaseLinkMode) !isVerifying else (otpCode.length == 6 && !isVerifying && failedAttempts < maxAttempts),
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("otp_verify_button")
      ) {
        if (isVerifying) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
          Text(if (isFirebaseLinkMode) "I've Verified My Email" else "Verify & Continue", fontWeight = FontWeight.Bold)
        }
      }

      OutlinedButton(
        onClick = { sendCode() },
        enabled = cooldownSeconds == 0 && !isSending,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("otp_resend_button")
      ) {
        if (isSending) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
          Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            if (cooldownSeconds > 0) {
              "Resend (${cooldownSeconds}s)"
            } else if (isFirebaseLinkMode) {
              "Resend Verification Email"
            } else {
              "Resend Verification Code"
            }
          )
        }
      }
      }
    }
  }
}
