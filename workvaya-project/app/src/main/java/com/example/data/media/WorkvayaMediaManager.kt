package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.remote.BackendConnectionState
import com.example.data.remote.MarketplaceRemote
import com.example.data.remote.UpdateProfilePhotoRequestDto
import com.example.data.remote.WorkvayaApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.min

/**
 * Centralized on-device Media Manager shared across ALL WORKVAYA screens.
 * Handles private camera capture URIs, real-bitmap resize/crop/rotate, thumbnail generation,
 * SHA-256 duplicate prevention, private persistent metadata (survives logout/login),
 * and honest authenticated upload/retry against the NestJS /api/v1/media module.
 */
object WorkvayaMediaManager {

  // Restored for V1 with Supabase S3-compatible storage.
  const val MEDIA_ENABLED = true

  private const val ROOT_DIR_NAME = "workvaya_media"
  private const val CAMERA_CACHE_DIR = "camera_captures"
  private const val METADATA_FILE = "media_metadata.json"

  private var appContext: Context? = null

  private val _attachments = MutableStateFlow<List<MediaAttachment>>(emptyList())
  val attachments: StateFlow<List<MediaAttachment>> = _attachments.asStateFlow()

  private val _profilePhotos = MutableStateFlow<Map<String, String>>(emptyMap())
  val profilePhotos: StateFlow<Map<String, String>> = _profilePhotos.asStateFlow()

  private val _remoteProfilePhotoUrls = MutableStateFlow<Map<String, String>>(emptyMap())
  val remoteProfilePhotoUrls: StateFlow<Map<String, String>> = _remoteProfilePhotoUrls.asStateFlow()

  private val remotePhotoExpiryEpochSec = mutableMapOf<String, Long>()
  var onAvatarUploaded: (() -> Unit)? = null

  private fun canonicalAccountKey(userId: String): String {
    val fbUid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
    if (!fbUid.isNullOrBlank()) return "fb:$fbUid"
    return userId
  }

  private fun isLegacySharedId(id: String): Boolean {
    return id.isBlank() || id == "default" || id == "demo" || Regex("^u_\\d{1,3}$").matches(id)
  }

  fun clearSessionAvatarState() {
    _remoteProfilePhotoUrls.value = emptyMap()
    remotePhotoExpiryEpochSec.clear()
  }

  fun resolveProfilePhotoPath(userId: String, isCurrentAccount: Boolean = true): String? {
    if (!isCurrentAccount) return null
    val fbUid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
    val path = if (!fbUid.isNullOrBlank()) {
      _profilePhotos.value["fb:$fbUid"]
    } else if (!isLegacySharedId(userId)) {
      _profilePhotos.value[userId]
    } else {
      null
    }
    return path?.takeIf { File(it).exists() }
  }

  fun resolveRemoteProfilePhotoUrl(userId: String, isCurrentAccount: Boolean = true): String? {
    if (!isCurrentAccount) return null
    val fbUid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
    val key = if (!fbUid.isNullOrBlank()) "fb:$fbUid" else userId
    if (isLegacySharedId(key)) return null
    val nowSec = System.currentTimeMillis() / 1000L
    val exp = remotePhotoExpiryEpochSec[key] ?: 0L
    if (exp in 1..nowSec) return null
    return _remoteProfilePhotoUrls.value[key]
  }

  fun latestProfileAvatarAttachment(userId: String): MediaAttachment? {
    val canonical = canonicalAccountKey(userId)
    return _attachments.value.firstOrNull {
      it.purpose == MediaPurpose.PROFILE_AVATAR && (it.ownerUserId == userId || it.ownerUserId == canonical)
    }
  }

  fun init(context: Context) {
    if (appContext != null) return
    appContext = context.applicationContext
    loadMetadataFromDisk(context.applicationContext)
  }

