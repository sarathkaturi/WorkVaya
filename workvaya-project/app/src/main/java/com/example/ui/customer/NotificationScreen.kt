package com.example.ui.customer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.repository.WorkvayaRepository
import com.example.ui.common.EmptyStateView
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.example.ui.theme.WorkvayaAmber
import com.example.ui.theme.WorkvayaAmberSoft
import com.example.ui.theme.WorkvayaHeaderGradient
import com.example.ui.theme.WorkvayaPurple
import com.example.ui.theme.WorkvayaPurpleSoft
import com.example.ui.theme.WorkvayaRed
import com.example.ui.theme.WorkvayaRedSoft

private enum class NotificationFilter(val key: String, val label: String) {
  ALL("all", "All"),
  UNREAD("unread", "Unread"),
  ORDERS("orders", "Order Updates"),
  SERVICE_ALERTS("service_alerts", "Service Alerts"),
  RECEIPTS("receipts", "Payment Receipts")
}

private enum class NotificationCategory(
  val label: String,
  val containerColor: Color,
  val contentColor: Color
) {
  ORDER_UPDATE("Order Update", WorkvayaRedSoft, WorkvayaRed),
  SERVICE_ALERT("Service Alert", WorkvayaPurpleSoft, WorkvayaPurple),
  PAYMENT_RECEIPT("Payment Receipt", WorkvayaAmberSoft, WorkvayaAmber)
}

private fun AppNotification.category(): NotificationCategory = when (type.uppercase()) {
  "ORDER", "BOOKING" -> NotificationCategory.ORDER_UPDATE
  "PAYMENT" -> NotificationCategory.PAYMENT_RECEIPT
  else -> NotificationCategory.SERVICE_ALERT
}

