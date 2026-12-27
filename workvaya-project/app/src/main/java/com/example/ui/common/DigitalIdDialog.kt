package com.example.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.data.model.User
import com.example.data.model.WorkspaceMode
import com.example.data.repository.WorkvayaRepository
import com.example.ui.theme.WorkvayaGoldBright
import com.example.ui.theme.WorkvayaHeaderGradient
import kotlinx.coroutines.launch

@Composable
fun DigitalIdDialog(
  user: User?,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val activeUser = user ?: return
  val idCode = activeUser.workVayaId

  var statusMessage by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }

  LaunchedEffect(activeUser.id) {
    WorkvayaRepository.refreshDigitalId()
  }

  val base = BuildConfig.WORKVAYA_API_BASE_URL.trimEnd('/')
  val verificationUrl = remember(activeUser.publicVerifyUrl, activeUser.publicVerifyToken, base) {
    when {
      activeUser.publicVerifyUrl.isNotBlank() -> activeUser.publicVerifyUrl
      activeUser.publicVerifyToken.isNotBlank() && base.isNotBlank() -> "$base/verify/${activeUser.publicVerifyToken}"
      else -> ""
    }
  }

  val qrBitmap = remember(verificationUrl, activeUser.publicVerifyRevoked) {
    if (verificationUrl.isNotBlank() && !activeUser.publicVerifyRevoked) {
      QrCodeGenerator.generateQrBitmap(verificationUrl, sizePx = 512)
    } else null
  }
  if (qrBitmap == null || !idCode.startsWith("WVY-") || activeUser.publicVerifyToken.isBlank()) {
    onDismiss()
    return
  }

  val isWorker = activeUser.activeWorkspace == WorkspaceMode.WORKER_PROVIDER ||
    activeUser.activeWorkspace == WorkspaceMode.BOTH

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 8.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(WorkvayaHeaderGradient)
            .padding(20.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = WorkvayaGoldBright, modifier = Modifier.size(22.dp))
                Text("WORKVAYA DIGITAL ID", style = MaterialTheme.typography.labelLarge, color = Color.White)
              }
              IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              WorkvayaAvatar(
                userId = activeUser.id,
                displayName = activeUser.name.ifBlank { "WorkVaya Member" },
                size = 58.dp,
                onGradientSurface = true,
                editable = false
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(activeUser.name.ifBlank { "WorkVaya Member" }, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(idCode, style = MaterialTheme.typography.labelMedium, color = WorkvayaGoldBright, fontWeight = FontWeight.Bold)
                Text(
                  "Role: ${activeUser.activeWorkspace.displayName}",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.85f)
                )
              }
            }
          }
        }

        Column(
          modifier = Modifier.padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            tonalElevation = 2.dp,
            modifier = Modifier.size(216.dp)
          ) {
            Box(modifier = Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
              Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "Scannable WorkVaya Digital ID QR Code",
                modifier = Modifier.fillMaxSize()
              )
            }
          }

          val accountStatusText = when {
            activeUser.isSuspended -> "Suspended"
            activeUser.isAccountActive() -> "Active"
            else -> "Inactive"
          }
          Text(
            "Account Status: $accountStatusText",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
          )

          val memberSinceText = QrCodeGenerator.formatMemberSinceIst(activeUser.joinedAt)
          if (memberSinceText.isNotBlank()) {
            Text(
              "Member Since: $memberSinceText",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          if (statusMessage.isNotBlank()) {
            Text(statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = {
                if (verificationUrl.isBlank()) {
                  statusMessage = "Verification URL unavailable offline."
                } else {
                  val res = QrCodeGenerator.downloadCardPng(context, activeUser, verificationUrl)
                  statusMessage = res.getOrElse { it.message ?: "Download failed." }
                }
              },
              modifier = Modifier.weight(1f).height(46.dp),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Download PNG")
            }
            OutlinedButton(
              onClick = {
                if (verificationUrl.isBlank()) {
                  statusMessage = "Verification URL unavailable offline."
                } else {
                  QrCodeGenerator.shareDigitalId(context, activeUser, verificationUrl)
                }
              },
              modifier = Modifier.weight(1f).height(46.dp),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Share")
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
              enabled = !busy,
              onClick = {
                busy = true
                scope.launch {
                  val res = WorkvayaRepository.regenerateDigitalIdToken()
                  busy = false
                  statusMessage = if (res.isSuccess) "New QR token generated." else (res.exceptionOrNull()?.message ?: "Could not regenerate.")
                }
              },
              modifier = Modifier.weight(1f)
            ) { Text("Regenerate QR") }
            Button(
              onClick = onDismiss,
              modifier = Modifier.weight(1f).height(46.dp),
              shape = RoundedCornerShape(12.dp)
            ) { Text("Close", fontWeight = FontWeight.Bold) }
          }
        }
      }
    }
  }
}
