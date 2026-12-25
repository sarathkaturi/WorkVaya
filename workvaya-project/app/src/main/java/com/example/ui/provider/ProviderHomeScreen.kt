package com.example.ui.provider

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel

@Composable
fun ProviderHomeScreen(viewModel: AuthViewModel) {
  val user by viewModel.currentUser.collectAsState()
  var isOnline by remember { mutableStateOf(true) }
  val bookings by WorkvayaRepository.bookings.collectAsState()

  Column(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column {
        Text("Provider Dashboard", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Welcome, ${user?.name ?: "Provider"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (isOnline) "Online" else "Offline", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = isOnline, onCheckedChange = { isOnline = it })
      }
    }

    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text("Today's Earnings Summary", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text("₹2,490.00", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text("3 Completed Jobs · 1 Pending Request", style = MaterialTheme.typography.bodySmall)
      }
    }

    Text("Active Booking Requests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

    bookings.forEach { booking ->
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(booking.serviceTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text("Customer: ${booking.customerName}", style = MaterialTheme.typography.bodySmall)
          Text("Address: ${booking.address}", style = MaterialTheme.typography.bodySmall)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("₹${booking.amount}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Button(onClick = { WorkvayaRepository.updateBookingStatus(booking.id, com.example.data.model.BookingStatus.ACCEPTED) }) {
              Text("Accept Order")
            }
          }
        }
      }
    }
  }
}
