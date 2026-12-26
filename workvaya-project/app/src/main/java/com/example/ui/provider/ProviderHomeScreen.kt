package com.example.ui.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AvailabilityStatus
import com.example.data.model.BookingStatus
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.EmptyStateView
import com.example.ui.common.LocationAndRadiusDialog
import com.example.ui.common.RoleSwitcherButton
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

/**
 * Dedicated Service Provider Dashboard using real repository records (zero hardcoded totals).
 */
@Composable
fun ProviderHomeScreen(
  viewModel: AuthViewModel,
  onOpenRequests: () -> Unit = {},
  onOpenServices: () -> Unit = {},
  onOpenNotifications: () -> Unit = {}
) {
  val user by viewModel.currentUser.collectAsState()
  val activeUser = user ?: return
  val bookings by WorkvayaRepository.bookings.collectAsState()
  val notifications by WorkvayaRepository.notifications.collectAsState()
  val unreadCount = notifications.count { !it.isRead }

  var showAreaDialog by remember { mutableStateOf(false) }

  val context = androidx.compose.ui.platform.LocalContext.current
  val scope = rememberCoroutineScope()

  if (showAreaDialog) {
    LocationAndRadiusDialog(
      initialLocation = activeUser.location,
      initialRadiusKm = activeUser.serviceAreas.firstOrNull()?.radiusKm ?: 10,
      isProviderMode = true,
      existingServiceAreas = activeUser.serviceAreas,
      onSaveCustomerLocation = { updated, radius ->
        viewModel.updateLocation(updated)
        if (Firebase.auth.currentUser != null) {
          scope.launch {
            com.example.data.firebase.WorkvayaFirestoreRepository(context).savePrimaryAddress(updated, radius)
          }
        }
      },
      onAddServiceArea = { area ->
        viewModel.addServiceArea(area)
        if (Firebase.auth.currentUser != null) {
          scope.launch {
            val latestLoc = viewModel.currentUser.value?.location
            com.example.data.firebase.WorkvayaFirestoreRepository(context).saveServiceArea(
              area = area,
              stateCode = latestLoc?.stateCode.orEmpty(),
              districtCode = latestLoc?.districtCode.orEmpty(),
              subDistrictCode = latestLoc?.subDistrictCode.orEmpty(),
              pinCode = latestLoc?.pinCode.orEmpty()
            )
          }
        }
      },
      onRemoveServiceArea = { id ->
        viewModel.removeServiceArea(id)
        if (Firebase.auth.currentUser != null) {
          scope.launch {
            com.example.data.firebase.WorkvayaFirestoreRepository(context).deleteServiceArea(id)
          }
        }
      },
      onDismiss = { showAreaDialog = false }
    )
  }

  val pendingRequests = remember(bookings, activeUser.id) {
    bookings.filter { it.providerId == activeUser.id && it.status == BookingStatus.SCHEDULED }
  }
  val activeJobs = remember(bookings, activeUser.id) {
    bookings.filter {
      it.providerId == activeUser.id && (it.status == BookingStatus.ACCEPTED ||
        it.status == BookingStatus.PROVIDER_ARRIVING ||
        it.status == BookingStatus.IN_PROGRESS)
    }
  }
  val completedJobs = remember(bookings, activeUser.id) {
    bookings.filter { it.providerId == activeUser.id && (it.status == BookingStatus.COMPLETED || it.status == BookingStatus.REVIEWED) }
  }

  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Clean light header
      item {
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Provider Dashboard", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                  "Hi, ${activeUser.name.substringBefore(" ")} • ${activeUser.companyName.ifBlank { "Service Partner" }}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              RoleSwitcherButton(user = activeUser, authViewModel = viewModel)
              IconButton(onClick = onOpenNotifications) {
                BadgedBox(
                  badge = {
                    if (unreadCount > 0) Badge { Text(if (unreadCount > 9) "9+" else "$unreadCount") }
                  }
                ) {
                  Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                }
              }
            }

            // Availability status selector: Available / Busy / Offline
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(AvailabilityStatus.providerOptions) { st ->
                FilterChip(
                  selected = activeUser.availabilityStatus == st,
                  onClick = { WorkvayaRepository.updateAvailabilityStatus(st) },
                  label = { Text(st.label) },
                  modifier = Modifier.heightIn(min = 48.dp)
                )
              }
            }
          }
        }
      }

      // Real-time Summary Counters
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          SummaryMetricCard("Pending", "${pendingRequests.size}", Icons.Filled.PendingActions, Modifier.weight(1f))
          SummaryMetricCard("Active", "${activeJobs.size}", Icons.Filled.Engineering, Modifier.weight(1f))
          SummaryMetricCard("Completed", "${completedJobs.size}", Icons.Filled.CheckCircle, Modifier.weight(1f))
        }
      }

      // Quick Actions: Service Area & My Services
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          OutlinedButton(
            onClick = { showAreaDialog = true },
            modifier = Modifier.weight(1f).height(48.dp).testTag("provider_service_area_button"),
            shape = RoundedCornerShape(12.dp)
          ) {
            Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Service Area")
          }
          OutlinedButton(
            onClick = onOpenServices,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp)
          ) {
            Icon(Icons.Filled.HomeRepairService, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("My Services")
          }
        }
      }

      // Pending Service Requests
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("New Service Requests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          TextButton(onClick = onOpenRequests, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("View all")
          }
        }
      }

      if (pendingRequests.isEmpty()) {
        item {
          Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            EmptyStateView(
              icon = Icons.Filled.Inbox,
              title = "No pending requests",
              message = "New customer booking requests in your service area will appear here."
            )
          }
        }
      } else {
        items(pendingRequests, key = { it.id }) { booking ->
          WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(booking.serviceTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                StatusPill("New")
              }
              Text("Customer: ${booking.customerName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("Location: ${booking.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("₹${String.format("%.0f", booking.amount)} • ${booking.date} at ${booking.time}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { WorkvayaRepository.rejectBooking(booking.id) },
                  modifier = Modifier.weight(1f).height(48.dp),
                  shape = RoundedCornerShape(12.dp)
                ) {
                  Text("Reject")
                }
                Button(
                  onClick = { WorkvayaRepository.updateBookingStatus(booking.id, BookingStatus.ACCEPTED) },
                  modifier = Modifier.weight(1f).height(48.dp),
                  shape = RoundedCornerShape(12.dp)
                ) {
                  Text("Accept")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryMetricCard(
  label: String,
  value: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  modifier: Modifier = Modifier
) {
  WorkvayaCard(modifier = modifier) {
    Column(
      modifier = Modifier.padding(12.dp),
      horizontalAlignment = Alignment.Start,
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
      Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