  /**
   * Creates a private temporary URI for ActivityResultContracts.TakePicture().
   * Never writes to public gallery or requests broad storage permissions.
   */
  fun createCameraCaptureUri(context: Context, prefix: String = "WVY"): Uri {
    val dir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
    val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_-]"), "").take(16).ifBlank { "WVY" }
    val file = File(dir, "${safePrefix}_$stamp.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  }

  fun getProfilePhotoPath(userId: String): String? = resolveProfilePhotoPath(userId)

  fun hasUploadedProfilePhoto(userId: String): Boolean {
    val canonical = canonicalAccountKey(userId)
    return _attachments.value.any {
      (it.ownerUserId == userId || it.ownerUserId == canonical) &&
        it.purpose == MediaPurpose.PROFILE_AVATAR &&
        it.visibility == MediaVisibility.PUBLIC_PROFILE &&
        it.uploadState == MediaUploadState.UPLOADED &&
        !it.remoteMediaId.isNullOrBlank()
    } || resolveRemoteProfilePhotoUrl(userId) != null
  }

  fun hasPublicProfilePhoto(userId: String): Boolean {
    return hasUploadedProfilePhoto(userId)
  }

  suspend fun restoreRemoteProfilePhoto(userId: String): Result<String?> = withContext(Dispatchers.IO) {
    runCatching {
      val expectedUid = MarketplaceRemote.uid()
      if (expectedUid == null || WorkvayaApiClient.configuredBaseUrl.isBlank()) {
        return@runCatching resolveRemoteProfilePhotoUrl(userId)
      }
      val existingUrl = resolveRemoteProfilePhotoUrl(userId)
      if (!existingUrl.isNullOrBlank()) return@runCatching existingUrl

      val api = MarketplaceRemote.service()
      val listResp = api.listMedia(purpose = MediaPurpose.PROFILE_AVATAR.apiName)
      if (!listResp.isSuccessful || MarketplaceRemote.uid() != expectedUid) return@runCatching null
      val latest = listResp.body().orEmpty().firstOrNull() ?: return@runCatching null
      val signedResp = api.getSignedMediaUrl(latest.id)
      if (!signedResp.isSuccessful || MarketplaceRemote.uid() != expectedUid) return@runCatching null
      val signed = signedResp.body() ?: return@runCatching null

      val canonical = "fb:$expectedUid"
      remotePhotoExpiryEpochSec[canonical] = signed.expiresAtEpochSec
      _remoteProfilePhotoUrls.value = _remoteProfilePhotoUrls.value + (canonical to signed.url)
      signed.url
    }
  }

  fun attachmentsForEntity(entityRef: String, purpose: MediaPurpose? = null): List<MediaAttachment> {
    return _attachments.value.filter {
      it.entityRef == entityRef && (purpose == null || it.purpose == purpose)
    }
  }

  /**
   * Decodes a real image from camera or Android Photo Picker, applies user rotation & optional
   * square crop, validates content/size, writes optimized JPEG + 256px thumbnail into private
   * app storage, prevents duplicates via SHA-256, and persists metadata.
   */
  suspend fun importAndProcessImage(
    context: Context,
    sourceUri: Uri,
    ownerUserId: String,
    entityRef: String,
    purpose: MediaPurpose,
    categoryId: String? = null,
    rotationDegrees: Int = 0,
    cropSquare: Boolean = (purpose == MediaPurpose.PROFILE_AVATAR),
    maxDimensionPx: Int = if (purpose == MediaPurpose.PROFILE_AVATAR) 720 else 1280,
    aiAnalysisRequested: Boolean = false
  ): Result<MediaAttachment> = withContext(Dispatchers.IO) {
    runCatching {
      init(context)
      val resolver = context.contentResolver
      val rawBytes = resolver.openInputStream(sourceUri)?.use { it.readBytes() }
        ?: throw IllegalStateException("Could not read selected image.")

      val sniffedMime = MediaValidationRules.sniffImageMimeType(rawBytes)
        ?: resolver.getType(sourceUri)
        ?: "image/jpeg"

      MediaValidationRules.validateUpload(
        mimeType = sniffedMime,
        sizeBytes = rawBytes.size.toLong(),
        headerBytes = rawBytes.take(16).toByteArray(),
        purpose = purpose
      ).getOrThrow()

      val decoded = decodeSampledBitmap(rawBytes, maxDimensionPx)
        ?: throw IllegalStateException("Unable to decode image data.")

      val transformed = transformBitmap(
        source = decoded,
        rotationDegrees = ((rotationDegrees % 360) + 360) % 360,
        cropSquare = cropSquare
      )

      val targetMaxBytes = if (purpose == MediaPurpose.PROFILE_AVATAR) 150 * 1024 else 300 * 1024
      val initialQuality = if (purpose == MediaPurpose.PROFILE_AVATAR) 84 else 80
      val optimizedBytes = compressToTargetBytes(transformed, initialQuality, targetMaxBytes)

      val sha256 = MediaValidationRules.sha256Hex(optimizedBytes)

      // Duplicate prevention within same owner + entityRef + purpose
      val existing = _attachments.value.firstOrNull {
        it.ownerUserId == ownerUserId &&
          it.entityRef == entityRef &&
          it.purpose == purpose &&
          it.sha256Hex == sha256 &&
          File(it.localPath).exists()
      }
      if (existing != null) {
        if (decoded !== transformed) decoded.recycle()
        transformed.recycle()
        return@runCatching existing
      }

      val safeVisibility = MediaValidationRules.enforceSafeVisibility(purpose, purpose.defaultVisibility)
      val bucketDir = File(context.filesDir, "$ROOT_DIR_NAME/${safeVisibility.name.lowercase(Locale.US)}").apply { mkdirs() }
      val thumbDir = File(bucketDir, "thumbs").apply { mkdirs() }

      val id = "med_${UUID.randomUUID().toString().replace("-", "").take(14)}"
      val originalName = queryDisplayName(context, sourceUri) ?: "${purpose.apiName.lowercase(Locale.US)}_$id.jpg"
      val outFile = File(bucketDir, "$id.jpg")
      FileOutputStream(outFile).use { it.write(optimizedBytes) }

      val thumbBitmap = createThumbnailBitmap(transformed, 256)
      val thumbFile = File(thumbDir, "${id}_thumb.jpg")
      FileOutputStream(thumbFile).use { out ->
        thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 74, out)
      }

      val width = transformed.width
      val height = transformed.height
      if (thumbBitmap !== transformed) thumbBitmap.recycle()
      if (decoded !== transformed) decoded.recycle()
      transformed.recycle()

      val attachment = MediaAttachment(
        id = id,
        ownerUserId = ownerUserId,
        entityRef = entityRef,
        purpose = purpose,
        visibility = safeVisibility,
        categoryId = categoryId,
        localPath = outFile.absolutePath,
        thumbnailPath = thumbFile.absolutePath,
        fileName = originalName,
        mimeType = "image/jpeg",
        sizeBytes = optimizedBytes.size.toLong(),
        widthPx = width,
        heightPx = height,
        rotationDegrees = ((rotationDegrees % 360) + 360) % 360,
        cropSquare = cropSquare,
        sha256Hex = sha256,
        uploadState = MediaUploadState.LOCAL_READY,
        uploadProgress = 0f,
        aiAnalysisRequested = aiAnalysisRequested
      )

      if (purpose == MediaPurpose.PROFILE_AVATAR) {
        val canonical = canonicalAccountKey(ownerUserId)
        val stalePendingAvatars = _attachments.value.filter {
          (it.ownerUserId == ownerUserId || it.ownerUserId == canonical) &&
            it.purpose == MediaPurpose.PROFILE_AVATAR &&
            it.uploadState != MediaUploadState.UPLOADED
        }
        stalePendingAvatars.forEach { deleteLocalFiles(it) }
        _attachments.value = listOf(attachment) + _attachments.value.filterNot {
          (it.ownerUserId == ownerUserId || it.ownerUserId == canonical) &&
            it.purpose == MediaPurpose.PROFILE_AVATAR &&
            it.uploadState != MediaUploadState.UPLOADED
        }
      } else {
        _attachments.value = listOf(attachment) + _attachments.value
      }
      persistMetadataToDisk(context)
      attachment
    }
  }

