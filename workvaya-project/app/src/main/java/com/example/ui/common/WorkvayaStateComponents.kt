package com.example.ui.common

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ApplicationStage
import com.example.data.model.BookingStatus
import com.example.ui.theme.WorkvayaWarning

/**
 * Reusable WORKVAYA 2.0 Document 02 Section 1.3 UI components:
 * RatingBadge, PriceText, BookingTimeline, ApplicationTimeline, EmptyStateView, ErrorStateView, LoadingStateView.
 */
@Composable
fun RatingBadge(rating: Double, count: Int? = null, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp)
  ) {
    Icon(
      imageVector = Icons.Filled.Star,
      contentDescription = "Rating",
      tint = WorkvayaWarning,
      modifier = Modifier.size(14.dp)
    )
    Text(
      text = if (count != null) String.format("%.1f (%d)", rating, count) else String.format("%.1f", rating),
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
}

@Composable
fun PriceText(amount: Double, unit: String? = null, modifier: Modifier = Modifier) {
  Text(
    text = if (unit.isNullOrBlank()) "₹${String.format("%.0f", amount)}" else "₹${String.format("%.0f", amount)} / $unit",
    style = MaterialTheme.typography.titleSmall,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
    modifier = modifier
  )
}

@Composable
fun BookingTimeline(status: BookingStatus, modifier: Modifier = Modifier) {
  val steps = listOf(
    "Booked" to listOf(BookingStatus.REQUESTED, BookingStatus.SCHEDULED),
    "Accepted" to listOf(BookingStatus.ACCEPTED),
    "Arriving" to listOf(BookingStatus.PROVIDER_ARRIVING),
    "Working" to listOf(BookingStatus.IN_PROGRESS),
    "Done" to listOf(BookingStatus.COMPLETED, BookingStatus.REVIEWED)
  )

  val activeIndex = when (status) {
    BookingStatus.REQUESTED, BookingStatus.SCHEDULED -> 0
    BookingStatus.ACCEPTED -> 1
    BookingStatus.PROVIDER_ARRIVING -> 2
    BookingStatus.IN_PROGRESS -> 3
    BookingStatus.COMPLETED, BookingStatus.REVIEWED -> 4
    BookingStatus.CANCELLED, BookingStatus.REFUNDED -> -1
  }

  if (status == BookingStatus.CANCELLED || status == BookingStatus.REFUNDED) {
    StatusPill(
      text = if (status == BookingStatus.REFUNDED) "Refunded" else "Cancelled",
      containerColor = MaterialTheme.colorScheme.errorContainer,
      contentColor = MaterialTheme.colorScheme.onErrorContainer,
      icon = Icons.Filled.Cancel
    )
    return
  }

  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    steps.forEachIndexed { idx, (label, _) ->
      val reached = idx <= activeIndex
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.weight(1f)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .height(2.dp)
              .background(
                when {
                  idx == 0 -> Color.Transparent
                  idx <= activeIndex -> MaterialTheme.colorScheme.primary
                  else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                }
              )
          )
          Box(
            modifier = Modifier
              .size(if (idx == activeIndex) 12.dp else 9.dp)
              .clip(CircleShape)
              .background(
                if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
              )
          )
          Box(
            modifier = Modifier
              .weight(1f)
              .height(2.dp)
              .background(
                when {
                  idx == steps.lastIndex -> Color.Transparent
                  idx < activeIndex -> MaterialTheme.colorScheme.primary
                  else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                }
              )
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = if (idx == activeIndex) FontWeight.Bold else FontWeight.Normal,
          color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1
        )
      }
    }
  }
}

@Composable
fun ApplicationTimeline(stage: ApplicationStage, modifier: Modifier = Modifier) {
  val customerStage = stage.toCustomerStage()
  val steps = listOf(
    com.example.data.model.SimplifiedApplicationStage.APPLIED,
    com.example.data.model.SimplifiedApplicationStage.SHORTLISTED,
    com.example.data.model.SimplifiedApplicationStage.INTERVIEW,
    com.example.data.model.SimplifiedApplicationStage.SELECTED
  )
  val currentIdx = steps.indexOf(customerStage).coerceAtLeast(0)
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      steps.forEachIndexed { idx, step ->
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(
                if (idx <= currentIdx) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
              )
          )
          Text(
            text = step.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (idx == currentIdx) FontWeight.Bold else FontWeight.Normal,
            color = if (idx <= currentIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
          )
        }
      }
    }
  }
}

@Composable
fun EmptyStateView(
  icon: ImageVector,
  title: String,
  message: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  WorkvayaCard(modifier = modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .size(52.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
      }
      Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
      Text(
        message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
      )
      if (actionLabel != null && onAction != null) {
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedButton(onClick = onAction, modifier = Modifier.height(48.dp), shape = RoundedCornerShape(12.dp)) {
          Text(actionLabel)
        }
      }
    }
  }
}

@Composable
fun ErrorStateView(
  message: String,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier
) {
  EmptyStateView(
    icon = Icons.Filled.ErrorOutline,
    title = "Something went wrong",
    message = message,
    actionLabel = "Retry",
    onAction = onRetry,
    modifier = modifier
  )
}

@Composable
fun LoadingStateView(label: String = "Loading...", modifier: Modifier = Modifier) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
