package com.example.ui.common

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.User
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

/**
 * Genuine standards-compliant QR code generator using ZXing Core and
 * privacy-safe Digital ID PNG card exporter/sharer (no storage permissions required).
 */
object QrCodeGenerator {

  fun generateQrBitmap(
    content: String,
    sizePx: Int = 512,
    darkColor: Int = 0xFF2D112B.toInt(),
    lightColor: Int = AndroidColor.WHITE
  ): Bitmap? {
    val clean = content.trim()
    if (clean.isBlank()) return null
    return runCatching {
      val hints = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to 1,
        EncodeHintType.CHARACTER_SET to "UTF-8"
      )
      val matrix = QRCodeWriter().encode(clean, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
      val pixels = IntArray(sizePx * sizePx)
      for (y in 0 until sizePx) {
        val offset = y * sizePx
        for (x in 0 until sizePx) {
          pixels[offset + x] = if (matrix[x, y]) darkColor else lightColor
        }
      }
      Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
    }.getOrNull()
  }

  fun formatMemberSinceIst(joinedAt: String): String {
    val raw = joinedAt.trim()
    if (raw.isBlank()) return ""
    val ist = java.util.TimeZone.getTimeZone("Asia/Kolkata")
    val outFmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).apply { timeZone = ist }
    val parsers = listOf(
      "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
      "yyyy-MM-dd'T'HH:mm:ss'Z'",
      "yyyy-MM-dd"
    )
    for (pattern in parsers) {
      val parsed = runCatching {
        java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply {
          timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.parse(raw)
      }.getOrNull()
      if (parsed != null) return outFmt.format(parsed)
    }
    return raw.take(10)
  }

  fun renderDigitalIdCardBitmap(user: User, verificationUrl: String): Bitmap {
    val width = 1080
    val height = 1480
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(0xFFF6F7FB.toInt())

    val cardRect = RectF(48f, 48f, (width - 48).toFloat(), (height - 48).toFloat())
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
    canvas.drawRoundRect(cardRect, 40f, 40f, cardPaint)

    // Header band
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2D112B.toInt() }
    canvas.drawRoundRect(RectF(48f, 48f, (width - 48).toFloat(), 360f), 40f, 40f, headerPaint)
    canvas.drawRect(RectF(48f, 300f, (width - 48).toFloat(), 360f), headerPaint)

    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFF5C451.toInt()
      textSize = 30f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("WORKVAYA OFFICIAL DIGITAL ID", 96f, 120f, brandPaint)

    val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = AndroidColor.WHITE
      textSize = 52f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(user.name.ifBlank { "WorkVaya Member" }.take(28), 96f, 200f, namePaint)

    val idPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFF5C451.toInt()
      textSize = 34f
      typeface = Typeface.MONOSPACE
    }
    canvas.drawText(user.workVayaId, 96f, 258f, idPaint)

    val rolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFE5E7EB.toInt()
      textSize = 28f
    }
    canvas.drawText("Role: ${user.activeWorkspace.displayName}", 96f, 315f, rolePaint)

    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFF1F2937.toInt()
      textSize = 30f
    }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFF6B7280.toInt()
      textSize = 26f
    }

    var y = 440f
    val statusLabel = when {
      user.isSuspended -> "Suspended"
      user.isAccountActive() -> "Active"
      else -> "Inactive"
    }
    canvas.drawText("Account Status: $statusLabel", 96f, y, bodyPaint)
    y += 52f

    val joined = formatMemberSinceIst(user.joinedAt).ifBlank { "2026" }
    canvas.drawText("Member Since: $joined", 96f, y, mutedPaint)

    // QR Code centered
    val qr = generateQrBitmap(verificationUrl, sizePx = 560)
    if (qr != null) {
      val qrLeft = (width - qr.width) / 2f
      canvas.drawBitmap(qr, qrLeft, 600f, null)
      qr.recycle()
    }

    return bmp
  }

  fun saveCardPngToCache(context: Context, user: User, verificationUrl: String): Result<Uri> = runCatching {
    val bmp = renderDigitalIdCardBitmap(user, verificationUrl)
    val dir = File(context.cacheDir, "digital_id_exports").apply { mkdirs() }
    val safeId = user.workVayaId.replace(Regex("[^A-Za-z0-9_-]"), "_")
    val file = File(dir, "WorkVaya_ID_${safeId}.png")
    FileOutputStream(file).use { out ->
      bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    bmp.recycle()
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  }

  fun downloadCardPng(context: Context, user: User, verificationUrl: String): Result<String> = runCatching {
    val bmp = renderDigitalIdCardBitmap(user, verificationUrl)
    val safeId = user.workVayaId.replace(Regex("[^A-Za-z0-9_-]"), "_")
    val fileName = "WorkVaya_ID_${safeId}.png"
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, fileName)
          put(MediaStore.Downloads.MIME_TYPE, "image/png")
          put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
          ?: error("Unable to create Downloads entry.")
        context.contentResolver.openOutputStream(uri)?.use { out ->
          bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: error("Unable to write PNG file.")
        "Saved to Downloads/$fileName"
      } else {
        val dir = File(context.filesDir, "digital_id_exports").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        "Saved to ${file.absolutePath}"
      }
    } finally {
      bmp.recycle()
    }
  }

  fun shareDigitalId(context: Context, user: User, verificationUrl: String) {
    val uriResult = saveCardPngToCache(context, user, verificationUrl)
    val intent = Intent(Intent.ACTION_SEND).apply {
      if (uriResult.isSuccess) {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uriResult.getOrNull())
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      } else {
        type = "text/plain"
      }
      putExtra(Intent.EXTRA_SUBJECT, "WORKVAYA Digital ID — ${user.workVayaId}")
      putExtra(
        Intent.EXTRA_TEXT,
        "Verify ${user.name}'s WorkVaya Digital ID (${user.workVayaId}): $verificationUrl"
      )
    }
    context.startActivity(Intent.createChooser(intent, "Share WorkVaya Digital ID"))
  }
}