  /**
   * Attempts authenticated upload to the central NestJS /api/v1/media endpoint.
   * When backend is unconfigured or unreachable, marks honestly as FAILED_RETRYABLE
   * while keeping the processed photo safely stored on device for retry.
   */
  suspend fun uploadAttachment(
    mediaId: String,
    overrideBaseUrl: String? = null
  ): Result<MediaAttachment> = withContext(Dispatchers.IO) {
    val current = _attachments.value.firstOrNull { it.id == mediaId }
      ?: return@withContext Result.failure(IllegalArgumentException("Media item not found."))

    updateAttachment(mediaId) {
      it.copy(uploadState = MediaUploadState.UPLOADING, uploadProgress = 0.2f, errorMessage = null)
    }

    val baseUrl = (overrideBaseUrl ?: WorkvayaApiClient.configuredBaseUrl).trim()
    if (baseUrl.isBlank()) {
      delay(250)
      val updated = updateAttachment(mediaId) {
        it.copy(
          uploadState = MediaUploadState.LOCAL_READY,
          uploadProgress = 1f,
          errorMessage = "Saved privately on device. Configure live backend URL to sync remotely."
        )
      }
      return@withContext Result.success(updated ?: current)
    }

    runCatching {
      val file = File(current.localPath)
      if (!file.exists()) throw IllegalStateException("Local image file is missing.")
      val expectedUid = if (overrideBaseUrl == null) MarketplaceRemote.uid() else null
      val api = if (overrideBaseUrl != null) {
        WorkvayaApiClient.buildService(baseUrl)
      } else if (MarketplaceRemote.uid() != null) {
        MarketplaceRemote.service()
      } else {
        WorkvayaApiClient.buildService(baseUrl)
      }
      val reqFile = file.asRequestBody(current.mimeType.toMediaTypeOrNull())
      val filePart = MultipartBody.Part.createFormData("file", current.fileName, reqFile)
      val textType = "text/plain".toMediaTypeOrNull()

      updateAttachment(mediaId) { it.copy(uploadProgress = 0.55f) }

      val resp = api.uploadMedia(
        file = filePart,
        entityRef = current.entityRef.toRequestBody(textType),
        purpose = current.purpose.apiName.toRequestBody(textType),
        visibility = current.visibility.name.toRequestBody(textType),
        categoryId = current.categoryId?.toRequestBody(textType),
        sha256Hash = current.sha256Hex.toRequestBody(textType),
        idempotencyKey = current.id
      )

      if (!resp.isSuccessful || resp.body() == null) {
        val msg = when (resp.code()) {
          404 -> "Profile photo upload is temporarily unavailable. Your photo is saved privately—please tap Retry later."
          503 -> "Cloud media storage is temporarily unavailable (HTTP 503)."
          else -> "Server rejected upload (HTTP ${resp.code()})."
        }
        throw IllegalStateException(msg)
      }

      val remote = resp.body()!!
      if (expectedUid != null && MarketplaceRemote.uid() != expectedUid) {
        throw IllegalStateException("Account changed during upload.")
      }
      if (current.purpose == MediaPurpose.PROFILE_AVATAR) {
        MarketplaceRemote.checked(api.updateProfilePhoto(UpdateProfilePhotoRequestDto(mediaId = remote.id)))
      }
      val updated = updateAttachment(mediaId) {
        it.copy(
          remoteMediaId = remote.id,
          uploadState = MediaUploadState.UPLOADED,
          uploadProgress = 1f,
          errorMessage = null
        )
      }!!
      if (current.purpose == MediaPurpose.PROFILE_AVATAR) {
        val canonical = canonicalAccountKey(current.ownerUserId)
        val oldAvatars = _attachments.value.filter {
          it.id != updated.id &&
            (it.ownerUserId == current.ownerUserId || it.ownerUserId == canonical) &&
            it.purpose == MediaPurpose.PROFILE_AVATAR
        }
        oldAvatars.forEach { deleteLocalFiles(it) }
        _attachments.value = _attachments.value.filterNot { old -> oldAvatars.any { it.id == old.id } }
        _profilePhotos.value = _profilePhotos.value +
          (current.ownerUserId to updated.localPath) +
          (canonical to updated.localPath)
      }
      appContext?.let { persistMetadataToDisk(it) }
      if (current.purpose == MediaPurpose.PROFILE_AVATAR && overrideBaseUrl == null) {
        restoreRemoteProfilePhoto(current.ownerUserId)
        onAvatarUploaded?.invoke()
      }
      updated
    }.onFailure { err ->
      val reason = if (WorkvayaApiClient.connectionState.value == BackendConnectionState.UNREACHABLE) {
        "Backend unreachable — tap Retry when back online."
      } else {
        err.message ?: "Upload failed — tap Retry."
      }
      updateAttachment(mediaId) {
        it.copy(
          uploadState = MediaUploadState.FAILED_RETRYABLE,
          uploadProgress = 0f,
          errorMessage = reason
        )
      }
      appContext?.let { persistMetadataToDisk(it) }
    }
  }

