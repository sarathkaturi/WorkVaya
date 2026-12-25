package com.example.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.User
import com.example.data.model.VerificationStatus
import com.example.ui.theme.WorkvayaGoldBright
import com.example.ui.theme.WorkvayaNavy
import com.example.ui.theme.WorkvayaNavyElevated

@Composable
fun DigitalIdDialog(
  user: User?,
  onDismiss: () -> Unit
) {
  val idCode = user?.workVayaId ?: "WVY-IN-2026-0001"
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 8.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(com.example.ui.theme.WorkvayaHeaderGradient)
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
                userId = user?.id ?: "u_1",
                displayName = user?.name ?: "Verified Member",
                size = 54.dp,
                onGradientSurface = true,
                editable = false
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(user?.name ?: "Verified Member", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(idCode, style = MaterialTheme.typography.labelMedium, color = WorkvayaGoldBright)
                Text(
                  user?.headline ?: "Unified WorkVaya Account",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.78f)
                )
              }
            }
          }
        }

        Column(
          modifier = Modifier.padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            tonalElevation = 2.dp,
            modifier = Modifier.size(176.dp)
          ) {
            Box(modifier = Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
              DeterministicQrMatrix(seed = idCode, modifier = Modifier.fillMaxSize())
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (user?.idVerificationStatus == VerificationStatus.VERIFIED) {
              VerifiedBadge("ID Verified")
            } else {
              StatusPill(text = "Verification: ${user?.idVerificationStatus?.label ?: "Pending"}")
            }
            StatusPill(text = "${user?.roles?.size ?: 1} Roles Linked")
          }

          Text(
            "Privacy-safe professional QR identity. Sensitive government ID numbers are never exposed publicly.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
              onClick = onDismiss,
              modifier = Modifier.weight(1f).height(48.dp),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Share")
            }
            Button(
              onClick = onDismiss,
              modifier = Modifier.weight(1f).height(48.dp),
              shape = RoundedCornerShape(12.dp)
            ) {
              Text("Done", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DeterministicQrMatrix(seed: String, modifier: Modifier = Modifier) {
  val hashSeed = seed.hashCode()
  Canvas(modifier = modifier) {
    val grid = 15
    val cellW = size.width / grid
    val cellH = size.height / grid
    val dark = Color(0xFF35132F)

    fun drawFinder(startX: Int, startY: Int) {
      for (dx in 0..4) {
        for (dy in 0..4) {
          val isBorder = dx == 0 || dx == 4 || dy == 0 || dy == 4
          val isCenter = dx == 2 && dy == 2
          if (isBorder || isCenter) {
            drawRect(
              color = dark,
              topLeft = Offset((startX + dx) * cellW, (startY + dy) * cellH),
              size = Size(cellW * 0.92f, cellH * 0.92f)
            )
          }
        }
      }
    }

    drawFinder(0, 0)
    drawFinder(grid - 5, 0)
    drawFinder(0, grid - 5)

    for (x in 0 until grid) {
      for (y in 0 until grid) {
        val inFinder = (x < 6 && y < 6) || (x >= grid - 6 && y < 6) || (x < 6 && y >= grid - 6)
        if (!inFinder) {
          val bit = ((hashSeed xor (x * 73 + y * 131)) and 3)
          if (bit == 0 || bit == 2) {
            drawRect(
              color = dark,
              topLeft = Offset(x * cellW, y * cellH),
              size = Size(cellW * 0.88f, cellH * 0.88f)
            )
          }
        }
      }
    }
  }
}
