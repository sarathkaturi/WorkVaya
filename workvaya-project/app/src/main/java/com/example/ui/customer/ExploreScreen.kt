package com.example.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*

@Composable
fun ExploreScreen(
  viewModel: AuthViewModel,
  initialQuery: String = "",
  onOpenCategory: (String) -> Unit = {}
) {
  val user by viewModel.currentUser.collectAsState()
  val activeUser = user ?: return
  val strings = AppStrings.forLanguage(activeUser.language)

  var searchQuery by remember(initialQuery) { mutableStateOf(initialQuery) }
  var scopeTab by remember { mutableIntStateOf(0) } // 0=All, 1=Jobs, 2=Services, 3=Workers
  var showMapView by remember { mutableStateOf(false) }
  var nearbyOnly by remember { mutableStateOf(false) }
  var verifiedOnly by remember { mutableStateOf(false) }
  var availableOnly by remember { mutableStateOf(false) }
  var selectedCategory by remember { mutableStateOf<String?>(null) }
  var maxRadiusKm by remember { mutableIntStateOf(25) }
  var showLocationDialog by remember { mutableStateOf(false) }

  var selectedService by remember { mutableStateOf<ServiceListing?>(null) }
  var reportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
  var toastMsg by remember { mutableStateOf("") }

  val jobs by WorkvayaRepository.jobs.collectAsState()
  val services by WorkvayaRepository.listings.collectAsState()
  val users by WorkvayaRepository.users.collectAsState()
  val savedJobIds by WorkvayaRepository.savedJobIds.collectAsState()

  if (showLocationDialog) {
    LocationAndRadiusDialog(
      initialLocation = activeUser.location,
      initialRadiusKm = maxRadiusKm,
      isProviderMode = false,
      onSaveCustomerLocation = { updated, radius ->
        viewModel.updateLocation(updated)
        maxRadiusKm = radius
      },
      onDismiss = { showLocationDialog = false }
    )
  }

  selectedService?.let { svc ->
    MarketplaceBookingDialog(service = svc, address = activeUser.location.fullLabel(),
      onDismiss = { selectedService = null }, onBooked = { selectedService = null; toastMsg = "Booking request sent. Awaiting provider." })
  }

  reportTarget?.let { (type, title) ->
    ReportDialog(
      targetTitle = title,
      onSubmit = { reason ->
        WorkvayaRepository.submitReport(type, title.hashCode().toString(), title, reason)
        toastMsg = "Report submitted for review."
      },
      onDismiss = { reportTarget = null }
    )
  }

  val q = searchQuery.trim().lowercase()
  fun matchesText(haystack: String): Boolean = q.isBlank() || haystack.contains(q, ignoreCase = true)

  val effectiveRadius = if (nearbyOnly) 10 else maxRadiusKm
  val filteredJobs = jobs.filter {
    val hay = "${it.title} ${it.category.displayName} ${it.employerName} ${it.description} ${it.requiredSkills.joinToString(" ")} ${it.workType.label}"
    matchesText(hay) &&
      (!verifiedOnly || it.employerVerified) &&
      (selectedCategory == null || it.category.displayName.equals(selectedCategory, ignoreCase = true)) &&
      (it.workMode == WorkMode.REMOTE || it.distanceKm <= effectiveRadius)
  }
  val filteredServices = services.filter {
    val hay = "${it.title} ${it.category.displayName} ${it.providerName} ${it.description}"
    matchesText(hay) &&
      (!verifiedOnly || it.providerVerified) &&
      (selectedCategory == null || it.category.displayName.equals(selectedCategory, ignoreCase = true)) &&
      (it.distanceKm == 0.0 || it.distanceKm <= effectiveRadius)
  }
  val filteredWorkers = users.filter {
    val isProviderOrSkilled = it.roles.contains(UserRole.PARTNER) || it.skills.isNotEmpty()
    val hay = "${it.name} ${it.headline} ${it.skills.joinToString(" ") { s -> s.name }}"
    isProviderOrSkilled &&
      matchesText(hay) &&
      (!verifiedOnly || it.isVerified) &&
      (!availableOnly || it.availabilityStatus == AvailabilityStatus.AVAILABLE_NOW)
  }

  // Deterministic preview pins around selected center only when user has coordinates
  val mapPins = remember(activeUser.location, filteredJobs, filteredServices) {
    val baseLat = activeUser.location.latitude ?: return@remember emptyList<MapPin>()
    val baseLng = activeUser.location.longitude ?: return@remember emptyList<MapPin>()
    val list = mutableListOf<MapPin>()
    filteredJobs.take(5).forEachIndexed { idx, j ->
      val offset = (idx + 1) * 0.012
      list.add(MapPin(j.id, j.title, baseLat + offset, baseLng + (if (idx % 2 == 0) offset else -offset)))
    }
    filteredServices.take(5).forEachIndexed { idx, s ->
      val offset = (idx + 1) * 0.010
      list.add(MapPin(s.id, s.title, baseLat - offset, baseLng + (if (idx % 2 == 0) -offset else offset)))
    }
    list
  }

  val categoryOptions = remember {
    listOf("Home Services", "Electrical", "Plumbing", "Transportation", "Delivery", "Food & Dining", "Healthcare")
  }

  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Clean light header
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
            Text(strings.tabExplore, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              AssistChip(
                onClick = { showLocationDialog = true },
                label = { Text("${effectiveRadius} km", maxLines = 1) },
                leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.heightIn(min = 48.dp)
              )
              IconButton(
                onClick = { showMapView = !showMapView },
                modifier = Modifier.testTag("explore_toggle_map")
              ) {
                Icon(
                  if (showMapView) Icons.Filled.ViewList else Icons.Filled.Map,
                  contentDescription = if (showMapView) "List view" else "Map view",
                  tint = MaterialTheme.colorScheme.primary
                )
              }
            }
          }

          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search jobs, services, or workers", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                }
              }
            },
            modifier = Modifier.fillMaxWidth().testTag("explore_search_field"),
            shape = RoundedCornerShape(14.dp),
            singleLine = true
          )
        }
      }

      // Tabs: All | Jobs | Services | Workers
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        val tabs = listOf("All", "Jobs (${filteredJobs.size})", "Services (${filteredServices.size})", "Workers (${filteredWorkers.size})")
        items(tabs.size) { idx ->
          FilterChip(
            selected = scopeTab == idx,
            onClick = { scopeTab = idx },
            label = { Text(tabs[idx]) },
            modifier = Modifier.heightIn(min = 48.dp)
          )
        }
      }

      // Filters: Nearby | Verified | Availability | Distance | Category
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        item {
          FilterChip(
            selected = nearbyOnly,
            onClick = { nearbyOnly = !nearbyOnly },
            label = { Text("Nearby") },
            modifier = Modifier.heightIn(min = 48.dp)
          )
        }
        item {
          FilterChip(
            selected = verifiedOnly,
            onClick = { verifiedOnly = !verifiedOnly },
            label = { Text("Verified") },
            modifier = Modifier.heightIn(min = 48.dp)
          )
        }
        item {
          FilterChip(
            selected = availableOnly,
            onClick = { availableOnly = !availableOnly },
            label = { Text("Available") },
            modifier = Modifier.heightIn(min = 48.dp)
          )
        }
        items(listOf(5, 10, 25, 50)) { km ->
          FilterChip(
            selected = maxRadiusKm == km && !nearbyOnly,
            onClick = {
              nearbyOnly = false
              maxRadiusKm = km
            },
            label = { Text("$km km") },
            modifier = Modifier.heightIn(min = 48.dp)
          )
        }
        items(categoryOptions) { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
            label = { Text(cat) },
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

      if (showMapView) {
        Column(
          modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp, vertical = 4.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          WorkvayaMapLibreView(
            centerLatitude = activeUser.location.latitude,
            centerLongitude = activeUser.location.longitude,
            radiusKm = effectiveRadius,
            pins = mapPins,
            modifier = Modifier.fillMaxWidth().weight(1f)
          )
          if (!activeUser.location.isSet) {
            Button(
              onClick = { showLocationDialog = true },
              modifier = Modifier.fillMaxWidth().height(48.dp),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Set your location to see nearby pins")
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          if (scopeTab == 0 || scopeTab == 1) {
            if (filteredJobs.isNotEmpty()) {
              item { SectionHeader("Jobs (${filteredJobs.size})") }
              items(filteredJobs, key = { "job_${it.id}" }) { job ->
                val saved = savedJobIds.contains(job.id)
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(job.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(job.employerName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(job.location, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                      Row {
                        IconButton(onClick = { WorkvayaRepository.toggleSaveJob(job.id) }) {
                          Icon(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, contentDescription = if (saved) "Unsave job" else "Save job")
                        }
                        IconButton(onClick = { reportTarget = "JOB" to job.title }) {
                          Icon(Icons.Filled.Flag, contentDescription = "Report job", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                      }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      StatusPill(job.workType.label)
                      if (job.employerVerified) VerifiedBadge("Verified")
                    }
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(job.salaryText.ifBlank { "Salary undisclosed" }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                      Button(
                        onClick = {
                          val ok = WorkvayaRepository.applyForJob(job, "Applied from Explore.")
                          toastMsg = if (ok) "Applied to ${job.title}." else "Already applied."
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                      ) {
                        Text("Apply")
                      }
                    }
                  }
                }
              }
            }
          }

          if (scopeTab == 0 || scopeTab == 2) {
            if (filteredServices.isNotEmpty()) {
              item { SectionHeader("Services (${filteredServices.size})") }
              items(filteredServices, key = { "svc_${it.id}" }) { svc ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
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
                        if (svc.distanceKm > 0.0) {
                          Text("${String.format("%.1f", svc.distanceKm)} km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (svc.rating > 0.0) {
                          RatingBadge(rating = svc.rating)
                        }
                        Text("₹${String.format("%.0f", svc.price)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                      }
                    }
                    Button(
                      onClick = { selectedService = svc },
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.height(48.dp)
                    ) {
                      Text("Book Service")
                    }
                  }
                }
              }
            }
          }

          if (scopeTab == 0 || scopeTab == 3) {
            if (filteredWorkers.isNotEmpty()) {
              item { SectionHeader("Workers (${filteredWorkers.size})") }
              items(filteredWorkers, key = { "worker_${it.id}" }) { p ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                  ) {
                    Box(
                      modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                      contentAlignment = Alignment.Center
                    ) {
                      Text(p.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (p.isVerified) VerifiedBadge("Verified")
                      }
                      Text(p.headline.ifBlank { p.partnerCapabilities.joinToString(", ").ifBlank { "Community Member" } }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(p.availabilityStatus.label)
                        if (p.rating > 0.0) RatingBadge(rating = p.rating)
                      }
                    }
                  }
                }
              }
            }
          }

          val hasResults = when (scopeTab) {
            1 -> filteredJobs.isNotEmpty()
            2 -> filteredServices.isNotEmpty()
            3 -> filteredWorkers.isNotEmpty()
            else -> filteredJobs.isNotEmpty() || filteredServices.isNotEmpty() || filteredWorkers.isNotEmpty()
          }
          if (!hasResults) {
            item {
              EmptyStateView(
                icon = Icons.Filled.SearchOff,
                title = "No results found",
                message = "Try a different keyword, clear filters, or increase your search distance.",
                actionLabel = "Reset Filters",
                onAction = {
                  searchQuery = ""
                  nearbyOnly = false
                  verifiedOnly = false
                  availableOnly = false
                  selectedCategory = null
                  maxRadiusKm = 25
                }
              )
            }
          }
        }
      }
    }
  }
}