private fun AppNotification.icon(): ImageVector = when (type.uppercase()) {
  "ORDER" -> Icons.Filled.LocalShipping
  "BOOKING" -> Icons.Filled.EventAvailable
  "PAYMENT" -> Icons.Filled.ReceiptLong
  "SERVICE" -> Icons.Filled.Handyman
  "JOB" -> Icons.Filled.Work
  "SECURITY" -> Icons.Filled.Security
  "VERIFICATION" -> Icons.Filled.VerifiedUser
  else -> Icons.Filled.NotificationsNone
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationScreen(
  onBack: () -> Unit,
  onOpenOrders: (() -> Unit)? = null
) {
  BackHandler(onBack = onBack)

  val notifications by WorkvayaRepository.notifications.collectAsState()
  var activeFilter by remember { mutableStateOf(NotificationFilter.ALL) }
  var selectedNotificationId by remember { mutableStateOf<String?>(null) }

  val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
  val orderCount = remember(notifications) {
    notifications.count { it.category() == NotificationCategory.ORDER_UPDATE }
  }
  val serviceAlertCount = remember(notifications) {
    notifications.count { it.category() == NotificationCategory.SERVICE_ALERT }
  }
  val receiptCount = remember(notifications) {
    notifications.count { it.category() == NotificationCategory.PAYMENT_RECEIPT }
  }

  val filteredNotifications = remember(notifications, activeFilter) {
    when (activeFilter) {
      NotificationFilter.ALL -> notifications
      NotificationFilter.UNREAD -> notifications.filter { !it.isRead }
      NotificationFilter.ORDERS -> notifications.filter {
        it.category() == NotificationCategory.ORDER_UPDATE
      }
      NotificationFilter.SERVICE_ALERTS -> notifications.filter {
        it.category() == NotificationCategory.SERVICE_ALERT
      }
      NotificationFilter.RECEIPTS -> notifications.filter {
        it.category() == NotificationCategory.PAYMENT_RECEIPT
      }
    }
  }

  val groupedNotifications = remember(filteredNotifications) {
    val groupOrder = listOf("Today", "Yesterday", "Earlier")
    filteredNotifications
      .groupBy { it.groupLabel.ifBlank { "Earlier" } }
      .toList()
      .sortedBy { (group, _) ->
        val idx = groupOrder.indexOf(group)
        if (idx == -1) groupOrder.size else idx
      }
  }

  val selectedNotification = selectedNotificationId?.let { id ->
    notifications.find { it.id == id }
  }

  if (selectedNotification != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { selectedNotificationId = null },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
      NotificationDetailSheetContent(
        notification = selectedNotification,
        onToggleRead = {
          WorkvayaRepository.toggleNotificationRead(selectedNotification.id)
        },
        onDelete = {
          WorkvayaRepository.deleteNotification(selectedNotification.id)
          selectedNotificationId = null
        },
        onOpenOrders = if (
          onOpenOrders != null &&
          selectedNotification.category() != NotificationCategory.SERVICE_ALERT
        ) {
          {
            selectedNotificationId = null
            onOpenOrders()
          }
        } else null,
        onClose = { selectedNotificationId = null }
      )
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    // Cohesive Red-to-Burgundy Gradient Header
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
        .background(WorkvayaHeaderGradient)
        .statusBarsPadding()
        .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 18.dp)
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("notif_back_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = Color.White
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                text = "Notifications",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              if (unreadCount > 0) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = Color.White.copy(alpha = 0.22f)
                ) {
                  Text(
                    text = "$unreadCount new",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                  )
                }
              }
            }
            Text(
              text = "Order updates, service alerts & payment receipts",
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.86f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          TextButton(
            onClick = { WorkvayaRepository.markAllNotificationsRead() },
            enabled = unreadCount > 0,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("notif_mark_all_read")
          ) {
            Icon(
              imageVector = Icons.Filled.DoneAll,
              contentDescription = null,
              tint = if (unreadCount > 0) Color.White else Color.White.copy(alpha = 0.45f),
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Read all",
              color = if (unreadCount > 0) Color.White else Color.White.copy(alpha = 0.45f),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold
            )
          }
        }

        // Interactive Summary Strip
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          NotificationSummaryTile(
            label = "Orders",
            count = orderCount,
            icon = Icons.Filled.LocalShipping,
            selected = activeFilter == NotificationFilter.ORDERS,
            onClick = {
              activeFilter = if (activeFilter == NotificationFilter.ORDERS) {
                NotificationFilter.ALL
              } else {
                NotificationFilter.ORDERS
              }
            },
            modifier = Modifier.weight(1f)
          )
          NotificationSummaryTile(
            label = "Service Alerts",
            count = serviceAlertCount,
            icon = Icons.Filled.Handyman,
            selected = activeFilter == NotificationFilter.SERVICE_ALERTS,
            onClick = {
              activeFilter = if (activeFilter == NotificationFilter.SERVICE_ALERTS) {
                NotificationFilter.ALL
              } else {
                NotificationFilter.SERVICE_ALERTS
              }
            },
            modifier = Modifier.weight(1f)
          )
          NotificationSummaryTile(
            label = "Receipts",
            count = receiptCount,
            icon = Icons.Filled.ReceiptLong,
            selected = activeFilter == NotificationFilter.RECEIPTS,
            onClick = {
              activeFilter = if (activeFilter == NotificationFilter.RECEIPTS) {
                NotificationFilter.ALL
              } else {
                NotificationFilter.RECEIPTS
              }
            },
            modifier = Modifier.weight(1f)
          )
        }
      }
    }

    // Main Content Area (constrained width on large screens)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
      contentAlignment = Alignment.TopCenter
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 680.dp)
      ) {
        // Filter Chips
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(NotificationFilter.entries) { filter ->
            val labelText = when (filter) {
              NotificationFilter.UNREAD -> "Unread ($unreadCount)"
              else -> filter.label
            }
            FilterChip(
              selected = activeFilter == filter,
              onClick = { activeFilter = filter },
              label = {
                Text(
                  text = labelText,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = if (activeFilter == filter) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1
                )
              },
              shape = RoundedCornerShape(999.dp),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
              ),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("notif_filter_${filter.key}")
            )
          }
        }

        if (filteredNotifications.isEmpty()) {
          val emptyTitle = when (activeFilter) {
            NotificationFilter.UNREAD -> "All caught up!"
            NotificationFilter.ORDERS -> "No order updates"
            NotificationFilter.SERVICE_ALERTS -> "No service alerts"
            NotificationFilter.RECEIPTS -> "No payment receipts"
            NotificationFilter.ALL -> "No notifications yet"
          }
          val emptyMessage = when (activeFilter) {
            NotificationFilter.UNREAD -> "Every notification has been read. Check back anytime for new updates."
            else -> "New order updates, service alerts, and GST payment receipts will appear here."
          }
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.TopCenter
          ) {
            EmptyStateView(
              icon = Icons.Filled.NotificationsNone,
              title = emptyTitle,
              message = emptyMessage,
              actionLabel = if (activeFilter != NotificationFilter.ALL) "Show All Notifications" else null,
              onAction = if (activeFilter != NotificationFilter.ALL) {
                { activeFilter = NotificationFilter.ALL }
              } else null
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            groupedNotifications.forEach { (groupName, groupItems) ->
              item(key = "header_$groupName") {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = groupName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = "${groupItems.size} ${if (groupItems.size == 1) "item" else "items"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }

              items(items = groupItems, key = { it.id }) { notification ->
                NotificationHistoryCard(
                  notification = notification,
                  onClick = {
                    WorkvayaRepository.markNotificationRead(notification.id)
                    selectedNotificationId = notification.id
                  }
                )
              }
            }

            item {
              Spacer(modifier = Modifier.navigationBarsPadding())
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NotificationSummaryTile(
  label: String,
  count: Int,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (selected) Color.White else Color.White.copy(alpha = 0.14f),
    border = if (selected) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(16.dp))
      .clickable(role = Role.Button, onClick = onClick)
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (selected) WorkvayaRed else Color.White,
          modifier = Modifier.size(16.dp)
        )
        Text(
          text = "$count",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
          color = if (selected) WorkvayaRed else Color.White
        )
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.9f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun NotificationHistoryCard(
  notification: AppNotification,
  onClick: () -> Unit
) {
  val category = notification.category()
  val isUnread = !notification.isRead
  val cardColor = if (isUnread) {
    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
  } else {
    MaterialTheme.colorScheme.surface
  }

  WorkvayaCard(
    containerColor = cardColor,
    modifier = Modifier
      .fillMaxWidth()
      .animateContentSize()
      .clip(RoundedCornerShape(22.dp))
      .clickable(role = Role.Button, onClick = onClick)
      .testTag("notif_item_${notification.id}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Category Icon Container
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(CircleShape)
          .background(category.containerColor),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = notification.icon(),
          contentDescription = category.label,
          tint = category.contentColor,
          modifier = Modifier.size(22.dp)
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (isUnread) {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
            )
          }
          Text(
            text = notification.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          Text(
            text = notification.timestamp,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
          )
        }

        Text(
          text = notification.body,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )

        // Metadata Pills Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (!notification.statusLabel.isNullOrBlank()) {
            StatusPill(
              text = notification.statusLabel,
              containerColor = category.containerColor,
              contentColor = category.contentColor
            )
          } else {
            StatusPill(
              text = category.label,
              containerColor = category.containerColor,
              contentColor = category.contentColor
            )
          }

          if (!notification.referenceId.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
              Text(
                text = notification.referenceId,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }

          Spacer(modifier = Modifier.weight(1f))

          if (!notification.amountLabel.isNullOrBlank()) {
            Text(
              text = notification.amountLabel,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.primary
            )
          } else {
            Icon(
              imageVector = Icons.Filled.ChevronRight,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.outline,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun NotificationDetailSheetContent(
  notification: AppNotification,
  onToggleRead: () -> Unit,
  onDelete: () -> Unit,
  onOpenOrders: (() -> Unit)?,
  onClose: () -> Unit
) {
  val category = notification.category()
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .padding(bottom = 24.dp)
      .navigationBarsPadding(),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(category.containerColor),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = notification.icon(),
          contentDescription = category.label,
          tint = category.contentColor,
          modifier = Modifier.size(24.dp)
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        StatusPill(
          text = category.label,
          containerColor = category.containerColor,
          contentColor = category.contentColor
        )
        Text(
          text = notification.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }
    }

    if (!notification.amountLabel.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = WorkvayaAmberSoft.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, WorkvayaAmber.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text(
              text = "Receipt Amount",
              style = MaterialTheme.typography.labelSmall,
              color = WorkvayaAmber
            )
            Text(
              text = notification.statusLabel ?: "Paid",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Text(
            text = notification.amountLabel,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = WorkvayaAmber
          )
        }
      }
    }

    Text(
      text = notification.body,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      DetailMetaRow(label = "Time", value = "${notification.groupLabel} • ${notification.timestamp}")
      if (!notification.referenceId.isNullOrBlank()) {
        DetailMetaRow(label = "Reference ID", value = notification.referenceId)
      }
      if (!notification.statusLabel.isNullOrBlank()) {
        DetailMetaRow(label = "Status", value = notification.statusLabel)
      }
      DetailMetaRow(label = "Delivered via", value = notification.channelLabel)
      DetailMetaRow(label = "Read status", value = if (notification.isRead) "Read" else "Unread")
    }

    if (onOpenOrders != null) {
      Button(
        onClick = onOpenOrders,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("notif_detail_open_orders")
      ) {
        Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("View Orders & Receipts")
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      OutlinedButton(
        onClick = onToggleRead,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("notif_detail_toggle_read")
      ) {
        Icon(
          imageVector = if (notification.isRead) Icons.Filled.MarkEmailUnread else Icons.Filled.MarkEmailRead,
          contentDescription = null,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(if (notification.isRead) "Mark unread" else "Mark read", maxLines = 1)
      }
      OutlinedButton(
        onClick = onDelete,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .height(48.dp)
          .testTag("notif_detail_delete")
      ) {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = "Delete notification",
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(18.dp)
        )
      }
    }

    TextButton(
      onClick = onClose,
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
    ) {
      Text("Close")
    }
  }
}

@Composable
private fun DetailMetaRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
}
