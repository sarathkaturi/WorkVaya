package com.example.ui.customer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.media.MediaPurpose
import com.example.data.model.BookingStatus
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaMediaPicker
import java.io.File

@Composable
fun BookingsListScreen(viewModel: AuthViewModel) {
  val bookings by WorkvayaRepository.bookings.collectAsState()
  val activeUserId = viewModel.currentUser.collectAsState().value?.id ?: "u_1"
  var expandedBookingId by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    Text("My Bookings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

    if (bookings.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("No active bookings found.", color = MaterialTheme.colorScheme.outline)
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        items(bookings, key = { it.id }) { booking ->
          val showPhotos = expandedBookingId == booking.id
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(booking.serviceTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                StatusPill(booking.status.label)
              }

              HorizontalDivider()

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Date & Time: ${booking.date} at ${booking.time}", style = MaterialTheme.typography.bodySmall)
                Text("₹${booking.amount}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
              }
              Text("Provider: ${booking.providerName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
              Text("Invoice: ${booking.invoiceNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

              if (booking.attachmentPaths.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  items(booking.attachmentPaths) { path ->
                    AsyncImage(
                      model = File(path),
                      contentDescription = "Booking reference photo",
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp))
                    )
                  }
                }
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { expandedBookingId = if (showPhotos) null else booking.id },
                  modifier = Modifier.weight(1f).height(48.dp),
                  shape = RoundedCornerShape(12.dp)
                ) {
                  Text(if (showPhotos) "Hide Photos" else "Add / View Photos")
                }
                if (booking.status == BookingStatus.ACCEPTED || booking.status == BookingStatus.SCHEDULED) {
                  Button(
                    onClick = { WorkvayaRepository.updateBookingStatus(booking.id, BookingStatus.CANCELLED) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                  ) {
                    Text("Cancel")
                  }
                }
              }

              if (showPhotos) {
                WorkvayaMediaPicker(
                  ownerUserId = activeUserId,
                  entityRef = "booking:${booking.id}",
                  purpose = MediaPurpose.BOOKING_REFERENCE,
                  title = "Booking Reference Photos",
                  subtitle = "Share photos with your provider to prepare accurately.",
                  maxPhotos = 4,
                  allowMultiple = true
                )
              }
            }
          }
        }
      }
    }
  }
}