  suspend fun retryUpload(mediaId: String): Result<MediaAttachment> = uploadAttachment(mediaId)

  suspend fun deleteAttachmentRemote(
    mediaId: String,
    requesterUserId: String,
    isPlatformStaff: Boolean = false
  ): Result<Unit> = withContext(Dispatchers.IO) {
    val item = _attachments.value.firstOrNull { it.id == mediaId }
      ?: return@withContext Result.failure(IllegalArgumentException("Media item not found."))
    if (item.ownerUserId != requesterUserId && !isPlatformStaff) {
      return@withContext Result.failure(SecurityException("You do not have permission to delete this photograph."))
    }
    if (item.isLockedForRetention && !isPlatformStaff) {
      return@withContext Result.failure(IllegalStateException("Submitted evidence is retained under platform dispute policy."))
    }
    val remoteId = item.remoteMediaId
    if (!remoteId.isNullOrBlank()) {
      val delResp = runCatching { MarketplaceRemote.service().deleteMedia(remoteId) }.getOrNull()
      if (delResp == null) return@withContext Result.failure(IllegalStateException("Could not confirm deletion. Please retry."))
      if (!delResp.isSuccessful && delResp.code() != 404) {
        return@withContext Result.failure(IllegalStateException("Failed to delete remote photo (HTTP ${delResp.code()})."))
      }
    }
    deleteAttachment(mediaId, requesterUserId, isPlatformStaff)
  }

