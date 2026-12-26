package com.example.ui.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.media.MediaPurpose
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.EmptyStateView
import com.example.ui.common.ReportDialog
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.example.ui.common.WorkvayaMediaPicker
import java.io.File

@Composable
fun ChatsScreen(
  viewModel: AuthViewModel,
  onOpenNotificationHistory: (() -> Unit)? = null
) {
  val user by viewModel.currentUser.collectAsState()
  val activeUser = user ?: return
  val conversations by WorkvayaRepository.conversations.collectAsState()
  val notifications by WorkvayaRepository.notifications.collectAsState()

  var tab by remember { mutableIntStateOf(0) } // 0 = Messages, 1 = Notifications
  var selectedConvId by remember { mutableStateOf<String?>(null) }
  var messageInput by remember { mutableStateOf("") }
  var showReportFor by remember { mutableStateOf<String?>(null) }
  var showChatMediaDialog by remember { mutableStateOf(false) }
  var pendingChatMediaPaths by remember { mutableStateOf<List<String>>(emptyList()) }

  val selectedConv = conversations.find { it.id == selectedConvId }

  if (selectedConv != null) {
    BackHandler { selectedConvId = null }
  }

  showReportFor?.let { peer ->
    ReportDialog(
      targetTitle = "Chat with $peer",
      onSubmit = { reason ->
        WorkvayaRepository.submitReport("USER", peer.hashCode().toString(), peer, reason)
      },
      onDismiss = { showReportFor = null }
    )
  }

  if (showChatMediaDialog && selectedConv != null) {
    androidx.compose.ui.window.Dialog(onDismissRequest = { showChatMediaDialog = false }) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Share Photos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          WorkvayaMediaPicker(
            ownerUserId = activeUser.id,
            entityRef = "chat:${selectedConv.id}:${pendingChatMediaPaths.size}",
            purpose = MediaPurpose.CHAT_ATTACHMENT,
            title = "Take or Choose Photos",
            subtitle = "Attach up to 4 photos.",
            maxPhotos = 4,
            allowMultiple = true,
            onAttachmentsChanged = { list ->
              pendingChatMediaPaths = list.map { it.localPath }
            }
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showChatMediaDialog = false }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
            Button(
              enabled = pendingChatMediaPaths.isNotEmpty(),
              onClick = {
                val paths = pendingChatMediaPaths
                WorkvayaRepository.sendMessage(
                  conversationId = selectedConv.id,
                  text = messageInput.ifBlank { if (paths.size > 1) "Shared ${paths.size} photos" else "Shared photo" },
                  attachmentType = "IMAGE",
                  attachmentPaths = paths
                )
                messageInput = ""
                pendingChatMediaPaths = emptyList()
                showChatMediaDialog = false
              },
              modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Send (${pendingChatMediaPaths.size})") }
          }
        }
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
      if (selectedConv == null) {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shadowElevation = 2.dp,
          shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .statusBarsPadding()
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Text("Chats", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              SegmentedButton(
                selected = tab == 0,
                onClick = { tab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2)
              ) { Text("Messages (${conversations.size})") }
              SegmentedButton(
                selected = tab == 1,
                onClick = { tab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2)
              ) { Text("Notifications (${notifications.count { !it.isRead }})") }
            }
          }
        }

        if (tab == 0) {
          if (conversations.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp)) {
              EmptyStateView(
                icon = Icons.Filled.ChatBubbleOutline,
                title = "No messages yet.",
                message = "Messages with employers and service providers will appear here once you apply or book."
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxWidth().weight(1f),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              items(conversations, key = { it.id }) { conv ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth().clickable { selectedConvId = conv.id }) {
                  Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                  ) {
                    Box(modifier = Modifier.size(46.dp)) {
                      Box(
                        modifier = Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                      ) {
                        Text(conv.peerName.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                      }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(conv.peerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(conv.lastTimestamp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                      Text(conv.contextTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                      Text(conv.lastMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (conv.unreadCount > 0) {
                      Badge { Text("${conv.unreadCount}") }
                    }
                  }
                }
              }
            }
          }
        } else {
          Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (onOpenNotificationHistory != null) {
                TextButton(onClick = onOpenNotificationHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                  Text("View full history")
                }
              } else {
                Spacer(modifier = Modifier.width(1.dp))
              }
              TextButton(
                onClick = { WorkvayaRepository.markAllNotificationsRead() },
                enabled = notifications.any { !it.isRead },
                modifier = Modifier.heightIn(min = 48.dp)
              ) {
                Text("Mark all read")
              }
            }

            if (notifications.isEmpty()) {
              Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                EmptyStateView(
                  icon = Icons.Filled.NotificationsNone,
                  title = "No notifications yet",
                  message = "Order updates, booking alerts, and payment receipts will show up here."
                )
              }
            } else {
              LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                items(notifications, key = { it.id }) { n ->
                  WorkvayaCard(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(20.dp))
                      .clickable {
                        WorkvayaRepository.markNotificationRead(n.id)
                        onOpenNotificationHistory?.invoke()
                      },
                    containerColor = if (n.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                  ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                      Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                      ) {
                        Icon(
                          when (n.type.uppercase()) {
                            "ORDER" -> Icons.Filled.LocalShipping
                            "SERVICE" -> Icons.Filled.Handyman
                            "JOB" -> Icons.Filled.Work
                            "BOOKING" -> Icons.Filled.EventAvailable
                            "PAYMENT" -> Icons.Filled.ReceiptLong
                            "SECURITY" -> Icons.Filled.Security
                            else -> Icons.Filled.Notifications
                          },
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(18.dp)
                        )
                      }
                      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                          Text(n.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                          Text(n.timestamp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      } else {
        // Conversation Thread
        Surface(tonalElevation = 2.dp, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            IconButton(onClick = { selectedConvId = null }) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(selectedConv.peerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(selectedConv.peerRole, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = { WorkvayaRepository.toggleBlockConversation(selectedConv.id) }) {
              Icon(
                Icons.Filled.Block,
                contentDescription = "Block user",
                tint = if (selectedConv.isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            IconButton(onClick = { showReportFor = selectedConv.peerName }) {
              Icon(Icons.Filled.Flag, contentDescription = "Report user", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }

        if (selectedConv.isBlocked) {
          Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
            Text("User blocked. Unblock to resume messaging.", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
          }
        }

        LazyColumn(
          modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(selectedConv.messages) { msg ->
            val isMe = msg.senderName == "You"
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start) {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                tonalElevation = if (isMe) 0.dp else 1.dp,
                modifier = Modifier.widthIn(max = 280.dp)
              ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                  if (msg.attachmentPaths.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                      items(msg.attachmentPaths) { path ->
                        AsyncImage(
                          model = File(path),
                          contentDescription = "Chat image attachment",
                          contentScale = ContentScale.Crop,
                          modifier = Modifier.size(110.dp).clip(RoundedCornerShape(10.dp))
                        )
                      }
                    }
                  } else if (msg.attachmentType != null) {
                    StatusPill(msg.attachmentType, containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(modifier = Modifier.height(4.dp))
                  }
                  Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    "${msg.timestamp}${if (isMe) " ✓✓" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMe) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          }
        }

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            IconButton(
              enabled = !selectedConv.isBlocked,
              onClick = { showChatMediaDialog = true }
            ) { Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Attach photos") }
            OutlinedTextField(
              value = messageInput,
              onValueChange = { messageInput = it },
              enabled = !selectedConv.isBlocked,
              placeholder = { Text("Write a message...") },
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(24.dp),
              singleLine = true
            )
            IconButton(
              enabled = !selectedConv.isBlocked,
              onClick = {
                if (messageInput.isNotBlank()) {
                  WorkvayaRepository.sendMessage(selectedConv.id, messageInput)
                  messageInput = ""
                }
              }
            ) {
              Icon(Icons.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
    }
  }
}
