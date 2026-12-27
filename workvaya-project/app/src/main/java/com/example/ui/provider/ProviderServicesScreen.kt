package com.example.ui.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.HomeRepairService
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.media.MediaPurpose
import com.example.data.media.MediaVisibility
import com.example.data.media.MediaUploadState
import com.example.data.media.WorkvayaMediaManager
import com.example.data.model.ServiceCategory
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.EmptyStateView
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.example.ui.common.WorkvayaMediaPicker
import java.io.File

@Composable
fun ProviderServicesScreen(viewModel: AuthViewModel) {
  val listings by WorkvayaRepository.listings.collectAsState()
  val activeUser = viewModel.currentUser.collectAsState().value ?: return
  var showAddDialog by remember { mutableStateOf(false) }

  val myListings = remember(listings, activeUser.id) {
    listings.filter { it.providerId == activeUser.id }
      .ifEmpty { if (viewModel.isDemoMode.value) listings else emptyList() }
  }

  if (showAddDialog) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(com.example.data.model.ServiceCategory.HOME_SERVICES) }
    var expandedCategory by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var processingPhotos by remember { mutableStateOf(false) }
    val draftEntityRef = remember { "service_draft:${java.util.UUID.randomUUID()}" }
    val attachments by WorkvayaMediaManager.attachments.collectAsState()
    val photos = attachments.filter { it.entityRef == draftEntityRef && it.purpose == MediaPurpose.PRODUCT_LISTING }
    val photoWarning = when {
      processingPhotos || photos.any { it.uploadState == MediaUploadState.UPLOADING } ->
        "Wait for your photos to finish uploading."
      photos.any { it.uploadState != MediaUploadState.UPLOADED || it.remoteMediaId.isNullOrBlank() } ->
        "Photo upload incomplete. Retry the upload or remove the photo to continue."
      photos.any { it.visibility != MediaVisibility.PUBLIC_PROFILE } ->
        "Only public photos can appear on a service. Remove private photos or change their visibility."
      else -> null
    }
    val serviceMediaIds = photos.mapNotNull { it.remoteMediaId }
    val activeUserId = WorkvayaRepository.currentUser.collectAsState().value?.id ?: "u_provider"
    val scope = rememberCoroutineScope()

    Dialog(onDismissRequest = { showAddDialog = false }) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.padding(20.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Text("Publish Service", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Service name *") },
            modifier = Modifier.fillMaxWidth().testTag("service_name_input"),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
          )
          OutlinedTextField(description,{description=it.take(500)},label={Text("Service description")},modifier=Modifier.fillMaxWidth())
          OutlinedTextField(
            value = priceText,
            onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text("Service cost in INR (₹) *") },
            modifier = Modifier.fillMaxWidth().testTag("service_price_input"),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
          )
          OutlinedTextField(
            value = durationText,
            onValueChange = { durationText = it },
            label = { Text("Estimated service duration (e.g. 45 mins / 2 hours) *") },
            modifier = Modifier.fillMaxWidth().testTag("service_duration_input"),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
          )
          Box {
            OutlinedButton(onClick = { expandedCategory = true }) { Text(category.displayName) }
            DropdownMenu(expanded = expandedCategory, onDismissRequest = { expandedCategory = false }) {
              com.example.data.model.ServiceCategory.entries.forEach { entry ->
                DropdownMenuItem(text = { Text(entry.displayName) }, onClick = { category = entry; expandedCategory = false })
              }
            }
          }
          if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showAddDialog = false }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
            Button(
              enabled = !busy && title.isNotBlank() && (priceText.toDoubleOrNull() ?: 0.0) > 0.0 && durationText.isNotBlank(),
              onClick = {
                busy = true
                scope.launch {
                  val result = WorkvayaRepository.publishService(title, priceText.toDoubleOrNull() ?: 0.0, durationText, category, emptyList(), description)
                  busy = false
                  if (result.isSuccess) showAddDialog = false
                  else error = result.exceptionOrNull()?.message ?: "Unable to publish service."
                }
              },
              modifier = Modifier.weight(1f).height(48.dp).testTag("publish_service_button")
            ) { Text("Publish Service") }
          }
        }
      }
    }
  }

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
        Row(
          modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("My Services", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("${myListings.size} active listing(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Button(onClick = { showAddDialog = true }, modifier = Modifier.height(48.dp), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add")
          }
        }
      }

      if (myListings.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp)) {
          EmptyStateView(
            icon = Icons.Filled.HomeRepairService,
            title = "No services available in your area yet.",
            message = "Publish your first service so nearby customers can book you.",
            actionLabel = "Add Service",
            onAction = { showAddDialog = true }
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          items(myListings, key = { it.id }) { listing ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(listing.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(listing.category.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text("₹${String.format("%.0f", listing.price)} (${listing.pricingType})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                  StatusPill("Active")
                }
              }
            }
          }
        }
      }
    }
  }
}
