package com.example.ui.auth

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.*
import com.example.ui.common.LocationDetectResult
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.example.ui.common.WorkvayaGradientButton
import com.example.ui.common.detectCurrentLocationDetailed
import kotlinx.coroutines.launch

/**
 * Clean 5-step onboarding flow for new WORKVAYA members.
 * Every user starts as a Customer; Service Provider / Partner access
 * is requested separately for approval and Platform Staff is restricted.
 */
@Composable
fun OnboardingScreen(
  viewModel: AuthViewModel,
  user: User,
  onComplete: () -> Unit,
  onSignOut: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var step by remember { mutableIntStateOf(0) } // 0..4
  val totalSteps = 5

  var language by remember { mutableStateOf(user.language) }
  var state by remember { mutableStateOf(user.location.state) }
  var district by remember { mutableStateOf(user.location.district) }
  var city by remember { mutableStateOf(user.location.cityOrVillage) }
  var mandal by remember { mutableStateOf(user.location.mandalOrTaluk) }
  var pin by remember { mutableStateOf(user.location.pinCode) }
  var latitude by remember { mutableStateOf(user.location.latitude) }
  var longitude by remember { mutableStateOf(user.location.longitude) }
  var locationStatus by remember { mutableStateOf("") }
  var detectingLocation by remember { mutableStateOf(false) }
  var showStates by remember { mutableStateOf(false) }

  var requestPartnerReview by remember { mutableStateOf(false) }
  var fullName by remember { mutableStateOf(user.name) }
  var email by remember { mutableStateOf(user.email) }
  var headline by remember { mutableStateOf(user.headline) }
  var education by remember { mutableStateOf(user.education) }
  var experience by remember { mutableStateOf(user.experienceSummary) }
  var expectedSalary by remember { mutableStateOf(user.expectedSalary) }
  var companyName by remember { mutableStateOf(user.companyName) }
  var partnerCategory by remember { mutableStateOf("Home Services") }
  var skillInput by remember { mutableStateOf("") }

  fun fetchDeviceLocation() {
    detectingLocation = true
    locationStatus = ""
    scope.launch {
      when (val result = detectCurrentLocationDetailed(context)) {
        is LocationDetectResult.Success -> {
          val detected = result.location
          state = detected.state
          district = detected.district
          city = detected.cityOrVillage
          mandal = detected.mandalOrTaluk
          pin = detected.pinCode
          latitude = detected.latitude
          longitude = detected.longitude
          locationStatus = "Location detected. Please review and continue."
        }
        LocationDetectResult.PermissionDenied -> {
          locationStatus = "Location permission denied. You can choose your area manually."
        }
        LocationDetectResult.LocationServicesDisabled -> {
          locationStatus = "Device location services are off. Enable GPS in settings or select your area manually."
        }
        is LocationDetectResult.Unavailable -> {
          locationStatus = result.message
        }
      }
      detectingLocation = false
    }
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { results ->
    val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (granted) {
      fetchDeviceLocation()
    } else {
      locationStatus = "Location permission denied. You can choose your area manually."
    }
  }

  val stepTitles = listOf("Language", "Location", "Account Setup", "Profile", "Review")

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .navigationBarsPadding()
      .imePadding(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 560.dp)
        .padding(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Clean minimal header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            "Step ${step + 1} of $totalSteps",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
          )
          Text(
            stepTitles[step],
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
          )
          Text(
            "WORKVAYA ID: ${user.workVayaId}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        TextButton(
          onClick = onSignOut,
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Sign Out")
        }
      }

      LinearProgressIndicator(
        progress = { (step + 1) / totalSteps.toFloat() },
        modifier = Modifier.fillMaxWidth().height(6.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.primaryContainer
      )

      // Step body
      Column(
        modifier = Modifier
          .weight(1f)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        when (step) {
          0 -> {
            Text(
              "Choose your preferred language. You can change this anytime in Settings.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AppLanguage.entries.forEach { lang ->
              val selected = lang == language
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                  1.dp,
                  if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable { language = lang }
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text("${lang.nativeName}  (${lang.displayName})", style = MaterialTheme.typography.titleSmall)
                  if (selected) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                  }
                }
              }
            }
          }

          1 -> {
            Text(
              "Set your location to find relevant jobs and services near you. No city is selected until you confirm it.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
              onClick = {
                val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (fine || coarse) {
                  fetchDeviceLocation()
                } else {
                  locationPermissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                  )
                }
              },
              enabled = !detectingLocation,
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("onboarding_detect_location"),
              shape = RoundedCornerShape(12.dp)
            ) {
              if (detectingLocation) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Detecting location...")
              } else {
                Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Detect Current Location")
              }
            }

            if (locationStatus.isNotBlank()) {
              Text(
                locationStatus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
              )
            }

            var showFullPicker by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
              com.example.data.location.IndiaLgdRepository.ensureLoaded(context)
            }
            if (showFullPicker) {
              com.example.ui.common.LocationAndRadiusDialog(
                initialLocation = UserLocation(
                  country = "India",
                  state = state,
                  district = district,
                  cityOrVillage = city,
                  mandalOrTaluk = mandal,
                  pinCode = pin,
                  latitude = latitude,
                  longitude = longitude
                ),
                onSaveCustomerLocation = { updated, _ ->
                  state = updated.state
                  district = updated.district
                  city = updated.cityOrVillage
                  mandal = updated.mandalOrTaluk
                  pin = updated.pinCode
                  latitude = updated.latitude
                  longitude = updated.longitude
                  locationStatus = "Location confirmed from directory/map."
                },
                onDismiss = { showFullPicker = false }
              )
            }
            Button(
              onClick = { showFullPicker = true },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("onboarding_open_lgd_picker"),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Select via India Directory / PIN / Map")
            }

            OutlinedButton(
              onClick = { showStates = !showStates },
              modifier = Modifier.fillMaxWidth().height(48.dp),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(state.ifBlank { "Select State / UT" }, modifier = Modifier.weight(1f))
              Icon(if (showStates) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
            }

            if (showStates) {
              WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                LazyColumn(modifier = Modifier.height(180.dp).padding(6.dp)) {
                  items(IndiaLocations.allStates) { s ->
                    Text(
                      s,
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                          state = s
                          district = ""
                          city = ""
                          mandal = ""
                          latitude = null
                          longitude = null
                          showStates = false
                        }
                        .padding(12.dp)
                    )
                  }
                }
              }
            }

            OutlinedTextField(
              value = district,
              onValueChange = { district = it },
              label = { Text("District") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
            OutlinedTextField(
              value = city,
              onValueChange = { city = it },
              label = { Text("City / Town / Village") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = mandal,
                onValueChange = { mandal = it },
                label = { Text("Area / Mandal") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
              )
              OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6) },
                label = { Text("PIN Code") },
                modifier = Modifier.weight(0.8f),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
              )
            }
          }

          2 -> {
            Text(
              "New accounts start as Customer accounts. Platform Administrator accounts are reserved exclusively for authorized staff.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                  Text("Customer Account (Default)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  Text(
                    "Browse jobs, book trusted local services, order food & groceries, and manage your applications.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Icon(Icons.Filled.CheckCircle, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary)
              }
            }

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(
                1.dp,
                if (requestPartnerReview) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
              ),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { requestPartnerReview = !requestPartnerReview }
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Checkbox(
                  checked = requestPartnerReview,
                  onCheckedChange = { requestPartnerReview = it }
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    "I also want to offer services as a Worker / Service Provider",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                  )
                  Text(
                    "Worker mode activates automatically once your verified email, full name, profile photo, service location, and at least one skill are completed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }

            if (requestPartnerReview) {
              OutlinedTextField(
                value = companyName,
                onValueChange = { companyName = it },
                label = { Text("Business / Provider Name") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
              )
              OutlinedTextField(
                value = partnerCategory,
                onValueChange = { partnerCategory = it },
                label = { Text("Primary Service Category") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
              )
            }
          }

          3 -> {
            OutlinedTextField(
              value = fullName,
              onValueChange = { fullName = it },
              label = { Text("Full Name *") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
            OutlinedTextField(
              value = email,
              onValueChange = { email = it },
              label = { Text("Email Address") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
            OutlinedTextField(
              value = headline,
              onValueChange = { headline = it },
              label = { Text("Short Bio / Headline (Optional)") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
            OutlinedTextField(
              value = skillInput,
              onValueChange = { skillInput = it },
              label = { Text("Skills (comma-separated, optional)") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
            OutlinedTextField(
              value = education,
              onValueChange = { education = it },
              label = { Text("Education (Optional)") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
            OutlinedTextField(
              value = experience,
              onValueChange = { experience = it },
              label = { Text("Experience Summary (Optional)") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp)
            )
            OutlinedTextField(
              value = expectedSalary,
              onValueChange = { expectedSalary = it },
              label = { Text("Expected Salary / Rate (Optional)") },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              singleLine = true
            )
          }

          4 -> {
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Ready to get started", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ReviewRow("Name", fullName.ifBlank { "Member" })
                ReviewRow("Language", "${language.nativeName} (${language.displayName})")
                ReviewRow(
                  "Location",
                  UserLocation(
                    country = "India",
                    state = state,
                    district = district,
                    cityOrVillage = city,
                    mandalOrTaluk = mandal,
                    pinCode = pin
                  ).shortLabel()
                )
                ReviewRow("Account Type", "Customer")
                if (requestPartnerReview) {
                  StatusPill("Partner application: Pending approval")
                }
                if (skillInput.isNotBlank()) {
                  ReviewRow("Skills", skillInput)
                }
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (step > 0) {
          OutlinedButton(
            onClick = { step -= 1 },
            modifier = Modifier.weight(1f).height(50.dp),
            shape = RoundedCornerShape(999.dp)
          ) {
            Text("Back")
          }
        }
        WorkvayaGradientButton(
          text = if (step < totalSteps - 1) "NEXT" else "FINISH SETUP",
          onClick = {
            if (step < totalSteps - 1) {
              step += 1
            } else {
              val skills = skillInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
              val hasLocation = city.isNotBlank() || state.isNotBlank()
              viewModel.completeOnboarding(
                name = fullName.ifBlank { "WORKVAYA Member" },
                email = email,
                language = language,
                location = UserLocation(
                  country = "India",
                  state = state,
                  district = district,
                  cityOrVillage = city,
                  mandalOrTaluk = mandal,
                  pinCode = pin,
                  latitude = latitude,
                  longitude = longitude,
                  isConfirmed = hasLocation
                ),
                selectedRoles = listOf(UserRole.CUSTOMER),
                headline = headline,
                education = education,
                experience = experience,
                expectedSalary = expectedSalary,
                companyName = companyName,
                skills = skills,
                verifyIdConsent = requestPartnerReview
              )
              if (requestPartnerReview) {
                viewModel.applyAsPartner(
                  businessName = companyName.ifBlank { fullName.ifBlank { "Service Provider" } },
                  category = partnerCategory.ifBlank { "Home Services" },
                  experience = experience.ifBlank { "Applied during onboarding" }
                )
              }
              onComplete()
            }
          },
          modifier = Modifier.weight(1.4f).testTag("onboarding_next_button")
        )
      }
    }
  }
}

@Composable
private fun ReviewRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
  }
}
