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
  var scopeTab by remember { mutableIntStateOf(0) } // 0=All, 1=Jobs, 2=Services, 3=People, 4=Skills
  var remoteOnly by remember { mutableStateOf(false) }
  var verifiedOnly by remember { mutableStateOf(false) }
  var urgentOnly by remember { mutableStateOf(false) }
  var maxRadiusKm by remember { mutableIntStateOf(25) }

  var showCamera by remember { mutableStateOf(false) }
  var showVoice by remember { mutableStateOf(false) }
  var selectedService by remember { mutableStateOf<ServiceListing?>(null) }
  var reportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
  var toastMsg by remember { mutableStateOf("") }

  val jobs by WorkvayaRepository.jobs.collectAsState()
  val services by WorkvayaRepository.listings.collectAsState()
  val users by WorkvayaRepository.users.collectAsState()
  val projects by WorkvayaRepository.projects.collectAsState()
  val savedJobIds by WorkvayaRepository.savedJobIds.collectAsState()

  if (showCamera) CameraSearchDialog(onCategoryDetected = { searchQuery = it }, onDismiss = { showCamera = false })
  if (showVoice) VoiceSearchDialog(language = activeUser.language, onQuerySelected = { searchQuery = it }, onDismiss = { showVoice = false })
  selectedService?.let { svc ->
    CheckoutDialog(
      serviceTitle = svc.title,
      amount = svc.price,
      onDismiss = { selectedService = null },
      onPaymentSuccess = { _, method ->
        WorkvayaRepository.createBooking(svc, "2026-12-27", "10:00 AM", activeUser.location.fullLabel(), "Explore booking", method, method == "Quote")
        selectedService = null
        toastMsg = "Booked ${svc.title} successfully!"
      }
    )
  }
  reportTarget?.let { (type, title) ->
    ReportDialog(
      targetTitle = title,
      onSubmit = { reason ->
        WorkvayaRepository.submitReport(type, title.hashCode().toString(), title, reason)
        toastMsg = "Report submitted for safety review."
      },
      onDismiss = { reportTarget = null }
    )
  }

  val q = searchQuery.trim().lowercase()
  val stopWords = setOf("find", "a", "an", "the", "near", "me", "for", "within", "km", "work", "job", "jobs", "book", "this", "evening", "tomorrow")
  val keywords = q.split(" ", ",", ".").map { it.trim() }.filter { it.length >= 2 && it !in stopWords }
  val nlpRemote = q.contains("remote")
  val nlpUrgent = q.contains("tomorrow") || q.contains("urgent") || q.contains("today")

  fun matchesText(haystack: String): Boolean {
    if (keywords.isEmpty()) return q.isBlank() || haystack.contains(q, true)
    return keywords.any { haystack.contains(it, true) }
  }

  val filteredJobs = jobs.filter {
    val hay = "${it.title} ${it.category.displayName} ${it.description} ${it.requiredSkills.joinToString(" ")} ${it.workType.label} ${it.workMode.label}"
    matchesText(hay) &&
      ((!remoteOnly && !nlpRemote) || it.workMode == WorkMode.REMOTE) &&
      (!verifiedOnly || it.employerVerified) &&
      ((!urgentOnly && !nlpUrgent) || it.isUrgent) &&
      (it.workMode == WorkMode.REMOTE || it.distanceKm <= maxRadiusKm)
  }
  val filteredServices = services.filter {
    val hay = "${it.title} ${it.category.displayName} ${it.description}"
    matchesText(hay) &&
      (!verifiedOnly || it.providerVerified) &&
      (it.distanceKm == 0.0 || it.distanceKm <= maxRadiusKm)
  }
  val filteredPeople = users.filter {
    val hay = "${it.name} ${it.headline} ${it.skills.joinToString(" ") { s -> s.name }}"
    matchesText(hay) &&
      (!verifiedOnly || it.isVerified)
  }
  val filteredProjects = projects.filter {
    val hay = "${it.title} ${it.category} ${it.description} ${it.requiredSkills.joinToString(" ")}"
    matchesText(hay)
  }
  val matchedCategories = remember(searchQuery) { SuperAppCatalog.searchIntent(searchQuery) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          brush = com.example.ui.theme.WorkvayaHeaderGradient,
          shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
        )
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.tabExplore, style = MaterialTheme.typography.headlineMedium, color = androidx.compose.ui.graphics.Color.White)
        StatusPill(
          "Within ${maxRadiusKm} km",
          containerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f),
          contentColor = androidx.compose.ui.graphics.Color.White,
          icon = Icons.Filled.NearMe
        )
      }

      // Universal Search Bar inside white rounded surface
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text(strings.searchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = {
          Row {
            IconButton(onClick = { showVoice = true }) { Icon(Icons.Filled.Mic, contentDescription = "Voice search", tint = MaterialTheme.colorScheme.primary) }
            IconButton(onClick = { showCamera = true }) { Icon(Icons.Filled.CameraAlt, contentDescription = "Camera search", tint = MaterialTheme.colorScheme.secondary) }
          }
        },
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = androidx.compose.ui.graphics.Color.White,
          unfocusedContainerColor = androidx.compose.ui.graphics.Color.White,
          focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
          unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent
        ),
        modifier = Modifier.fillMaxWidth().testTag("explore_search_field"),
        shape = RoundedCornerShape(16.dp),
        singleLine = true
      )
    }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

    // Scope Tabs
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      val tabs = listOf("All", "Jobs (${filteredJobs.size})", "Services (${filteredServices.size})", "Workers (${filteredPeople.size})", "Projects (${filteredProjects.size})")
      items(tabs.size) { idx ->
        FilterChip(
          selected = scopeTab == idx,
          onClick = { scopeTab = idx },
          label = { Text(tabs[idx]) },
          modifier = Modifier.heightIn(min = 48.dp)
        )
      }
    }

    // Filter Chips Row
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      item {
        FilterChip(
          selected = verifiedOnly,
          onClick = { verifiedOnly = !verifiedOnly },
          leadingIcon = { Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text("Verified") },
          modifier = Modifier.heightIn(min = 48.dp)
        )
      }
      item {
        FilterChip(
          selected = remoteOnly,
          onClick = { remoteOnly = !remoteOnly },
          label = { Text("Remote") },
          modifier = Modifier.heightIn(min = 48.dp)
        )
      }
      item {
        FilterChip(
          selected = urgentOnly,
          onClick = { urgentOnly = !urgentOnly },
          label = { Text("Urgent") },
          modifier = Modifier.heightIn(min = 48.dp)
        )
      }
      item {
        FilterChip(
          selected = maxRadiusKm == 5,
          onClick = { maxRadiusKm = if (maxRadiusKm == 5) 25 else 5 },
          label = { Text("≤ 5 km") },
          modifier = Modifier.heightIn(min = 48.dp)
        )
      }
    }

    if (toastMsg.isNotEmpty()) {
      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(toastMsg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
          IconButton(onClick = { toastMsg = "" }) { Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(16.dp)) }
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxWidth().weight(1f),
      contentPadding = PaddingValues(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      if ((scopeTab == 0 || searchQuery.isNotBlank()) && matchedCategories.isNotEmpty()) {
        item {
          SectionHeader(
            if (searchQuery.isBlank()) "Explore All 14 Categories"
            else "Matching Categories (${matchedCategories.size})"
          )
        }
        items(matchedCategories.take(if (searchQuery.isBlank()) 4 else 6), key = { "exp_cat_${it.id}" }) { cat ->
          CategoryWidePhotoRow(
            category = cat,
            onClick = { onOpenCategory(cat.id) }
          )
        }
      }

      if (scopeTab == 0 || scopeTab == 1) {
        if (filteredJobs.isNotEmpty()) {
          item { SectionHeader("Jobs & Opportunities (${filteredJobs.size})") }
          items(filteredJobs) { job ->
            val saved = savedJobIds.contains(job.id)
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(job.title, style = MaterialTheme.typography.titleSmall)
                    Text("${job.employerName} • ${job.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Row {
                    IconButton(onClick = { WorkvayaRepository.toggleSaveJob(job.id) }) {
                      Icon(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, contentDescription = "Save")
                    }
                    IconButton(onClick = { reportTarget = "JOB" to job.title }) {
                      Icon(Icons.Filled.Flag, contentDescription = "Report", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                }
                Text(job.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  StatusPill(job.category.displayName)
                  StatusPill(job.workType.label)
                  if (job.isUrgent) StatusPill("Urgent", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text(job.salaryText, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                  Button(
                    onClick = {
                      val ok = WorkvayaRepository.applyForJob(job, "Applied from Explore search.")
                      toastMsg = if (ok) "Applied to ${job.title}" else "Already applied."
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                  ) { Text(strings.applyNow) }
                }
              }
            }
          }
        }
      }

      if (scopeTab == 0 || scopeTab == 2) {
        if (filteredServices.isNotEmpty()) {
          item { SectionHeader("Local Services (${filteredServices.size})") }
          items(filteredServices) { svc ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                  Icon(Icons.Filled.Handyman, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(svc.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("${svc.category.displayName} • ${svc.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text("₹${String.format("%.0f", svc.price)} (${svc.pricingType}) • ★ ${svc.rating}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Button(onClick = { selectedService = svc }, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp)) {
                  Text(strings.bookNow)
                }
              }
            }
          }
        }
      }

      if (scopeTab == 0 || scopeTab == 3) {
        if (filteredPeople.isNotEmpty()) {
          item { SectionHeader("Workers & Freelancers (${filteredPeople.size})") }
          items(filteredPeople) { p ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                  Text(p.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall)
                    if (p.isVerified) VerifiedBadge("Verified")
                  }
                  Text(p.headline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("${p.workVayaId} • ★ ${p.rating}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
              }
            }
          }
        }
      }

      if (scopeTab == 0 || scopeTab == 4) {
        if (filteredProjects.isNotEmpty()) {
          item { SectionHeader("Freelance Projects (${filteredProjects.size})") }
          items(filteredProjects) { p ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text(p.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                  StatusPill(p.budgetText)
                }
                Text("${p.clientName} • ${p.duration} • ${p.proposalsCount} proposals", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(p.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  p.requiredSkills.take(3).forEach { sk -> StatusPill(sk) }
                }
                Button(
                  onClick = {
                    val ok = WorkvayaRepository.submitProposal(p, p.budgetText, "Submitted via WORKVAYA 2.0 Explore.")
                    toastMsg = if (ok) "Proposal sent to ${p.clientName}!" else "Proposal already submitted."
                  },
                  modifier = Modifier.fillMaxWidth().height(48.dp),
                  shape = RoundedCornerShape(12.dp)
                ) {
                  Text("Submit Proposal")
                }
              }
            }
          }
        }
      }

      val hasResults = when (scopeTab) {
        1 -> filteredJobs.isNotEmpty()
        2 -> filteredServices.isNotEmpty()
        3 -> filteredPeople.isNotEmpty()
        4 -> filteredProjects.isNotEmpty()
        else -> matchedCategories.isNotEmpty() || filteredJobs.isNotEmpty() || filteredServices.isNotEmpty() || filteredPeople.isNotEmpty() || filteredProjects.isNotEmpty()
      }
      if (!hasResults) {
        item {
          EmptyStateView(
            icon = Icons.Filled.SearchOff,
            title = "No matches found",
            message = "Try a broader keyword, reset filters, or expand your distance radius.",
            actionLabel = "Clear Filters",
            onAction = {
              searchQuery = ""
              remoteOnly = false
              verifiedOnly = false
              urgentOnly = false
              maxRadiusKm = 25
            }
          )
        }
      }
    }
    }
  }
}
