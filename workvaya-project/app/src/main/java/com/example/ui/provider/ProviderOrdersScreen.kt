package com.example.ui.provider

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.media.MediaPurpose
import com.example.data.model.BookingStatus
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaMediaPicker

@Composable
fun ProviderOrdersScreen(viewModel: AuthViewModel) {
  val bookings by WorkvayaRepository.bookings.collectAsState()
  val activeUserId = viewModel.currentUser.collectAsState().value?.id ?: "u_2"
  var expandedEvidenceId by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    Text("Assigned Orders & Work Evidence", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

    LazyColumn(
      modifier = Modifier.fillMaxWidth().weight(1f),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      items(bookings, key = { it.id }) { booking ->
        val isExpanded = expandedEvidenceId == booking.id
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(booking.serviceTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
              StatusPill(booking.status.label)
            }
            Text("Customer: ${booking.customerName}", style = MaterialTheme.typography.bodySmall)
            Text("Address: ${booking.address}", style = MaterialTheme.typography.bodySmall)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { expandedEvidenceId = if (isExpanded) null else booking.id },
                modifier = Modifier.weight(1f).height(48.dp)
              ) {
                Text(if (isExpanded) "Hide Photos" else "Job Photos")
              }
              Button(
                onClick = { WorkvayaRepository.updateBookingStatus(booking.id, BookingStatus.COMPLETED) },
                modifier = Modifier.weight(1f).height(48.dp)
              ) {
                Text("Mark Completed")
              }
            }

            if (isExpanded) {
              val isDelivery = booking.serviceTitle.contains("delivery", ignoreCase = true) ||
                booking.serviceTitle.contains("parcel", ignoreCase = true)
              WorkvayaMediaPicker(
                ownerUserId = activeUserId,
                entityRef = "order_before:${booking.id}",
                purpose = if (isDelivery) MediaPurpose.DELIVERY_PICKUP else MediaPurpose.SERVICE_BEFORE,
                title = if (isDelivery) "Parcel Pickup Proof" else "Before Work Photos",
                subtitle = if (isDelivery) "Private parcel condition evidence before dispatch." else "Document starting condition before repair/service.",
                maxPhotos = 4,
                allowMultiple = true
              )
              WorkvayaMediaPicker(
                ownerUserId = activeUserId,
                entityRef = "order_after:${booking.id}",
                purpose = if (isDelivery) MediaPurpose.DELIVERY_DROPOFF else MediaPurpose.WORK_COMPLETION,
                title = if (isDelivery) "Delivery Drop-off Proof" else "After Work / Completion Photos",
                subtitle = if (isDelivery) "Private drop-off proof restricted to order participants." else "Upload finished repair or service completion proof.",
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
