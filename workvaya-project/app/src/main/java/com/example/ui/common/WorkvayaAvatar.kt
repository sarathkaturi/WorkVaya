package com.example.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.media.MediaPurpose
import com.example.data.media.WorkvayaMediaManager
import com.example.ui.theme.WorkvayaBurgundy
import com.example.ui.theme.WorkvayaHeaderGradient
import com.example.ui.theme.WorkvayaRed
import java.io.File

/**
 * Shared profile avatar used across Customer, Partner, Business Owner/Team, Platform Staff,
 * Home header, Digital ID card, and Public Profile Preview.
 * Shows the real uploaded/captured photo or a clean initials fallback.
 */
@Composable
fun WorkvayaAvatar(
  userId: String,
  displayName: String,
  size: Dp = 56.dp,
  modifier: Modifier = Modifier,
  onGradientSurface: Boolean = false,
  editable: Boolean = false,
  onPhotoChanged: ((String?) -> Unit)? = null
) {
  val profilePhotos by WorkvayaMediaManager.profilePhotos.collectAsState()
  val photoPath = profilePhotos[userId]?.takeIf { File(it).exists() }
  var showPhotoSheet by remember { mutableStateOf(false) }

  if (showPhotoSheet) {
    ProfilePhotoEditorDialog(
      userId = userId,
      displayName = displayName,
      currentPath = photoPath,
      onPhotoChanged = { newPath ->
        onPhotoChanged?.invoke(newPath)
      },
      onDismiss = { showPhotoSheet = false }
    )
  }

  val containerModifier = modifier
    .size(size)
    .then(
      if (editable) Modifier.clickable { showPhotoSheet = true }.testTag("profile_avatar_edit")
      else Modifier
    )

  Box(modifier = containerModifier) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .clip(CircleShape)
        .background(
          if (onGradientSurface) Color.White.copy(alpha = 0.2f)
          else WorkvayaBurgundy
        )
        .border(
          width = if (onGradientSurface) 2.dp else 1.5.dp,
          color = if (onGradientSurface) Color.White.copy(alpha = 0.7f) else WorkvayaRed.copy(alpha = 0.35f),
          shape = CircleShape
        ),
      contentAlignment = Alignment.Center
    ) {
      if (photoPath != null) {
        AsyncImage(
          model = File(photoPath),
          contentDescription = "$displayName profile photograph",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      } else {
        Text(
          text = displayName.trim().take(1).uppercase().ifBlank { "W" },
          style = if (size >= 56.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }
    }

    if (editable) {
      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .size(22.dp)
          .clip(CircleShape)
          .background(WorkvayaRed)
          .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Filled.CameraAlt,
          contentDescription = "Edit profile photo",
          tint = Color.White,
          modifier = Modifier.size(12.dp)
        )
      }
    }
  }
}

@Composable
fun ProfilePhotoEditorDialog(
  userId: String,
  displayName: String,
  currentPath: String?,
  onPhotoChanged: (String?) -> Unit,
  onDismiss: () -> Unit
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(WorkvayaHeaderGradient)
            .padding(horizontal = 18.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Profile Photograph", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
            Text(displayName, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
          }
        }

        Column(
          modifier = Modifier.padding(18.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          WorkvayaAvatar(
            userId = userId,
            displayName = displayName,
            size = 92.dp,
            editable = false
          )

          WorkvayaMediaPicker(
            ownerUserId = userId,
            entityRef = "avatar:$userId",
            purpose = MediaPurpose.PROFILE_AVATAR,
            title = "Update Profile Photo",
            subtitle = "Take a real selfie/photo or pick from Gallery. Saved across login sessions.",
            maxPhotos = 1,
            allowMultiple = false,
            onAttachmentsChanged = { list ->
              val path = list.firstOrNull()?.localPath
              if (path != null) onPhotoChanged(path)
            }
          )

          if (currentPath != null) {
            OutlinedButton(
              onClick = {
                WorkvayaMediaManager.removeProfilePhoto(userId)
                onPhotoChanged(null)
              },
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Remove Current Photo")
            }
          }

          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = WorkvayaBurgundy),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp),
            shape = RoundedCornerShape(12.dp)
          ) {
            Text("Done", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
