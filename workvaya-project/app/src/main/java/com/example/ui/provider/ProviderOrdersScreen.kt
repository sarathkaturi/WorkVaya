package com.example.ui.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.media.MediaPurpose
import com.example.data.model.BookingStatus
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.EmptyStateView
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.example.ui.common.WorkvayaMediaPicker

@Composable
fun ProviderOrdersScreen(viewModel: AuthViewModel) {
  val bookings by WorkvayaRepository.bookings.collectAsState()
  val activeUserId = viewModel.currentUser.collectAsState().value?.id ?: return
  var tab by remember { mutableIntStateOf(0) } // 0=Requests, 1=Active, 2=Completed
  var expandedEvidenceId by remember { mutableStateOf<String?>(null) }

  val filteredBookings = remember(bookings, tab, activeUserId) {
    val owned = bookings.filter { it.providerId == activeUserId }
    when (tab) {
      0 -> owned.filter { it.status == BookingStatus.SCHEDULED }
      1 -> owned.filter {
        it.status == BookingStatus.ACCEPTED ||
          it.status == BookingStatus.PROVIDER_ARRIVING ||
          it.status == BookingStatus.IN_PROGRESS
      }
      else -> owned.filter {
        it.status == BookingStatus.COMPLETED ||
          it.status == BookingStatus.REVIEWED ||
          it.status == BookingStatus.CANCELLED
      }
    }
  }

  val requirements by WorkvayaRepository.serviceRequirements.collectAsState()
  val nearbyRequirements = requirements.filter { it.customerId != activeUserId && it.status == "open" }
  val tabs = listOf("Requests", "Active", "Completed", "Service Needs")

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
          Text("Service Requests & Jobs", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
          Text(
            "Accept requests, update progress, and upload private work proof",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(tabs.size) { idx ->
          FilterChip(
            selected = tab == idx,
            onClick = { tab = idx },
            label = { Text(tabs[idx]) },
            modifier = Modifier.heightIn(min = 48.dp)
          )
        }
      }

      if (tab == 3) {
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (nearbyRequirements.isEmpty()) item { Text("No open requirements in your service area.") }
          items(nearbyRequirements, key = { it.id }) { req ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(Modifier.padding(16.dp)) {
                Text(req.serviceRequired, style = MaterialTheme.typography.titleMedium)
                Text("₹${req.expectedBudget} · ${req.preferredDate} ${req.preferredTime}")
                Text(req.location)
                Button(enabled = req.responses.none { it.providerId == activeUserId }, onClick = { WorkvayaRepository.respondToRequirement(req.id) }) {
                  Text(if (req.responses.any { it.providerId == activeUserId }) "Responded" else "I'm interested")
                }
              }
            }
          }
        }
      } else if (filteredBookings.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp)) {
          EmptyStateView(
            icon = Icons.Filled.Assignment,
            title = "No ${tabs[tab].lowercase()} jobs",
            message = "Updated service bookings will show up here automatically."
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          items(filteredBookings, key = { it.id }) { booking ->
            val isExpanded = expandedEvidenceId == booking.id
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text(booking.serviceTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                  StatusPill(booking.status.label)
                }
                Text("Customer: ${booking.customerName}", style = MaterialTheme.typography.bodySmall)
                Text("Address: ${booking.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("₹${String.format("%.0f", booking.amount)} • ${booking.date} at ${booking.time}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  when (booking.status) {
                    BookingStatus.SCHEDULED -> {
                      OutlinedButton(
                        onClick = { WorkvayaRepository.rejectBooking(booking.id) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                      ) { Text("Reject") }
                      Button(
                        onClick = { WorkvayaRepository.updateBookingStatus(booking.id, BookingStatus.ACCEPTED) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                      ) { Text("Accept") }
                    }
                    BookingStatus.ACCEPTED -> {
                      Button(
                        onClick = { WorkvayaRepository.updateBookingStatus(booking.id, BookingStatus.PROVIDER_ARRIVING) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                      ) { Text("On the way") }
                    }
                    BookingStatus.PROVIDER_ARRIVING -> {
                      Button(
                        onClick = { WorkvayaRepository.updateBookingStatus(booking.id, BookingStatus.IN_PROGRESS) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                      ) { Text("Start Work") }
                    }
                    BookingStatus.IN_PROGRESS -> {
                      Button(
                        onClick = { WorkvayaRepository.updateBookingStatus(booking.id, BookingStatus.COMPLETED) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                      ) { Text("Complete") }
                    }
                    else -> Unit
                  }
                  OutlinedButton(
                    onClick = { expandedEvidenceId = if (isExpanded) null else booking.id },
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                  ) {
                    Text(if (isExpanded) "Hide Photos" else "Photos")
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
                    subtitle = "Stored privately for order participants only.",
                    maxPhotos = 4,
                    allowMultiple = true
                  )
                  WorkvayaMediaPicker(
                    ownerUserId = activeUserId,
                    entityRef = "order_after:${booking.id}",
                    purpose = if (isDelivery) MediaPurpose.DELIVERY_DROPOFF else MediaPurpose.WORK_COMPLETION,
                    title = if (isDelivery) "Delivery Drop-off Proof" else "After Work Photos",
                    subtitle = "Upload completion proof for this job.",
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
}
