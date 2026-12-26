package com.example.ui.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

/**
 * Clean, community-friendly WORKVAYA Customer Home Screen.
 * Lightweight header with only: branding, personalized welcome,
 * current/selected location, notification icon, and plain search bar.
 */
@Composable
fun HomeScreen(
  authViewModel: AuthViewModel,
  onOpenCategory: (String) -> Unit,
  onNavigateExplore: (String) -> Unit,
  onOpenNotifications: () -> Unit = {}
) {
  val user by authViewModel.currentUser.collectAsState()
  val jobs by WorkvayaRepository.jobs.collectAsState()
  val listings by WorkvayaRepository.listings.collectAsState()
  val notifications by WorkvayaRepository.notifications.collectAsState()

  val activeUser = user ?: return
  val strings = AppStrings.forLanguage(activeUser.language)
  val unreadCount = notifications.count { !it.isRead }
  val firstName = activeUser.name.trim().substringBefore(" ").ifBlank { "there" }

  // Prioritize active community categories; keep unfinished/B2B categories off the main Home grid
  val hiddenOnHome = remember { setOf("cat_events", "cat_business") }
  val activeCategories = remember {
    SuperAppCatalog.categories.filter { it.id !in hiddenOnHome }
  }
  val featuredCats = remember(activeCategories) {
    val priority = listOf("cat_jobs", "cat_home", "cat_transport", "cat_food", "cat_grocery", "cat_delivery")
    priority.mapNotNull { id -> activeCategories.find { it.id == id } }
  }
  val moreActiveCats = remember(activeCategories, featuredCats) {
    val featIds = featuredCats.map { it.id }.toSet()
    activeCategories.filter { it.id !in featIds }
  }

  var showLocationDialog by remember { mutableStateOf(false) }
  var searchRadiusKm by remember { mutableIntStateOf(25) }
  var selectedService by remember { mutableStateOf<ServiceListing?>(null) }
  var feedbackBanner by remember { mutableStateOf("") }

  val context = androidx.compose.ui.platform.LocalContext.current
  val scope = rememberCoroutineScope()

  if (showLocationDialog) {
    LocationAndRadiusDialog(
      initialLocation = activeUser.location,
      initialRadiusKm = searchRadiusKm,
      isProviderMode = false,
      onSaveCustomerLocation = { updatedLoc, radius ->
        authViewModel.updateLocation(updatedLoc)
        searchRadiusKm = radius
        if (com.google.firebase.Firebase.auth.currentUser != null) {
          scope.launch {
            com.example.data.firebase.WorkvayaFirestoreRepository(context)
              .savePrimaryAddress(updatedLoc, radius)
          }
        }
      },
      onDismiss = { showLocationDialog = false }
    )
  }

  selectedService?.let { service ->
    MarketplaceBookingDialog(service = service, address = activeUser.location.fullLabel(),
      onDismiss = { selectedService = null }, onBooked = { selectedService = null; feedbackBanner = "Booking request sent. Awaiting provider." })
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // Compact, clean light header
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              WorkvayaBrandMark(size = 40, onGradient = false)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "WORKVAYA",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.ExtraBold,
                  color = MaterialTheme.colorScheme.primary
                )
                Text(
                  text = "Hi, $firstName",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              RoleSwitcherButton(
                user = activeUser,
                authViewModel = authViewModel
              )
              IconButton(
                onClick = onOpenNotifications,
                modifier = Modifier.testTag("home_notifications_button")
              ) {
                BadgedBox(
                  badge = {
                    if (unreadCount > 0) {
                      Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                      ) {
                        Text(
                          text = if (unreadCount > 9) "9+" else "$unreadCount",
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.Bold
                        )
                      }
                    }
                  }
                ) {
                  Icon(
                    Icons.Filled.Notifications,
                    contentDescription = "Notifications",
                    tint = MaterialTheme.colorScheme.onSurface
                  )
                }
              }
            }

            if (activeUser.activeWorkspace == WorkspaceMode.WORKER_PROVIDER || activeUser.activeWorkspace == WorkspaceMode.BOTH) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onNavigateExplore("jobs") }
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(Icons.Filled.Work, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                  Text(
                    text = "Worker Mode • Browse jobs, applications & skills",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                  )
                  Icon(Icons.Filled.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
              }
            }

            // Location selector chip
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { showLocationDialog = true }
                .testTag("home_location_chip")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  Icons.Filled.LocationOn,
                  contentDescription = "Location",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  text = if (activeUser.location.isSet) "${activeUser.location.shortLabel()} • ${searchRadiusKm} km" else "Select your location",
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f)
                )
                Icon(
                  Icons.Filled.ExpandMore,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp)
                )
              }
            }

            // Clean search bar (no voice/camera icons)
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.background,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { onNavigateExplore("") }
                .testTag("home_universal_search")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Icon(
                  Icons.Filled.Search,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp)
                )
                Text(
                  text = "Search jobs, workers, or local services",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }
      }

      if (feedbackBanner.isNotEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(feedbackBanner, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
              IconButton(onClick = { feedbackBanner = "" }) {
                Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }

      // Priority Community Categories — 2-column grid
      item {
        SectionHeader(
          title = "Essential Services",
          actionText = "Explore All",
          onAction = { onNavigateExplore("") },
          modifier = Modifier.padding(horizontal = 16.dp)
        )
      }
      items(featuredCats.chunked(2)) { pair ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          pair.forEach { cat ->
            CategoryPhotoCard(
              category = cat,
              onClick = { onOpenCategory(cat.id) },
              modifier = Modifier
                .weight(1f)
                .testTag("cat_card_${cat.id}")
            )
          }
          if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
      }

      // Additional Active Categories
      if (moreActiveCats.isNotEmpty()) {
        item {
          SectionHeader(
            title = "More Categories",
            modifier = Modifier.padding(horizontal = 16.dp)
          )
        }
        items(moreActiveCats) { cat ->
          CategoryWidePhotoRow(
            category = cat,
            onClick = { onOpenCategory(cat.id) },
            modifier = Modifier.padding(horizontal = 16.dp)
          )
        }
      }

      // Nearby / Urgent Jobs
      if (jobs.isNotEmpty()) {
        item {
          SectionHeader(
            title = strings.urgentHiring,
            actionText = "All Jobs",
            onAction = { onOpenCategory("cat_jobs") },
            modifier = Modifier.padding(horizontal = 16.dp)
          )
        }
        item {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            items(jobs.take(5)) { job ->
              WorkvayaCard(modifier = Modifier.width(264.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    if (job.isUrgent) {
                      StatusPill("Urgent", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    } else {
                      StatusPill(job.workType.label)
                    }
                    Text("${job.vacancies} open", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Text(job.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                  Text("${job.employerName} • ${job.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(job.salaryText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                  Button(
                    onClick = {
                      val ok = WorkvayaRepository.applyForJob(job, "Applied from Home.")
                      feedbackBanner = if (ok) "Applied to ${job.title}." else "Already applied to ${job.title}."
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                  ) {
                    Text(strings.applyNow)
                  }
                }
              }
            }
          }
        }
      }

      // Nearby Services
      if (listings.isNotEmpty()) {
        item {
          SectionHeader(
            title = "Published services",
            actionText = "View All",
            onAction = { onOpenCategory("cat_home") },
            modifier = Modifier.padding(horizontal = 16.dp)
          )
        }
        items(listings.take(3)) { service ->
          WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(46.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
              ) {
                Icon(Icons.Filled.Handyman, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(service.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(service.providerName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  if (service.rating > 0.0) RatingBadge(rating = service.rating)
                }
                PriceText(amount = service.price, unit = service.pricingType)
              }
              Button(
                onClick = { selectedService = service },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
              ) {
                Text(strings.bookNow)
              }
            }
          }
        }
      }
    }
  }
}
