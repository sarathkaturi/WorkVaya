package com.example.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.media.MediaPurpose
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*
import java.io.File

@Composable
fun CustomerServicesScreen(
  viewModel: AuthViewModel,
  initialQuery: String = ""
) {
  val user by viewModel.currentUser.collectAsState()
  val activeUser = user ?: return
  var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Browse Services, 1 = Services Needed, 2 = My Bookings
  var searchQuery by remember(initialQuery) { mutableStateOf(initialQuery) }
  var selectedService by remember { mutableStateOf<ServiceListing?>(null) }
  var viewingProviderId by remember { mutableStateOf<Pair<String, String>?>(null) } // Pair(providerId, providerName)
  var showPostRequirementDialog by remember { mutableStateOf(false) }
  var toastMsg by remember { mutableStateOf("") }

  val services by WorkvayaRepository.listings.collectAsState()
  val bookings by WorkvayaRepository.bookings.collectAsState()
  val serviceRequirements by WorkvayaRepository.serviceRequirements.collectAsState()
  val myRequirements = serviceRequirements.filter { it.customerId == activeUser.id }
  val myBookings = bookings.filter { it.customerId == activeUser.id }

  if (viewingProviderId != null) {
    val (pId, pName) = viewingProviderId!!
    ProviderPublicProfileScreen(
      providerId = pId,
      providerName = pName,
      onBack = { viewingProviderId = null },
      onBookService = { svc ->
        viewingProviderId = null
        toastMsg = "Booking request sent. Awaiting provider."
      }
    )
    return
  }

  if (selectedService != null) {
    val svc = selectedService!!
    MarketplaceBookingDialog(service = svc, address = activeUser.location.fullLabel(),
      onDismiss = { selectedService = null }, onBooked = { selectedService = null; toastMsg = "Booking request sent. Awaiting provider." })
  }

  if (showPostRequirementDialog) {
    var serviceRequired by remember { mutableStateOf("") }
    var expectedBudget by remember { mutableStateOf("") }
    var preferredDate by remember { mutableStateOf("") }
    var preferredTime by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val requestScope = rememberCoroutineScope()

    AlertDialog(
      onDismissRequest = { showPostRequirementDialog = false },
      title = { Text("Post Service Requirement") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = serviceRequired,
            onValueChange = { serviceRequired = it },
            label = { Text("Service Required *") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
          )
          OutlinedTextField(
            value = expectedBudget,
            onValueChange = { expectedBudget = it },
            label = { Text("Expected Budget (₹) *") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
          )
          OutlinedTextField(
            value = preferredDate,
            onValueChange = { preferredDate = it },
            label = { Text("Preferred Date (YYYY-MM-DD) *") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
          )
          OutlinedTextField(
            value = preferredTime,
            onValueChange = { preferredTime = it },
            label = { Text("Preferred Time (HH:MM, IST) *") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
          )
          OutlinedTextField(
            value = details,
            onValueChange = { details = it },
            label = { Text("Public details (no address or contact)") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          enabled = !sending && serviceRequired.isNotBlank() && (expectedBudget.toDoubleOrNull() ?: 0.0) > 0.0 && preferredDate.isNotBlank() && preferredTime.isNotBlank(),
          onClick = {
            sending = true
            requestScope.launch {
              val result = WorkvayaRepository.publishRequirement(serviceRequired.trim(), expectedBudget.toDoubleOrNull() ?: 0.0,
                preferredDate.trim(), preferredTime.trim(), details.trim())
              sending = false
              if (result.isSuccess) {
                showPostRequirementDialog = false
                toastMsg = "Requirement published."
              } else toastMsg = result.exceptionOrNull()?.message ?: "Unable to publish requirement."
            }
          }
        ) {
          Text("Post Requirement")
        }
      },
      dismissButton = {
        TextButton(onClick = { showPostRequirementDialog = false }) {
          Text("Cancel")
        }
      }
    )
  }

  Column(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // Header & Search
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 2.dp,
      shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Services & Bookings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
          if (selectedSubTab == 1) {
            Button(
              onClick = { showPostRequirementDialog = true },
              modifier = Modifier.height(40.dp).testTag("post_requirement_button"),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Post Requirement")
            }
          }
        }

        if (selectedSubTab == 0) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search available services, providers...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Filled.Clear, contentDescription = "Clear")
                }
              }
            },
            modifier = Modifier.fillMaxWidth().testTag("services_search_field"),
            shape = RoundedCornerShape(14.dp),
            singleLine = true
          )
        }
      }
    }

    // Sub-tabs: Browse Services | Services Needed | My Bookings
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      val subTabs = listOf(
        "Browse Services (${services.size})",
        "Services Needed (${myRequirements.size})",
        "My Bookings (${myBookings.size})"
      )
      items(subTabs.size) { idx ->
        FilterChip(
          selected = selectedSubTab == idx,
          onClick = { selectedSubTab = idx },
          label = { Text(subTabs[idx]) },
          modifier = Modifier.heightIn(min = 48.dp)
        )
      }
    }

    if (toastMsg.isNotEmpty()) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
      ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(toastMsg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
          IconButton(onClick = { toastMsg = "" }) {
            Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
          }
        }
      }
    }

    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
      when (selectedSubTab) {
        0 -> {
          val q = searchQuery.trim().lowercase()
          val filteredServices = services.filter {
            q.isBlank() || it.title.lowercase().contains(q) || it.providerName.lowercase().contains(q) || it.category.displayName.lowercase().contains(q)
          }
          if (filteredServices.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              EmptyStateView(
                icon = Icons.Filled.Handyman,
                title = "No services available",
                message = "No matching services found in your area yet."
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              contentPadding = PaddingValues(bottom = 24.dp)
            ) {
              items(filteredServices, key = { it.id }) { svc ->
                WorkvayaCard(
                  modifier = Modifier.fillMaxWidth().clickable {
                    viewingProviderId = svc.providerId to svc.providerName
                  }
                ) {
                  Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                  ) {
                    Box(
                      modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                      contentAlignment = Alignment.Center
                    ) {
                      Icon(Icons.Filled.Handyman, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text(svc.providerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text("${svc.title} • ${svc.category.displayName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (svc.rating > 0.0) {
                          RatingBadge(rating = svc.rating)
                        }
                        Text("₹${String.format("%.0f", svc.price)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(svc.estimatedDuration, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                      }
                    }
                    Button(
                      onClick = { selectedService = svc },
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.height(48.dp).testTag("book_service_${svc.id}")
                    ) {
                      Text("Book Now")
                    }
                  }
                }
              }
            }
          }
        }
        1 -> {
          // Services Needed / Post Requirement
          if (myRequirements.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyStateView(
                  icon = Icons.Filled.Assignment,
                  title = "No services needed posted",
                  message = "Post your custom service requirement to receive quotes from nearby providers."
                )
                Button(
                  onClick = { showPostRequirementDialog = true },
                  modifier = Modifier.height(48.dp),
                  shape = RoundedCornerShape(12.dp)
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Post Requirement")
                }
              }
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              contentPadding = PaddingValues(bottom = 24.dp)
            ) {
              items(myRequirements, key = { it.id }) { req ->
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
                      Text(req.serviceRequired, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                      StatusPill(req.status.uppercase())
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text("Budget: ₹${req.expectedBudget}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                      Text("When: ${req.preferredDate} at ${req.preferredTime}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (req.additionalDetails.isNotBlank()) {
                      Text("Details: ${req.additionalDetails}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Location: ${req.location}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    req.responses.forEach { response ->
                      TextButton(onClick = { viewingProviderId = response.providerId to response.providerName }) {
                        Text("${response.providerName} is interested · View provider")
                      }
                    }
                  }
                }
              }
            }
          }
        }
        2 -> {
          // My Bookings
          var expandedBookingId by remember { mutableStateOf<String?>(null) }
          if (myBookings.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              EmptyStateView(
                icon = Icons.Filled.BookmarkBorder,
                title = "No active bookings",
                message = "Book a verified service provider from Browse Services to track bookings here."
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              contentPadding = PaddingValues(bottom = 24.dp)
            ) {
              items(myBookings, key = { it.id }) { booking ->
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
                        ownerUserId = activeUser.id,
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
    }
  }
}