  suspend fun updateAttachmentVisibility(
    mediaId: String,
    requesterUserId: String,
    isPublic: Boolean
  ): Result<MediaAttachment> = withContext(Dispatchers.IO) {
    val item = _attachments.value.firstOrNull { it.id == mediaId }
      ?: return@withContext Result.failure(IllegalArgumentException("Media item not found."))
    if (item.ownerUserId != requesterUserId) {
      return@withContext Result.failure(SecurityException("Only the owner may change photo visibility."))
    }
    if (
      item.purpose == MediaPurpose.VERIFICATION_DOC ||
      item.purpose == MediaPurpose.HEALTHCARE_PRIVATE ||
      item.visibility == MediaVisibility.RESTRICTED_DOCUMENT ||
      item.visibility == MediaVisibility.RESTRICTED_HEALTHCARE
    ) {
      return@withContext Result.failure(SecurityException("Private verification and healthcare documents can never be made public."))
    }
    val nextVisibility = if (isPublic) MediaVisibility.PUBLIC_PROFILE else MediaVisibility.PRIVATE_EVIDENCE
    val remoteId = item.remoteMediaId
    if (remoteId.isNullOrBlank() || MarketplaceRemote.uid() == null || WorkvayaApiClient.configuredBaseUrl.isBlank()) {
      return@withContext Result.failure(IllegalStateException("Sign in and finish uploading before changing visibility."))
    } else {
      val resp = runCatching {
        MarketplaceRemote.service().updateMediaVisibility(remoteId, mapOf("isPublic" to isPublic))
      }.getOrElse {
        return@withContext Result.failure(it)
      }
      if (!resp.isSuccessful) {
        return@withContext Result.failure(IllegalStateException("Could not update visibility (HTTP ${resp.code()})."))
      }
    }
    val updated = updateAttachment(mediaId) { it.copy(visibility = nextVisibility) }
      ?: return@withContext Result.failure(IllegalStateException("Media item disappeared."))
    appContext?.let { persistMetadataToDisk(it) }
    Result.success(updated)
  }

  fun removeProfilePhoto(userId: String) {
    val canonical = canonicalAccountKey(userId)
    val existing = _attachments.value.filter {
      (it.ownerUserId == userId || it.ownerUserId == canonical) && it.purpose == MediaPurpose.PROFILE_AVATAR
    }
    existing.forEach { deleteLocalFiles(it) }
    _attachments.value = _attachments.value.filterNot {
      (it.ownerUserId == userId || it.ownerUserId == canonical) && it.purpose == MediaPurpose.PROFILE_AVATAR
    }
    _profilePhotos.value = _profilePhotos.value - userId - canonical
    _remoteProfilePhotoUrls.value = _remoteProfilePhotoUrls.value - userId - canonical
    remotePhotoExpiryEpochSec.remove(userId)
    remotePhotoExpiryEpochSec.remove(canonical)
    appContext?.let { persistMetadataToDisk(it) }
  }

