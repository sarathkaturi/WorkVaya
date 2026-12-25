package com.example.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*
import com.example.ui.theme.WorkvayaGoldBright
import com.example.ui.theme.WorkvayaHeaderGradient

/**
 * WORKVAYA 2.0 Super-App Discovery Home Screen.
 * Showcases the complete consolidated 14-category ecosystem with real bundled photographs + icons.
 */
@Composable
fun HomeScreen(
  authViewModel: AuthViewModel,
  onOpenCategory: (String) -> Unit,
  onNavigateExplore: (String) -> Unit,
  onNavigateWork: () -> Unit,
  onNavigateProfile: () -> Unit,
  onLogout: () -> Unit
) {
  val user by authViewModel.currentUser.collectAsState()
  val jobs by WorkvayaRepository.jobs.collectAsState()
  val listings by WorkvayaRepository.listings.collectAsState()
  val notifications by WorkvayaRepository.notifications.collectAsState()
  val savedJobIds by WorkvayaRepository.savedJobIds.collectAsState()
  val recentCategoryIds by SuperAppCatalog.recentCategoryIds.collectAsState()

  val activeUser = user ?: return
  val strings = AppStrings.forLanguage(activeUser.language)
  val unreadCount = notifications.count { !it.isRead }

  val primaryPhotoCats = remember { SuperAppCatalog.categories.filter { it.isPrimaryVisual } }
  val moreCats = remember { SuperAppCatalog.categories.filter { !it.isPrimaryVisual } }
  val recentCats = remember(recentCategoryIds) {
    recentCategoryIds.mapNotNull { SuperAppCatalog.byId(it) }
  }

  var showRoleSwitcher by remember { mutableStateOf(false) }
  var showLangDialog by remember { mutableStateOf(false) }
  var showLocationDialog by remember { mutableStateOf(false) }
  var showCameraDialog by remember { mutableStateOf(false) }
  var showVoiceDialog by remember { mutableStateOf(false) }
  var showAiDialog by remember { mutableStateOf(false) }
  var showDigitalId by remember { mutableStateOf(false) }
  var showNotificationsDialog by remember { mutableStateOf(false) }
  var showSavedDialog by remember { mutableStateOf(false) }
  var selectedService by remember { mutableStateOf<ServiceListing?>(null) }
  var feedbackBanner by remember { mutableStateOf("") }

  if (showRoleSwitcher) {
    RoleSwitcherDialog(
      user = activeUser,
      onSwitchRole = { authViewModel.switchRole(it) },
      onAddRole = { authViewModel.addRole(it) },
      onSignOut = onLogout,
      onDismiss = { showRoleSwitcher = false }
    )
  }
  if (showLangDialog) {
    LanguageSelectorDialog(
      selectedLanguage = activeUser.language,
      onSelect = { authViewModel.updateLanguage(it) },
      onDismiss = { showLangDialog = false }
    )
  }
  if (showLocationDialog) {
    LocationPickerDialog(
      initial = activeUser.location,
      onSave = { authViewModel.updateLocation(it) },
      onDismiss = { showLocationDialog = false }
    )
  }
  if (showCameraDialog) {
    CameraSearchDialog(
      onCategoryDetected = { onNavigateExplore(it) },
      onDismiss = { showCameraDialog = false }
    )
  }
  if (showVoiceDialog) {
    VoiceSearchDialog(
      language = activeUser.language,
      onQuerySelected = { onNavigateExplore(it) },
      onDismiss = { showVoiceDialog = false }
    )
  }
  if (showAiDialog) AiConciergeDialog(onDismiss = { showAiDialog = false })
  if (showDigitalId) DigitalIdDialog(user = activeUser, onDismiss = { showDigitalId = false })

  if (showNotificationsDialog) {
    var notifFilter by remember { mutableStateOf("ALL") }
    val filtered = notifications.filter { notifFilter == "ALL" || it.type.equals(notifFilter, ignoreCase = true) }
    Dialog(onDismissRequest = { showNotificationsDialog = false }) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Notifications ($unreadCount)", style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = { showNotificationsDialog = false }) { Icon(Icons.Filled.Close, contentDescription = "Close") }
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("ALL", "JOB", "BOOKING", "PAYMENT", "SECURITY")) { cat ->
              FilterChip(
                selected = notifFilter == cat,
                onClick = { notifFilter = cat },
                label = { Text(cat.lowercase().replaceFirstChar { it.uppercase() }) },
                modifier = Modifier.heightIn(min = 48.dp)
              )
            }
          }
          if (filtered.isEmpty()) {
            EmptyStateView(icon = Icons.Filled.NotificationsNone, title = "No alerts here", message = "You're all caught up for this category.")
          } else {
            LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              items(filtered) { n ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text(n.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                      Text(n.timestamp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
            }
          }
          WorkvayaGradientButton(
            text = "MARK ALL READ",
            onClick = { WorkvayaRepository.markAllNotificationsRead(); showNotificationsDialog = false },
            modifier = Modifier.fillMaxWidth()
          )
        }
      }
    }
  }

  if (showSavedDialog) {
    val savedJobs = jobs.filter { savedJobIds.contains(it.id) }
    Dialog(onDismissRequest = { showSavedDialog = false }) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Saved Items (${savedJobs.size})", style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = { showSavedDialog = false }) { Icon(Icons.Filled.Close, contentDescription = "Close") }
          }
          if (savedJobs.isEmpty()) {
            EmptyStateView(icon = Icons.Filled.BookmarkBorder, title = "No saved items yet", message = "Bookmark jobs or services to find them quickly here.")
          } else {
            LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              items(savedJobs) { job ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(job.title, style = MaterialTheme.typography.titleSmall)
                      Text("${job.employerName} • ${job.salaryText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { WorkvayaRepository.toggleSaveJob(job.id) }) {
                      Icon(Icons.Filled.BookmarkRemove, contentDescription = "Remove saved")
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

  selectedService?.let { service ->
    CheckoutDialog(
      serviceTitle = service.title,
      amount = service.price,
      onDismiss = { selectedService = null },
      onPaymentSuccess = { _, method ->
        WorkvayaRepository.createBooking(
          service = service,
          date = "2026-12-26",
          time = "11:00 AM",
          address = activeUser.location.fullLabel(),
          notes = "Booked from Home",
          paymentMethod = method,
          isQuotation = method == "Quote"
        )
        selectedService = null
        feedbackBanner = if (method == "Quote") "Quotation request sent for ${service.title}." else "Booking confirmed (sandbox)!"
      }
    )
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // Red-to-Burgundy Super-App Discovery Header
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
          .background(WorkvayaHeaderGradient)
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 18.dp)
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            WorkvayaAvatar(
              userId = activeUser.id,
              displayName = activeUser.name,
              size = 44.dp,
              onGradientSurface = true,
              editable = false,
              modifier = Modifier.clickable { onNavigateProfile() }
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "WELCOME TO WORKVAYA",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "Everything you need, all in one place.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f)
              )
              Row(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clickable { showLocationDialog = true },
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Filled.LocationOn, contentDescription = "Location", tint = WorkvayaGoldBright, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = activeUser.location.shortLabel(),
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White.copy(alpha = 0.9f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(onClick = { showLangDialog = true }) {
                Icon(Icons.Filled.Language, contentDescription = "Language", tint = Color.White)
              }
              Box {
                IconButton(onClick = { showNotificationsDialog = true }, modifier = Modifier.testTag("home_notifications_button")) {
                  Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = Color.White)
                }
                if (unreadCount > 0) {
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .padding(top = 10.dp, end = 10.dp)
                      .size(9.dp)
                      .clip(CircleShape)
                      .background(Color.White)
                  )
                }
              }
            }
          }

          // Universal Search Bar
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onNavigateExplore("") }
              .testTag("home_universal_search")
          ) {
            Row(
              modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "What service are you looking for?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
              )
              IconButton(onClick = { showVoiceDialog = true }, modifier = Modifier.testTag("voice_search_button")) {
                Icon(Icons.Filled.Mic, contentDescription = strings.voiceSearch, tint = MaterialTheme.colorScheme.primary)
              }
              IconButton(onClick = { showCameraDialog = true }, modifier = Modifier.testTag("camera_search_button")) {
                Icon(Icons.Filled.CameraAlt, contentDescription = strings.cameraSearch, tint = MaterialTheme.colorScheme.secondary)
              }
            }
          }

          // Compact role + identity + saved + availability shortcuts
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            item {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.minimumInteractiveComponentSize().clickable { showRoleSwitcher = true }.testTag("role_switcher_chip")
              ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(roleIcon(activeUser.activeRole), contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                  Text(activeUser.activeRole.shortLabel, style = MaterialTheme.typography.labelSmall, color = Color.White)
                  Icon(Icons.Filled.SwapHoriz, contentDescription = "Switch Role", tint = Color.White, modifier = Modifier.size(14.dp))
                }
              }
            }
            item {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.minimumInteractiveComponentSize().clickable { showDigitalId = true }.testTag("home_digital_id_chip")
              ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                  Icon(Icons.Filled.QrCode2, contentDescription = "Digital ID", tint = Color.White, modifier = Modifier.size(15.dp))
                  Text("ID", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
              }
            }
            item {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.minimumInteractiveComponentSize().clickable { showSavedDialog = true }.testTag("home_saved_chip")
              ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                  Icon(Icons.Filled.Bookmark, contentDescription = "Saved", tint = Color.White, modifier = Modifier.size(14.dp))
                  Text("Saved (${savedJobIds.size})", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
              }
            }
            item {
              StatusPill(activeUser.availabilityStatus.label, Color.White.copy(alpha = 0.22f), Color.White)
            }
          }
        }
      }
    }

    if (feedbackBanner.isNotEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(feedbackBanner, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { feedbackBanner = "" }) { Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp)) }
          }
        }
      }
    }

    // Recently Used Shortcuts (Photo Cards)
    item {
      SectionHeader(
        title = "Recently Used",
        actionText = "Explore All",
        onAction = { onNavigateExplore("") },
        modifier = Modifier.padding(horizontal = 16.dp)
      )
    }
    item {
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        items(recentCats) { cat ->
          CategoryQuickChipCard(
            category = cat,
            onClick = { onOpenCategory(cat.id) }
          )
        }
      }
    }

    // Featured 8 Categories – 2-Column Real Photo Grid
    item {
      SectionHeader(
        title = "Featured Services",
        actionText = "${SuperAppCatalog.categories.size} Categories",
        onAction = { onNavigateExplore("") },
        modifier = Modifier.padding(horizontal = 16.dp)
      )
    }
    items(primaryPhotoCats.chunked(2)) { pair ->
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

    // Smart AI Concierge Strip
    item {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .clickable { showAiDialog = true }
          .testTag("ai_concierge_button")
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp)) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("WORKVAYA Smart Assistant", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("Ask for rides, food, plumbers, jobs, or freelancers in one tap.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
          }
          Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
      }
    }

    // More Consolidated Categories (Wellness, Freelance, Education, Healthcare, Events, Business)
    item {
      SectionHeader(
        title = "More Ways to Get Things Done",
        modifier = Modifier.padding(horizontal = 16.dp)
      )
    }
    items(moreCats) { cat ->
      CategoryWidePhotoRow(
        category = cat,
        onClick = { onOpenCategory(cat.id) },
        modifier = Modifier.padding(horizontal = 16.dp)
      )
    }

    // Urgent Hiring Highlights (Preserved Live Marketplace Data)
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
        items(jobs.filter { it.isUrgent }) { job ->
          WorkvayaCard(modifier = Modifier.width(268.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                StatusPill("URGENT", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Icons.Filled.Bolt)
                StatusPill(job.workType.label)
              }
              Text(job.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
              Text(job.employerName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(job.salaryText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("${job.vacancies} open", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              WorkvayaGradientButton(
                text = strings.applyNow.uppercase(),
                onClick = {
                  val ok = WorkvayaRepository.applyForJob(job, "Quick applied from Super-App Home.")
                  feedbackBanner = if (ok) "Applied to ${job.title}!" else "Already applied to ${job.title}."
                },
                modifier = Modifier.fillMaxWidth()
              )
            }
          }
        }
      }
    }

    // Nearby Services Preview
    item {
      SectionHeader(
        title = strings.nearbyServices,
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
              .size(48.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
          ) {
            Icon(Icons.Filled.Handyman, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(service.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(service.providerName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
              RatingBadge(rating = service.rating)
            }
            PriceText(amount = service.price, unit = service.pricingType)
          }
          Button(
            onClick = { selectedService = service },
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.height(48.dp)
          ) {
            Text(strings.bookNow)
          }
        }
      }
    }
  }
}
