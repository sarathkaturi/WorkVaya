package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WorkvayaHeaderGradient
import kotlinx.coroutines.delay

/**
 * WORKVAYA Splash Screen: Red-to-deep-burgundy gradient canvas with white logo & tagline.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
  LaunchedEffect(Unit) {
    delay(850)
    onFinished()
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(WorkvayaHeaderGradient),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.padding(horizontal = 32.dp)
    ) {
      Box(
        modifier = Modifier
          .size(84.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(Color.White.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Filled.VerifiedUser,
          contentDescription = "Workvaya logo",
          tint = Color.White,
          modifier = Modifier.size(46.dp)
        )
      }

      Text(
        text = "WORKVAYA",
        style = MaterialTheme.typography.displaySmall,
        color = Color.White,
        fontWeight = FontWeight.ExtraBold
      )
      Text(
        text = "Find Work. Find Skills. Get Things Done.",
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White.copy(alpha = 0.88f)
      )

      Spacer(modifier = Modifier.height(12.dp))
      CircularProgressIndicator(
        color = Color.White,
        trackColor = Color.White.copy(alpha = 0.25f),
        strokeWidth = 3.dp,
        modifier = Modifier.size(32.dp)
      )
      Text(
        text = "Loading unified workspace…",
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.78f)
      )
    }
  }
}