  fun deleteAttachment(mediaId: String, requesterUserId: String, isPlatformStaff: Boolean = false): Result<Unit> {
    val item = _attachments.value.firstOrNull { it.id == mediaId }
      ?: return Result.failure(IllegalArgumentException("Media item not found."))
    if (item.ownerUserId != requesterUserId && !isPlatformStaff) {
      return Result.failure(SecurityException("You do not have permission to delete this photograph."))
    }
    if (item.isLockedForRetention && !isPlatformStaff) {
      return Result.failure(IllegalStateException("Submitted evidence is retained under platform dispute policy."))
    }
    deleteLocalFiles(item)
    _attachments.value = _attachments.value.filterNot { it.id == mediaId }
    if (item.purpose == MediaPurpose.PROFILE_AVATAR) {
      _profilePhotos.value = _profilePhotos.value - item.ownerUserId
    }
    appContext?.let { persistMetadataToDisk(it) }
    return Result.success(Unit)
  }

  fun getAuthorizedAttachments(
    viewerUserId: String,
    isPlatformStaff: Boolean,
    entityRef: String? = null,
    isTransactionParticipant: Boolean = false
  ): List<MediaAttachment> {
    return _attachments.value.filter { item ->
      (entityRef == null || item.entityRef == entityRef) &&
        MediaValidationRules.canViewerAccess(item, viewerUserId, isPlatformStaff, isTransactionParticipant)
    }
  }

