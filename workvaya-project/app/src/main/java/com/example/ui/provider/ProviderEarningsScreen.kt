package com.example.ui.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.EmptyStateView
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard

/**
 * Genuine earnings & payment records screen — removes hardcoded fake balances
 * and non-functional payout buttons.
 */
@Composable
fun ProviderEarningsScreen(viewModel: AuthViewModel) {
  val activeUser = viewModel.currentUser.collectAsState().value ?: return
  val earnings by WorkvayaRepository.earnings.collectAsState()

  val myRecords = remember(earnings, activeUser.id) {
    earnings.filter { it.providerId == activeUser.id }
  }
  val settledTotal = remember(myRecords) {
    myRecords.filter { it.status == "SETTLED" }.sumOf { it.netPayout }
  }
  val pendingTotal = remember(myRecords) {
    myRecords.filter { it.status == "PENDING" }.sumOf { it.netPayout }
  }

  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
          com.example.ui.common.DirectPaymentHistory()
          Text("Earnings & Payments", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
          Text(
            "Open payment history for direct UPI and cash receipts. The totals below cover platform payouts only.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        WorkvayaCard(modifier = Modifier.weight(1f)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Settled", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("₹${String.format("%.2f", settledTotal)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
          }
        }
        WorkvayaCard(modifier = Modifier.weight(1f)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Pending", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("₹${String.format("%.2f", pendingTotal)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          }
        }
      }

      if (myRecords.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp)) {
          EmptyStateView(
            icon = Icons.Filled.AccountBalanceWallet,
            title = "No verified payment records yet",
            message = "No platform payouts. See payment history for direct receipts."
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          items(myRecords, key = { it.id }) { rec ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(rec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  Text(rec.date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("₹${String.format("%.2f", rec.netPayout)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                  StatusPill(rec.status)
                }
              }
            }
          }
        }
      }
    }
  }
}
