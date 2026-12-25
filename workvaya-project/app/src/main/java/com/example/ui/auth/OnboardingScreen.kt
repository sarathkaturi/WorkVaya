package com.example.ui.auth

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import androidx.compose.ui.graphics.Color
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.example.ui.common.WorkvayaGradientButton
import com.example.ui.common.roleIcon
import com.example.ui.theme.WorkvayaHeaderGradient

/**
 * Mandatory 6-step onboarding flow. Main dashboard stays locked until
 * required profile, location, roles, and skills setup are submitted.
 */
@Composable
fun OnboardingScreen(
  viewModel: AuthViewModel,
  user: User,
  onComplete: () -> Unit,
  onSignOut: () -> Unit
) {
  var step by remember { mutableIntStateOf(0) } // 0..5
  val totalSteps = 6

  var language by remember { mutableStateOf(user.language) }
  var state by remember { mutableStateOf(user.location.state.ifBlank { "Telangana" }) }
  var district by remember { mutableStateOf(user.location.district.ifBlank { "Hyderabad" }) }
  var city by remember { mutableStateOf(user.location.cityOrVillage.ifBlank { "Hyderabad" }) }
  var mandal by remember { mutableStateOf(user.location.mandalOrTaluk) }
  var pin by remember { mutableStateOf(user.location.pinCode) }
  var showStates by remember { mutableStateOf(false) }

  var selectedRoles by remember { mutableStateOf(if (user.roles.isEmpty()) listOf(UserRole.CUSTOMER) else user.roles.filter { it != UserRole.PLATFORM_STAFF }.ifEmpty { listOf(UserRole.CUSTOMER) }) }
  var fullName by remember { mutableStateOf(user.name) }
  var email by remember { mutableStateOf(user.email) }
  var headline by remember { mutableStateOf(user.headline) }
  var education by remember { mutableStateOf(user.education) }
  var experience by remember { mutableStateOf(user.experienceSummary) }
  var expectedSalary by remember { mutableStateOf(user.expectedSalary) }
  var companyName by remember { mutableStateOf(user.companyName) }
  var skillInput by remember { mutableStateOf("Electrical, Plumbing") }
  var idConsent by remember { mutableStateOf(false) }

  val stepTitles = listOf("Language", "Location", "Choose Roles", "Profile & Skills", "Eligibility", "Final Review")

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(WorkvayaHeaderGradient)
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Step ${step + 1} of $totalSteps", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f))
            Text(stepTitles[step], style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
            Text("WorkVaya ID: ${user.workVayaId}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
          }
          TextButton(onClick = onSignOut) { Text("Sign Out", color = Color.White) }
        }
        LinearProgressIndicator(
          progress = { (step + 1) / totalSteps.toFloat() },
          modifier = Modifier.fillMaxWidth().height(7.dp),
          color = Color.White,
          trackColor = Color.White.copy(alpha = 0.25f)
        )
      }

      Surface(
        modifier = Modifier.fillMaxWidth().weight(1f),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        color = MaterialTheme.colorScheme.surface
      ) {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      when (step) {
        0 -> {
          Text("Select your preferred language (applies everywhere in the app).", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          AppLanguage.entries.forEach { lang ->
            val selected = lang == language
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth().clickable { language = lang }
            ) {
              Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${lang.nativeName}  (${lang.displayName})", style = MaterialTheme.typography.titleSmall)
                if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              }
            }
          }
        }
        1 -> {
          Text("India — All 28 States & 8 Union Territories", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          OutlinedButton(onClick = { showStates = !showStates }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(state, modifier = Modifier.weight(1f))
            Icon(if (showStates) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
          }
          if (showStates) {
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              LazyColumn(modifier = Modifier.height(180.dp).padding(6.dp)) {
                items(IndiaLocations.allStates) { s ->
                  Text(
                    s,
                    modifier = Modifier.fillMaxWidth().clickable {
                      state = s
                      district = IndiaLocations.districtsFor(s).firstOrNull().orEmpty()
                      city = district
                      showStates = false
                    }.padding(12.dp)
                  )
                }
              }
            }
          }
          OutlinedTextField(value = district, onValueChange = { district = it }, label = { Text("District") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
          OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City / Town / Village") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = mandal, onValueChange = { mandal = it }, label = { Text("Mandal / Taluk") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            OutlinedTextField(value = pin, onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6) }, label = { Text("PIN Code") }, modifier = Modifier.weight(0.8f), shape = RoundedCornerShape(12.dp))
          }
        }
        2 -> {
          Text("Choose Customer, Partner, or both for your single WorkVaya account. Platform Staff access is restricted.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          UserRole.entries.filter { it != UserRole.PLATFORM_STAFF }.forEach { role ->
            val checked = selectedRoles.contains(role)
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth().clickable {
                selectedRoles = if (checked && selectedRoles.size > 1) selectedRoles - role else (selectedRoles + role).distinct()
              }
            ) {
              Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(roleIcon(role), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                  Text(role.displayName, style = MaterialTheme.typography.titleSmall)
                  Text(role.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Checkbox(checked = checked, onCheckedChange = {
                  selectedRoles = if (!it && selectedRoles.size > 1) selectedRoles - role else (selectedRoles + role).distinct()
                })
              }
            }
          }
        }
        3 -> {
          OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
          OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
          OutlinedTextField(value = headline, onValueChange = { headline = it }, label = { Text("Professional Headline") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
          if (selectedRoles.contains(UserRole.PARTNER)) {
            OutlinedTextField(value = companyName, onValueChange = { companyName = it }, label = { Text("Company / Business Name") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
          }
          OutlinedTextField(value = skillInput, onValueChange = { skillInput = it }, label = { Text("Skills (comma-separated)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
          OutlinedTextField(value = education, onValueChange = { education = it }, label = { Text("Education (Optional)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
          OutlinedTextField(value = experience, onValueChange = { experience = it }, label = { Text("Experience Summary (Optional)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
          OutlinedTextField(value = expectedSalary, onValueChange = { expectedSalary = it }, label = { Text("Expected Salary / Rate (Optional)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        }
        4 -> {
          WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Text("Contact & Category Eligibility", style = MaterialTheme.typography.titleMedium)
              }
              Text("Phone Verified: ${if (user.phoneVerified) "Yes" else "Pending"}", style = MaterialTheme.typography.bodyMedium)
              Text(
                "WORKVAYA 2.0 does not require Aadhaar or government ID uploads during standard onboarding. Optional category credentials may be added later to publish restricted services.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Row(modifier = Modifier.fillMaxWidth().clickable { idConsent = !idConsent }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = idConsent, onCheckedChange = { idConsent = it })
                Text("Request provider category eligibility review (Optional)", style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }
        5 -> {
          val score = (if (fullName.isNotBlank()) 30 else 0) + (if (city.isNotBlank()) 20 else 0) + (if (selectedRoles.isNotEmpty()) 25 else 0) + (if (skillInput.isNotBlank()) 15 else 0) + (if (idConsent) 10 else 0)
          WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("Profile Readiness: $score%", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
              LinearProgressIndicator(progress = { score / 100f }, modifier = Modifier.fillMaxWidth().height(8.dp))
              Spacer(modifier = Modifier.height(6.dp))
              Text("Name: ${fullName.ifBlank { "Member" }}", style = MaterialTheme.typography.bodyMedium)
              Text("Language: ${language.nativeName}", style = MaterialTheme.typography.bodyMedium)
              Text("Location: $city, $state", style = MaterialTheme.typography.bodyMedium)
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                selectedRoles.take(3).forEach { StatusPill(text = it.shortLabel) }
              }
              Text("Skills: $skillInput", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) {
              OutlinedButton(
                onClick = { step -= 1 },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(999.dp)
              ) { Text("Back") }
            }
            WorkvayaGradientButton(
              text = if (step < totalSteps - 1) "NEXT" else "UNLOCK DASHBOARD",
              onClick = {
                if (step < totalSteps - 1) {
                  step += 1
                } else {
                  val skills = skillInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                  viewModel.completeOnboarding(
                    name = fullName.ifBlank { "WorkVaya Member" },
                    email = email,
                    language = language,
                    location = UserLocation("India", state, district, city, mandal, pin),
                    selectedRoles = selectedRoles,
                    headline = headline,
                    education = education,
                    experience = experience,
                    expectedSalary = expectedSalary,
                    companyName = companyName,
                    skills = skills,
                    verifyIdConsent = idConsent
                  )
                  onComplete()
                }
              },
              modifier = Modifier.weight(1.4f).testTag("onboarding_next_button")
            )
          }
        }
      }
    }
  }
}
