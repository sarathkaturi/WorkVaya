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
import kotlinx.coroutines.launch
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
  remoteUrl: String? = null,
  onPhotoChanged: ((String?) -> Unit)? = null
) {
  val profilePhotos by WorkvayaMediaManager.profilePhotos.collectAsState()
  val remoteUrls by WorkvayaMediaManager.remoteProfilePhotoUrls.collectAsState()
  val isCurrentAccount = (remoteUrl == null)
  val photoPath = if (WorkvayaMediaManager.MEDIA_ENABLED && isCurrentAccount) {
    WorkvayaMediaManager.resolveProfilePhotoPath(userId, isCurrentAccount = true)
  } else null
  val resolvedRemoteUrl = if (WorkvayaMediaManager.MEDIA_ENABLED) {
    remoteUrl ?: WorkvayaMediaManager.resolveRemoteProfilePhotoUrl(userId, isCurrentAccount = true)
  } else null
  val canEdit = editable && WorkvayaMediaManager.MEDIA_ENABLED
  var showPhotoSheet by remember { mutableStateOf(false) }

  LaunchedEffect(userId, isCurrentAccount) {
    if (WorkvayaMediaManager.MEDIA_ENABLED && isCurrentAccount && photoPath == null && resolvedRemoteUrl == null) {
      WorkvayaMediaManager.restoreRemoteProfilePhoto(userId)
    }
  }

  if (showPhotoSheet && canEdit) {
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
      if (canEdit) Modifier.clickable { showPhotoSheet = true }.testTag("profile_avatar_edit")
      else Modifier
    )

  val initials = remember(displayName) {
    val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    when {
      parts.size >= 2 -> "${parts.first().take(1)}${parts.last().take(1)}".uppercase()
      parts.size == 1 -> parts.first().take(2).uppercase()
      else -> "WV"
    }
  }

  Box(modifier = containerModifier) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .clip(CircleShape)
        .background(
          if (onGradientSurface) Color.White.copy(alpha = 0.22f)
          else WorkvayaBurgundy
        )
        .border(
          width = if (onGradientSurface) 2.dp else 1.5.dp,
          color = if (onGradientSurface) Color.White.copy(alpha = 0.75f) else WorkvayaRed.copy(alpha = 0.45f),
          shape = CircleShape
        ),
      contentAlignment = Alignment.Center
    ) {
      if (photoPath != null || !resolvedRemoteUrl.isNullOrBlank()) {
        AsyncImage(
          model = if (photoPath != null) File(photoPath) else resolvedRemoteUrl,
          contentDescription = "$displayName profile photograph",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      } else {
        Text(
          text = initials,
          style = if (size >= 56.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }
    }

    if (canEdit) {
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
  val scope = rememberCoroutineScope()
  var removing by remember { mutableStateOf(false) }
  var removalError by remember { mutableStateOf("") }
  Dialog(onDismissRequest = { if (!removing) onDismiss() }) {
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
            subtitle = "Take a selfie or pick from Gallery. Synced securely to cloud storage.",
            maxPhotos = 1,
            allowMultiple = false,
            onAttachmentsChanged = { list ->
              val path = list.firstOrNull()?.localPath
              if (path != null) onPhotoChanged(path)
            }
          )

          val attachments by WorkvayaMediaManager.attachments.collectAsState()
          val currentAvatar = remember(attachments, userId) {
            WorkvayaMediaManager.latestProfileAvatarAttachment(userId)
          }
          if (currentAvatar != null) {
            val statusLabel = when (currentAvatar.uploadState) {
              com.example.data.media.MediaUploadState.UPLOADING -> "Uploading to cloud storage..."
              com.example.data.media.MediaUploadState.UPLOADED -> "Uploaded & synced"
              com.example.data.media.MediaUploadState.FAILED_RETRYABLE ->
                "Upload failed: ${currentAvatar.errorMessage ?: "Tap Retry"}"
              com.example.data.media.MediaUploadState.LOCAL_READY ->
                "Saved locally only — upload required for worker activation"
            }
            Text(
              text = statusLabel,
              style = MaterialTheme.typography.bodySmall,
              color = if (currentAvatar.uploadState == com.example.data.media.MediaUploadState.FAILED_RETRYABLE) {
                MaterialTheme.colorScheme.error
              } else {
                MaterialTheme.colorScheme.primary
              }
            )
            if (currentAvatar.uploadState == com.example.data.media.MediaUploadState.FAILED_RETRYABLE ||
              currentAvatar.uploadState == com.example.data.media.MediaUploadState.LOCAL_READY
            ) {
              Button(
                onClick = { scope.launch { WorkvayaMediaManager.retryUpload(currentAvatar.id) } },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(12.dp)
              ) {
                Text("Retry Upload")
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                "Consent to show profile photo publicly (required for Worker mode)",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
              )
              Switch(
                checked = currentAvatar.visibility == com.example.data.media.MediaVisibility.PUBLIC_PROFILE,
                onCheckedChange = { isPublic ->
                  scope.launch {
                    WorkvayaMediaManager.updateAttachmentVisibility(currentAvatar.id, userId, isPublic)
                  }
                }
              )
            }
          }

          if (currentPath != null) {
            if (removalError.isNotBlank()) Text(removalError,color=MaterialTheme.colorScheme.error)
            OutlinedButton(
              enabled = !removing,
              onClick = {
                removing = true
                scope.launch {
                  val result = runCatching {
                    val api = com.example.data.remote.MarketplaceRemote.service()
                    com.example.data.remote.MarketplaceRemote.checked(
                      api.updateProfilePhoto(com.example.data.remote.UpdateProfilePhotoRequestDto(null)))
                  }
                  removing = false
                  if (result.isSuccess) {
                    WorkvayaMediaManager.removeProfilePhoto(userId)
                    onPhotoChanged(null)
                    onDismiss()
                  } else removalError = "Photo removal failed. Check your connection and retry."
                }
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
