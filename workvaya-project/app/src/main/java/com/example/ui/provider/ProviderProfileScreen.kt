package com.example.ui.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.media.MediaPurpose
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaAvatar
import com.example.ui.common.WorkvayaCard
import com.example.ui.common.WorkvayaMediaPicker
import com.example.ui.theme.WorkvayaGoldBright
import com.example.ui.theme.WorkvayaHeaderGradient

@Composable
fun ProviderProfileScreen(viewModel: AuthViewModel, onLogout: () -> Unit) {
  val user by viewModel.currentUser.collectAsState()
  val activeUser = user ?: return

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
          .background(WorkvayaHeaderGradient)
          .statusBarsPadding()
          .padding(20.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          WorkvayaAvatar(
            userId = activeUser.id,
            displayName = activeUser.name,
            size = 64.dp,
            onGradientSurface = true,
            editable = true,
            onPhotoChanged = { path -> WorkvayaRepository.updateProfilePhoto(activeUser.id, path) }
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              activeUser.companyName.ifBlank { "${activeUser.name} Services" },
              style = MaterialTheme.typography.titleLarge,
              color = Color.White,
              fontWeight = FontWeight.Bold
            )
            Text("Owner: ${activeUser.name}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
            Text(activeUser.workVayaId, style = MaterialTheme.typography.labelSmall, color = WorkvayaGoldBright)
          }
        }
      }
    }

    item {
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Business Profile & Team", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text("Email: ${activeUser.email}", style = MaterialTheme.typography.bodySmall)
          StatusPill("Verified Partner • ${activeUser.partnerCapabilities.joinToString(", ").ifBlank { "Service Provider" }}")
          WorkvayaMediaPicker(
            ownerUserId = activeUser.id,
            entityRef = "business_gallery:${activeUser.id}",
            purpose = MediaPurpose.BUSINESS_LOGO,
            title = "Shop, Vehicle, Equipment & Business Photos",
            subtitle = "Add real photographs of your storefront, team, or equipment.",
            maxPhotos = 6,
            allowMultiple = true
          )
        }
      }
    }

    item {
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          WorkvayaMediaPicker(
            ownerUserId = activeUser.id,
            entityRef = "partner_docs:${activeUser.id}",
            purpose = MediaPurpose.VERIFICATION_DOC,
            title = "Business Licenses & Partner Documents",
            subtitle = "Stored privately for verification and renewal reminders.",
            maxPhotos = 2,
            allowMultiple = true
          )
        }
      }
    }

    item {
      Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Button(
          onClick = onLogout,
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.fillMaxWidth().height(50.dp),
          shape = RoundedCornerShape(14.dp)
        ) {
          Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Sign Out", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