  /**
   * Loads a preview bitmap safely for the in-app Crop & Rotate editor.
   */
  fun decodePreviewBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? {
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        decodeSampledBitmap(stream.readBytes(), maxDim)
      }
    }.getOrNull()
  }

  private fun decodeSampledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
      sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
    val scale = min(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height))
    if (scale >= 0.99f) return decoded
    val scaled = Bitmap.createScaledBitmap(
      decoded,
      (decoded.width * scale).toInt().coerceAtLeast(1),
      (decoded.height * scale).toInt().coerceAtLeast(1),
      true
    )
    if (scaled !== decoded) decoded.recycle()
    return scaled
  }

  fun transformBitmap(source: Bitmap, rotationDegrees: Int, cropSquare: Boolean): Bitmap {
    val rotated = if (rotationDegrees % 360 != 0) {
      val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
      Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    } else {
      source
    }
    if (!cropSquare) return rotated
    val side = min(rotated.width, rotated.height)
    val x = (rotated.width - side) / 2
    val y = (rotated.height - side) / 2
    val cropped = Bitmap.createBitmap(rotated, x, y, side, side)
    if (rotated !== source && rotated !== cropped) rotated.recycle()
    return cropped
  }

  private fun compressToTargetBytes(bitmap: Bitmap, startQuality: Int, maxBytes: Int): ByteArray {
    var quality = startQuality
    var bytes: ByteArray
    do {
      bytes = ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        out.toByteArray()
      }
      if (bytes.size <= maxBytes || quality <= 45) break
      quality -= 10
    } while (true)
    return bytes
  }

  private fun createThumbnailBitmap(source: Bitmap, maxDim: Int): Bitmap {
    val scale = min(1f, maxDim.toFloat() / maxOf(source.width, source.height))
    if (scale >= 0.99f) return source
    return Bitmap.createScaledBitmap(
      source,
      (source.width * scale).toInt().coerceAtLeast(1),
      (source.height * scale).toInt().coerceAtLeast(1),
      true
    )
  }

  private fun queryDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    }.getOrNull()
  }

  private fun updateAttachment(id: String, transform: (MediaAttachment) -> MediaAttachment): MediaAttachment? {
    var result: MediaAttachment? = null
    _attachments.value = _attachments.value.map {
      if (it.id == id) {
        val next = transform(it)
        result = next
        next
      } else it
    }
    return result
  }

  private fun deleteLocalFiles(item: MediaAttachment) {
    runCatching { File(item.localPath).delete() }
    runCatching { File(item.thumbnailPath).delete() }
  }

  private fun metadataFile(context: Context): File =
    File(File(context.filesDir, ROOT_DIR_NAME).apply { mkdirs() }, METADATA_FILE)

  private fun persistMetadataToDisk(context: Context) {
    runCatching {
      val arr = JSONArray()
      _attachments.value.forEach { item ->
        arr.put(JSONObject().apply {
          put("id", item.id)
          put("ownerUserId", item.ownerUserId)
          put("entityRef", item.entityRef)
          put("purpose", item.purpose.name)
          put("visibility", item.visibility.name)
          put("categoryId", item.categoryId ?: "")
          put("localPath", item.localPath)
          put("thumbnailPath", item.thumbnailPath)
          put("fileName", item.fileName)
          put("mimeType", item.mimeType)
          put("sizeBytes", item.sizeBytes)
          put("widthPx", item.widthPx)
          put("heightPx", item.heightPx)
          put("rotationDegrees", item.rotationDegrees)
          put("cropSquare", item.cropSquare)
          put("sha256Hex", item.sha256Hex)
          put("remoteMediaId", item.remoteMediaId ?: "")
          put("uploadState", item.uploadState.name)
          put("uploadProgress", item.uploadProgress.toDouble())
          put("errorMessage", item.errorMessage ?: "")
          put("consentConfirmed", item.consentConfirmed)
          put("aiAnalysisRequested", item.aiAnalysisRequested)
          put("createdAtMs", item.createdAtMs)
        })
      }
      metadataFile(context).writeText(arr.toString())
    }
  }

  private fun loadMetadataFromDisk(context: Context) {
    runCatching {
      val f = metadataFile(context)
      if (!f.exists()) return
      val arr = JSONArray(f.readText())
      val loaded = mutableListOf<MediaAttachment>()
      val avatars = mutableMapOf<String, String>()
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        val localPath = o.getString("localPath")
        if (!File(localPath).exists()) continue
        val purpose = runCatching { MediaPurpose.valueOf(o.getString("purpose")) }.getOrDefault(MediaPurpose.BOOKING_REFERENCE)
        val visibility = runCatching { MediaVisibility.valueOf(o.getString("visibility")) }.getOrDefault(purpose.defaultVisibility)
        val uploadState = runCatching { MediaUploadState.valueOf(o.getString("uploadState")) }.getOrDefault(MediaUploadState.LOCAL_READY)
        val item = MediaAttachment(
          id = o.getString("id"),
          ownerUserId = o.getString("ownerUserId"),
          entityRef = o.getString("entityRef"),
          purpose = purpose,
          visibility = visibility,
          categoryId = o.optString("categoryId").ifBlank { null },
          localPath = localPath,
          thumbnailPath = o.optString("thumbnailPath", localPath),
          fileName = o.optString("fileName", "photo.jpg"),
          mimeType = o.optString("mimeType", "image/jpeg"),
          sizeBytes = o.optLong("sizeBytes", 0L),
          widthPx = o.optInt("widthPx", 0),
          heightPx = o.optInt("heightPx", 0),
          rotationDegrees = o.optInt("rotationDegrees", 0),
          cropSquare = o.optBoolean("cropSquare", false),
          sha256Hex = o.optString("sha256Hex", ""),
          remoteMediaId = o.optString("remoteMediaId").ifBlank { null },
          uploadState = uploadState,
          uploadProgress = o.optDouble("uploadProgress", 0.0).toFloat(),
          errorMessage = o.optString("errorMessage").ifBlank { null },
          consentConfirmed = o.optBoolean("consentConfirmed", true),
          aiAnalysisRequested = o.optBoolean("aiAnalysisRequested", false),
          createdAtMs = o.optLong("createdAtMs", 0L)
        )
        loaded.add(item)
        if (
          purpose == MediaPurpose.PROFILE_AVATAR &&
          uploadState == MediaUploadState.UPLOADED &&
          !item.remoteMediaId.isNullOrBlank() &&
          !isLegacySharedId(item.ownerUserId)
        ) {
          avatars[item.ownerUserId] = localPath
        }
      }
      _attachments.value = loaded
      _profilePhotos.value = avatars
    }
  }
}
