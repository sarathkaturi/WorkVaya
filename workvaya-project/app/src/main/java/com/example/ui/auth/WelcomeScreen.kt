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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.firebase.GoogleSignInResult
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.model.AppLanguage
import com.example.ui.common.LanguageSelectorDialog
import com.example.ui.common.WorkvayaBrandMark
import com.example.ui.theme.WorkvayaTheme

@Composable
fun WelcomeScreen(
  selectedLanguage: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
  onSignInClick: () -> Unit,
  onSignUpClick: () -> Unit,
  onGoogleAuthResult: (GoogleSignInResult, AppLanguage, onDone: (String?) -> Unit) -> Unit
) {
  var showLangDialog by remember { mutableStateOf(false) }
  var isGoogleLoading by remember { mutableStateOf(false) }
  var googleError by remember { mutableStateOf("") }
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val isGoogleConfigured = remember(context) {
    try {
      context.getString(R.string.default_web_client_id).isNotBlank()
    } catch (_: Exception) {
      false
    }
  }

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
        .navigationBarsPadding(),
      contentAlignment = Alignment.Center
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 520.dp)
          .padding(horizontal = 24.dp, vertical = 16.dp)
      ) {
        // Language selector
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
          modifier = Modifier
            .align(Alignment.TopEnd)
            .minimumInteractiveComponentSize()
            .clickable { showLangDialog = true }
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              Icons.Filled.Language,
              contentDescription = "Select Language",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp)
            )
            Text(
              selectedLanguage.nativeName,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface
            )
          }
        }

        // Dark Theme Authentication Layout:
        // 1. Official WORKVAYA logo (prominent circular presentation)
        // 2. Sign In button
        // 3. Continue with Google button
        // 4. New to WORKVAYA? Create Account
        Column(
          modifier = Modifier
            .align(Alignment.Center)
            .fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          // 1. Official circular WORKVAYA logo
          WorkvayaBrandMark(
            size = 208,
            onGradient = true
          )

          Spacer(modifier = Modifier.height(16.dp))

          // 2. Sign In button
          Button(
            onClick = onSignInClick,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = Color.White
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("welcome_signin_button")
          ) {
            Text(
              "Sign In",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }

          // 3. Continue with Google button
          if (isGoogleConfigured) {
            OutlinedButton(
              onClick = {
                isGoogleLoading = true
                googleError = ""
                onGoogleSignInClicked(
                  context = context,
                  credentialManager = credentialManager,
                  onAuthSuccess = { result ->
                    onGoogleAuthResult(result, selectedLanguage) { errorMsg ->
                      isGoogleLoading = false
                      if (!errorMsg.isNullOrBlank()) {
                        googleError = errorMsg
                      }
                    }
                  },
                  onAuthError = { msg ->
                    isGoogleLoading = false
                    googleError = msg
                  },
                  scope = scope,
                  onAuthCancelled = {
                    isGoogleLoading = false
                  }
                )
              },
              enabled = !isGoogleLoading,
              shape = RoundedCornerShape(999.dp),
              border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
              colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
              ),
              modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("welcome_google_button")
            ) {
              if (isGoogleLoading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              } else {
                Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
              }
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                "Continue with Google",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
              )
            }
          }

          if (googleError.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = googleError,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
              )
            }
          }

          Spacer(modifier = Modifier.height(4.dp))

          // 4. New to WORKVAYA? Create Account
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "New to WORKVAYA?",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
              onClick = onSignUpClick,
              modifier = Modifier.testTag("welcome_signup_button")
            ) {
              Text(
                text = "Create Account",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
              )
            }
          }
        }
      }
    }
  }
}
