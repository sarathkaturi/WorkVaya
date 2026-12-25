package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.AppStrings
import com.example.ui.common.LanguageSelectorDialog
import com.example.ui.common.WorkvayaBrandMark
import com.example.ui.common.WorkvayaWhitePillButton
import com.example.ui.theme.WorkvayaHeaderGradient

/**
 * WORKVAYA Welcome Screen (Middle Reference):
 * Full red-to-deep-burgundy gradient background, centered brand identity,
 * crisp outlined white SIGN IN pill button, and solid white SIGN UP pill button.
 */
@Composable
fun WelcomeScreen(
  viewModel: AuthViewModel,
  selectedLanguage: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
  onSignInClick: () -> Unit,
  onSignUpClick: () -> Unit,
  onGoogleLoginSuccess: () -> Unit
) {
  var showLangDialog by remember { mutableStateOf(false) }
  val strings = AppStrings.forLanguage(selectedLanguage)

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
      .background(WorkvayaHeaderGradient)
      .statusBarsPadding()
      .navigationBarsPadding()
  ) {
    // Subtle Language Pill (top-end)
    Surface(
      shape = RoundedCornerShape(999.dp),
      color = Color.White.copy(alpha = 0.16f),
      modifier = Modifier
        .align(Alignment.TopEnd)
        .padding(top = 12.dp, end = 20.dp)
        .minimumInteractiveComponentSize()
        .clickable { showLangDialog = true }
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        Icon(Icons.Filled.Language, contentDescription = "Select Language", tint = Color.White, modifier = Modifier.size(16.dp))
        Text(selectedLanguage.nativeName, style = MaterialTheme.typography.labelSmall, color = Color.White)
      }
    }

    // Center Branding + Action Pills
    Column(
      modifier = Modifier
        .align(Alignment.Center)
        .fillMaxWidth()
        .padding(horizontal = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      WorkvayaBrandMark(size = 76, onGradient = true)
      Text(
        text = "WORKVAYA",
        style = MaterialTheme.typography.displaySmall,
        color = Color.White,
        fontWeight = FontWeight.ExtraBold
      )
      Text(
        text = strings.tagline,
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White.copy(alpha = 0.88f),
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(28.dp))

      Text(
        text = "Welcome Back",
        style = MaterialTheme.typography.headlineMedium,
        color = Color.White,
        fontWeight = FontWeight.Bold
      )

      Spacer(modifier = Modifier.height(6.dp))

      WorkvayaWhitePillButton(
        text = "SIGN IN",
        onClick = onSignInClick,
        outlined = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("welcome_signin_button")
      )

      WorkvayaWhitePillButton(
        text = "SIGN UP",
        onClick = onSignUpClick,
        outlined = false,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("welcome_signup_button")
      )
    }

    // Bottom Google Sign-In Option
    Column(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Text(
        text = "One unified account for every role",
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.78f)
      )
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.White.copy(alpha = 0.16f),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clickable {
            viewModel.loginWithGoogle("rahul.sharma@workvaya.in", "Rahul Sharma")
            viewModel.updateLanguage(selectedLanguage)
            onGoogleLoginSuccess()
          }
          .testTag("welcome_google_button")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Text("Continue with Google", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
      }
    }
  }
}
