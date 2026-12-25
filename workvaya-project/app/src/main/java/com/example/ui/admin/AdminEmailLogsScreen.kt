package com.example.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard

@Composable
fun AdminEmailLogsScreen(viewModel: AuthViewModel) {
  val emailLogs by WorkvayaRepository.emailLogs.collectAsState()
  val tickets by WorkvayaRepository.supportTickets.collectAsState()
  var tab by remember { mutableIntStateOf(0) } // 0 = Email Engine, 1 = Support Tickets

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Spacer(modifier = Modifier.height(6.dp))
    Text("Email Engine & Support", style = MaterialTheme.typography.headlineMedium)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      SegmentedButton(selected = tab == 0, onClick = { tab = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
        Text("Email Logs (${emailLogs.size})")
      }
      SegmentedButton(selected = tab == 1, onClick = { tab = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
        Text("Tickets (${tickets.size})")
      }
    }

    if (tab == 0) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusPill("Delivered: ${emailLogs.count { it.status == "DELIVERED" }}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        StatusPill("Sent: ${emailLogs.count { it.status == "SENT" }}")
        StatusPill("Failed: ${emailLogs.count { it.status == "FAILED" }}", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
      }
      LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        items(emailLogs) { log ->
          WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(log.eventType, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                StatusPill(
                  log.status,
                  if (log.status == "FAILED") MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                  if (log.status == "FAILED") MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                )
              }
              Text(log.subject, style = MaterialTheme.typography.titleSmall)
              Text("To: ${log.recipient} • ${log.timestamp}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (log.status == "FAILED") {
                OutlinedButton(
                  onClick = { WorkvayaRepository.retryEmail(log.id) },
                  modifier = Modifier.fillMaxWidth().height(48.dp),
                  shape = RoundedCornerShape(12.dp)
                ) { Text("Retry Delivery") }
              }
            }
          }
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        items(tickets) { t ->
          WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(t.subject, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                StatusPill(t.status)
              }
              Text(t.message, style = MaterialTheme.typography.bodySmall)
              Text("${t.userName} • ${t.category} • ${t.createdAt}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (t.status != "RESOLVED") {
                Button(
                  onClick = { WorkvayaRepository.resolveTicket(t.id) },
                  modifier = Modifier.fillMaxWidth().height(48.dp),
                  shape = RoundedCornerShape(12.dp)
                ) { Text("Resolve Ticket") }
              }
            }
          }
        }
      }
    }
  }
}
