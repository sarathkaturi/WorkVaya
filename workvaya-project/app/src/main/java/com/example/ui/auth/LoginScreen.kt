package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.ui.common.LanguageSelectorDialog
import com.example.ui.common.WorkvayaGradientButton
import com.example.ui.theme.WorkvayaBurgundy
import com.example.ui.theme.WorkvayaHeaderGradient
import kotlinx.coroutines.delay

/**
 * WORKVAYA Sign-In Screen (Left Reference):
 * Red-to-deep-burgundy gradient header ("Hello / Sign in!"), overlapping large rounded white panel,
 * Email / Phone OTP toggle, forgot access, gradient pill button, safe account linking, and Sign Up footer.
 */
@Composable
fun LoginScreen(
  viewModel: AuthViewModel,
  selectedLanguage: AppLanguage = AppLanguage.EN,
  onLanguageChange: (AppLanguage) -> Unit = {},
  onBackToWelcome: (() -> Unit)? = null,
  onLoginSuccess: () -> Unit,
  onNavigateRegister: () -> Unit
) {
  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Email, 1 = Phone OTP
  var email by remember { mutableStateOf("rahul.sharma@workvaya.in") }
  var password by remember { mutableStateOf("WorkVaya@2026") }
  var passwordVisible by remember { mutableStateOf(false) }
  var phone by remember { mutableStateOf("9876543210") }
  var otpSent by remember { mutableStateOf(false) }
  var otpCode by remember { mutableStateOf("") }
  var secondsLeft by remember { mutableIntStateOf(0) }
  var errorMessage by remember { mutableStateOf("") }
  var showLangDialog by remember { mutableStateOf(false) }
  var showForgotDialog by remember { mutableStateOf(false) }
  var accountLinkNotice by remember { mutableStateOf("") }

  LaunchedEffect(otpSent, secondsLeft) {
    if (otpSent && secondsLeft > 0) {
      delay(1000)
      secondsLeft -= 1
    }
  }

  if (showLangDialog) {
    LanguageSelectorDialog(
      selectedLanguage = selectedLanguage,
      onSelect = onLanguageChange,
      onDismiss = { showLangDialog = false }
    )
  }

  if (showForgotDialog) {
    var recoveryId by remember { mutableStateOf(email) }
    var sent by remember { mutableStateOf(false) }
    AlertDialog(
      onDismissRequest = { showForgotDialog = false },
      title = { Text("Recover Account Access") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Enter your verified email or mobile number. WORKVAYA will never create a duplicate account.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          OutlinedTextField(
            value = recoveryId,
            onValueChange = { recoveryId = it; sent = false },
            label = { Text("Email or mobile") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          )
          if (sent) {
            Text(
              "Recovery instructions prepared for $recoveryId.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary
            )
          }
        }
      },
      confirmButton = {
        Button(onClick = { sent = true }) { Text("Send Recovery Link") }
      },
      dismissButton = {
        TextButton(onClick = { showForgotDialog = false }) { Text("Close") }
      }
    )
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(WorkvayaHeaderGradient)
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Top Gradient Header
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (onBackToWelcome != null) {
            IconButton(onClick = onBackToWelcome) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
          } else {
            Spacer(modifier = Modifier.size(48.dp))
          }
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.White.copy(alpha = 0.16f),
            modifier = Modifier.minimumInteractiveComponentSize().clickable { showLangDialog = true }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(Icons.Filled.Language, contentDescription = "Select Language", tint = Color.White, modifier = Modifier.size(16.dp))
              Text(selectedLanguage.nativeName, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
          }
        }

        Column(modifier = Modifier.padding(start = 6.dp, bottom = 12.dp)) {
          Text("Hello", style = MaterialTheme.typography.headlineLarge, color = Color.White)
          Text("Sign in!", style = MaterialTheme.typography.displaySmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
        }
      }

      // Large Rounded White Panel
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        color = MaterialTheme.colorScheme.surface
      ) {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 26.dp)
            .navigationBarsPadding(),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
              selected = selectedTab == 0,
              onClick = { selectedTab = 0; errorMessage = "" },
              shape = SegmentedButtonDefaults.itemShape(0, 2)
            ) { Text("Email") }
            SegmentedButton(
              selected = selectedTab == 1,
              onClick = { selectedTab = 1; errorMessage = "" },
              shape = SegmentedButtonDefaults.itemShape(1, 2)
            ) { Text("Phone OTP") }
          }

          if (selectedTab == 0) {
            OutlinedTextField(
              value = email,
              onValueChange = { email = it; errorMessage = "" },
              label = { Text("Email") },
              leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              singleLine = true
            )
            OutlinedTextField(
              value = password,
              onValueChange = { password = it },
              label = { Text("Password") },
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
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              singleLine = true
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(onClick = { showForgotDialog = true }) {
                Text("Forgot password?", color = WorkvayaBurgundy)
              }
            }

            WorkvayaGradientButton(
              text = "SIGN IN",
              onClick = {
                val res = viewModel.loginWithEmail(email)
                res.onSuccess {
                  viewModel.updateLanguage(selectedLanguage)
                  onLoginSuccess()
                }.onFailure { errorMessage = it.message ?: "Sign-in failed." }
              },
              modifier = Modifier.fillMaxWidth().testTag("login_button")
            )
          } else {
            OutlinedTextField(
              value = phone,
              onValueChange = { phone = it.filter { c -> c.isDigit() }.take(10); errorMessage = "" },
              label = { Text("Mobile Number (+91)") },
              leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              singleLine = true
            )
            if (otpSent) {
              OutlinedTextField(
                value = otpCode,
                onValueChange = { otpCode = it.filter { c -> c.isDigit() }.take(6); errorMessage = "" },
                label = { Text("Enter 6-digit OTP (Demo: 123456)") },
                leadingIcon = { Icon(Icons.Filled.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  if (secondsLeft > 0) "Expires in ${secondsLeft}s" else "OTP ready to resend",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                  TextButton(onClick = { otpSent = false; otpCode = "" }) { Text("Change") }
                  TextButton(onClick = { secondsLeft = 30; otpCode = "123456" }, enabled = secondsLeft == 0) { Text("Resend") }
                }
              }
              WorkvayaGradientButton(
                text = "VERIFY & CONTINUE",
                onClick = {
                  if (otpCode.length < 4) {
                    errorMessage = "Enter the OTP sent to +91 $phone."
                  } else {
                    viewModel.loginWithPhone(phone).onSuccess {
                      viewModel.updateLanguage(selectedLanguage)
                      onLoginSuccess()
                    }
                  }
                },
                modifier = Modifier.fillMaxWidth().testTag("verify_otp_button")
              )
            } else {
              WorkvayaGradientButton(
                text = "SEND OTP",
                onClick = {
                  if (phone.length < 10) {
                    errorMessage = "Enter a valid 10-digit Indian mobile number."
                  } else {
                    otpSent = true
                    otpCode = "123456"
                    secondsLeft = 30
                  }
                },
                modifier = Modifier.fillMaxWidth().testTag("send_otp_button")
              )
            }
          }

          if (accountLinkNotice.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
              Text(
                accountLinkNotice,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(10.dp)
              )
            }
          }

          if (errorMessage.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
              Text(
                errorMessage,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(10.dp)
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Text("or", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
          }

          OutlinedButton(
            onClick = {
              accountLinkNotice = "Linked to existing unified account safely — no duplicate created."
              viewModel.loginWithGoogle("rahul.sharma@workvaya.in", "Rahul Sharma")
              viewModel.updateLanguage(selectedLanguage)
              onLoginSuccess()
            },
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("google_signin_button"),
            shape = RoundedCornerShape(999.dp)
          ) {
            Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Continue with Google", fontWeight = FontWeight.SemiBold)
          }

          Text("Quick Demo Sign-In", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoChip("Rahul (All Roles)", Modifier.weight(1f)) {
              email = "rahul.sharma@workvaya.in"; selectedTab = 0
              viewModel.loginWithEmail(email).onSuccess { onLoginSuccess() }
            }
            DemoChip("Priya (Provider)", Modifier.weight(1f)) {
              email = "priya.verma@workvaya.in"; selectedTab = 0
              viewModel.loginWithEmail(email).onSuccess { onLoginSuccess() }
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoChip("Arjun (Employer)", Modifier.weight(1f)) {
              email = "arjun.hiring@buildright.in"; selectedTab = 0
              viewModel.loginWithEmail(email).onSuccess { onLoginSuccess() }
            }
            DemoChip("Ananya (Freelancer)", Modifier.weight(1f)) {
              email = "ananya.design@workvaya.in"; selectedTab = 0
              viewModel.loginWithEmail(email).onSuccess { onLoginSuccess() }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Don't have an account?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onNavigateRegister, modifier = Modifier.testTag("go_register_button")) {
              Text("Sign up", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DemoChip(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
  OutlinedButton(
    onClick = onClick,
    modifier = modifier.height(48.dp),
    shape = RoundedCornerShape(14.dp),
    contentPadding = PaddingValues(horizontal = 8.dp)
  ) {
    Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1)
  }
}
