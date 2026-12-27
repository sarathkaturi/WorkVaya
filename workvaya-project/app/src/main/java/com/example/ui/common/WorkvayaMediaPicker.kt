package com.example.ui.common

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.media.MediaAttachment
import com.example.data.media.MediaPurpose
import com.example.data.media.MediaUploadState
import com.example.data.media.MediaVisibility
import com.example.data.media.WorkvayaMediaManager
import com.example.ui.theme.WorkvayaBurgundy
import com.example.ui.theme.WorkvayaPurple
import com.example.ui.theme.WorkvayaPurpleSoft
import com.example.ui.theme.WorkvayaRed
import kotlinx.coroutines.launch
import java.io.File

/**
 * Universal WORKVAYA Camera & Gallery Photo Picker.
 * Reused across profiles, services, bookings, chats, delivery proofs, reports, returns, and disputes.
 *
 * - Requests CAMERA permission ONLY when the user taps Take Photo.
 * - Uses Android's zero-permission Photo Picker for gallery selection (single & multi-select).
 * - Opens in-app Crop / Rotate / Preview editor before persisting.
 * - Tracks upload progress, retry recovery, privacy classification, and deletion rules.
 */
@Composable
fun WorkvayaMediaPicker(
  ownerUserId: String,
  entityRef: String,
  purpose: MediaPurpose,
  modifier: Modifier = Modifier,
  title: String = purpose.displayLabel,
  subtitle: String? = null,
  categoryId: String? = null,
  maxPhotos: Int = purpose.maxCount,
  allowMultiple: Boolean = purpose.allowMultipleDefault && maxPhotos > 1,
  showPrivacyBadge: Boolean = true,
  aiAnalysisSeparateNotice: Boolean = false,
  onProcessingChanged: (Boolean) -> Unit = {},
  onAttachmentsChanged: (List<MediaAttachment>) -> Unit = {}
) {
  if (!WorkvayaMediaManager.MEDIA_ENABLED || purpose != MediaPurpose.PROFILE_AVATAR) return
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val allAttachments by WorkvayaMediaManager.attachments.collectAsState()

  LaunchedEffect(context) {
    WorkvayaMediaManager.init(context)
  }

  val entityItems = remember(allAttachments, entityRef, purpose) {
    allAttachments.filter { it.entityRef == entityRef && it.purpose == purpose }
  }

  LaunchedEffect(entityItems) {
    onAttachmentsChanged(entityItems)
  }

  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var editingSourceUri by remember { mutableStateOf<Uri?>(null) }
  var editingReplaceId by remember { mutableStateOf<String?>(null) }
  var cameraError by remember { mutableStateOf<String?>(null) }
  var isProcessing by remember { mutableStateOf(false) }
  LaunchedEffect(isProcessing) { onProcessingChanged(isProcessing) }

  val takePictureLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture()
  ) { success ->
    val uri = pendingCameraUri
    if (success && uri != null) {
      cameraError = null
      editingSourceUri = uri
    } else if (!success && uri != null) {
      cameraError = null // User cancelled camera cleanly
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      cameraError = null
      runCatching {
        val uri = WorkvayaMediaManager.createCameraCaptureUri(context, purpose.apiName)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
      }.onFailure {
        cameraError = "Could not launch device camera on this device."
      }
    } else {
      cameraError = "Camera permission is needed only when taking a new photo. You can still pick from Gallery."
    }
  }

  fun launchCamera() {
    val hasPermission = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
    if (hasPermission) {
      runCatching {
        val uri = WorkvayaMediaManager.createCameraCaptureUri(context, purpose.apiName)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
      }.onFailure {
        cameraError = "Camera unavailable right now. Please try Choose Gallery."
      }
    } else {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  val singleGalleryLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      cameraError = null
      editingSourceUri = uri
    }
  }

  val multiGalleryLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = maxPhotos.coerceIn(2, 10))
  ) { uris ->
    if (uris.isNotEmpty()) {
      cameraError = null
      val remainingSlots = (maxPhotos - entityItems.size).coerceAtLeast(1)
      val toImport = uris.take(remainingSlots)
      if (toImport.size == 1) {
        editingSourceUri = toImport.first()
      } else {
        scope.launch {
          isProcessing = true
          var lastError: String? = null
          toImport.forEach { uri ->
            val res = WorkvayaMediaManager.importAndProcessImage(
              context = context,
              sourceUri = uri,
              ownerUserId = ownerUserId,
              entityRef = entityRef,
              purpose = purpose,
              categoryId = categoryId,
              cropSquare = (purpose == MediaPurpose.PROFILE_AVATAR)
            )
            res.onSuccess { item ->
              WorkvayaMediaManager.uploadAttachment(item.id)
            }.onFailure { err ->
              lastError = err.message
            }
          }
          cameraError = lastError
          isProcessing = false
        }
      }
    }
  }

  fun launchGallery() {
    val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    if (allowMultiple && editingReplaceId == null && (maxPhotos - entityItems.size) > 1) {
      multiGalleryLauncher.launch(req)
    } else {
      singleGalleryLauncher.launch(req)
    }
  }

  editingSourceUri?.let { uri ->
    ImageEditorDialog(
      sourceUri = uri,
      title = if (editingReplaceId != null) "Replace ${purpose.displayLabel}" else "Adjust ${purpose.displayLabel}",
      defaultCropSquare = (purpose == MediaPurpose.PROFILE_AVATAR),
      circularPreviewMask = (purpose == MediaPurpose.PROFILE_AVATAR),
      onRetake = {
        editingSourceUri = null
        launchCamera()
      },
      onConfirm = { rotation, cropSquare ->
        val replaceId = editingReplaceId
        editingSourceUri = null
        editingReplaceId = null
        scope.launch {
          isProcessing = true
          if (replaceId != null) {
            WorkvayaMediaManager.deleteAttachment(replaceId, ownerUserId, isPlatformStaff = false)
          }
          val res = WorkvayaMediaManager.importAndProcessImage(
            context = context,
            sourceUri = uri,
            ownerUserId = ownerUserId,
            entityRef = entityRef,
            purpose = purpose,
            categoryId = categoryId,
            rotationDegrees = rotation,
            cropSquare = cropSquare
          )
          res.onSuccess { saved ->
            cameraError = null
            WorkvayaMediaManager.uploadAttachment(saved.id).onFailure { err ->
              cameraError = err.message ?: "Photo saved locally, but upload failed."
            }
          }.onFailure { err ->
            cameraError = err.message ?: "Could not process selected photo."
          }
          isProcessing = false
        }
      },
      onDismiss = {
        editingSourceUri = null
        editingReplaceId = null
      }
    )
  }

  val canAddMore = entityItems.size < maxPhotos
  val privacy = purpose.defaultVisibility

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
          )
          if (subtitle != null) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        if (maxPhotos > 1) {
          Text(
            text = "${entityItems.size}/$maxPhotos",
            style = MaterialTheme.typography.labelMedium,
            color = WorkvayaBurgundy,
            fontWeight = FontWeight.Bold
          )
        }
      }

      if (showPrivacyBadge) {
        val isRestricted = !privacy.isPublicSafe
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = if (isRestricted) WorkvayaPurpleSoft else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = if (isRestricted) Icons.Filled.Lock else Icons.Filled.Public,
              contentDescription = null,
              tint = if (isRestricted) WorkvayaPurple else WorkvayaRed,
              modifier = Modifier.size(12.dp)
            )
            Text(
              text = if (entityRef.startsWith("need-")) "Nearby workers while open" else privacy.label,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = if (isRestricted) WorkvayaPurple else WorkvayaBurgundy
            )
          }
        }
      }

      if (entityItems.isNotEmpty()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(entityItems, key = { it.id }) { item ->
            MediaThumbnailCard(
              item = item,
              onEdit = {
                editingReplaceId = item.id
                editingSourceUri = Uri.fromFile(File(item.localPath))
              },
              onReplaceCamera = {
                editingReplaceId = item.id
                launchCamera()
              },
              onRetry = {
                scope.launch { WorkvayaMediaManager.retryUpload(item.id) }
              },
              onToggleVisibility = if (item.purpose == MediaPurpose.PORTFOLIO_ITEM || item.purpose == MediaPurpose.WORK_COMPLETION) {
                {
                  scope.launch {
                    val makePublic = item.visibility != MediaVisibility.PUBLIC_PROFILE
                    WorkvayaMediaManager.updateAttachmentVisibility(item.id, ownerUserId, makePublic)
                      .onFailure { cameraError = it.message }
                  }
                }
              } else null,
              onRemove = {
                scope.launch {
                  WorkvayaMediaManager.deleteAttachmentRemote(item.id, ownerUserId, isPlatformStaff = false)
                    .onFailure { cameraError = it.message }
                }
              }
            )
          }
        }
      }

      if (isProcessing) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = WorkvayaRed)
          Text("Optimizing & saving photo securely...", style = MaterialTheme.typography.bodySmall)
        }
      }

      if (canAddMore) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = {
              editingReplaceId = null
              launchCamera()
            },
            colors = ButtonDefaults.buttonColors(containerColor = WorkvayaRed),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("media_take_photo_${purpose.apiName.lowercase()}")
          ) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Take Photo", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            onClick = {
              editingReplaceId = null
              launchGallery()
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, WorkvayaBurgundy.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = WorkvayaBurgundy),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("media_choose_gallery_${purpose.apiName.lowercase()}")
          ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Gallery", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }

      if (aiAnalysisSeparateNotice) {
        Text(
          text = "Photos are stored directly for your request. Any AI matching or analysis is optional and separate.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      if (cameraError != null) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
            Text(
              text = cameraError!!,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.weight(1f)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MediaThumbnailCard(
  item: MediaAttachment,
  onEdit: () -> Unit,
  onReplaceCamera: () -> Unit,
  onRetry: () -> Unit,
  onToggleVisibility: (() -> Unit)? = null,
  onRemove: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = Modifier.width(142.dp)
  ) {
    Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(92.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant)
      ) {
        AsyncImage(
          model = File(item.thumbnailPath).takeIf { it.exists() } ?: File(item.localPath),
          contentDescription = item.purpose.displayLabel,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        if (item.uploadState == MediaUploadState.UPLOADING) {
          LinearProgressIndicator(
            progress = { item.uploadProgress.coerceIn(0.1f, 1f) },
            color = WorkvayaRed,
            modifier = Modifier
              .fillMaxWidth()
              .align(Alignment.BottomCenter)
          )
        }
      }

      Text(
        text = "${item.sizeBytes / 1024} KB • ${item.uploadState.label}",
        style = MaterialTheme.typography.labelSmall,
        color = if (item.uploadState == MediaUploadState.FAILED_RETRYABLE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Filled.CropRotate, contentDescription = "Crop or rotate photo", modifier = Modifier.size(18.dp), tint = WorkvayaBurgundy)
        }
        if (item.uploadState == MediaUploadState.FAILED_RETRYABLE) {
          IconButton(onClick = onRetry, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.CloudUpload, contentDescription = "Retry upload", modifier = Modifier.size(18.dp), tint = WorkvayaRed)
          }
        } else if (onToggleVisibility != null) {
          val isPublic = item.visibility == MediaVisibility.PUBLIC_PROFILE
          IconButton(onClick = onToggleVisibility, modifier = Modifier.size(48.dp)) {
            Icon(
              imageVector = if (isPublic) Icons.Filled.Public else Icons.Filled.Lock,
              contentDescription = if (isPublic) "Public on profile" else "Private only",
              modifier = Modifier.size(18.dp),
              tint = if (isPublic) WorkvayaBurgundy else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        } else {
          IconButton(onClick = onReplaceCamera, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Refresh, contentDescription = "Retake photo", modifier = Modifier.size(18.dp), tint = WorkvayaBurgundy)
          }
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove photo", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        }
      }
    }
  }
}
