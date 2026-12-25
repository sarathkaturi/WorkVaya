package com.example.ui.customer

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
import androidx.compose.ui.window.Dialog
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*

@Composable
fun WorkScreen(viewModel: AuthViewModel) {
  val user by viewModel.currentUser.collectAsState()
  val activeUser = user ?: return
  val strings = AppStrings.forLanguage(activeUser.language)

  val applications by WorkvayaRepository.applications.collectAsState()
  val bookings by WorkvayaRepository.bookings.collectAsState()
  val jobs by WorkvayaRepository.jobs.collectAsState()
  val listings by WorkvayaRepository.listings.collectAsState()
  val courses by WorkvayaRepository.courses.collectAsState()
  val attendance by WorkvayaRepository.attendance.collectAsState()

  var activeSection by remember {
    mutableIntStateOf(
      when (activeUser.activeRole) {
        UserRole.PARTNER -> if (activeUser.partnerCapabilities.contains("Employer")) 2 else 1
        UserRole.CUSTOMER -> 0
        UserRole.PLATFORM_STAFF -> 2
      }
    )
  }

  var showPostJobDialog by remember { mutableStateOf(false) }
  var showAddServiceDialog by remember { mutableStateOf(false) }
  var invoiceBooking by remember { mutableStateOf<Booking?>(null) }
  var reviewBooking by remember { mutableStateOf<Booking?>(null) }
  var toastMsg by remember { mutableStateOf("") }

  invoiceBooking?.let { InvoiceDialog(booking = it, onDismiss = { invoiceBooking = null }) }
  reviewBooking?.let { b ->
    ReviewSubmissionDialog(
      title = b.serviceTitle,
      onSubmit = { stars, comment ->
        WorkvayaRepository.submitReview(b.id, stars, comment)
        toastMsg = "Review submitted! Thank you."
        reviewBooking = null
      },
      onDismiss = { reviewBooking = null }
    )
  }
  if (showPostJobDialog) {
    PostJobDialog(
      onPost = { title, cat, desc, skills, salary, mode, type, urgent ->
        WorkvayaRepository.postJob(title, cat, desc, skills, salary, "Monthly", mode, type, 2, urgent)
        showPostJobDialog = false
        toastMsg = "Job published live!"
      },
      onDismiss = { showPostJobDialog = false }
    )
  }
  if (showAddServiceDialog) {
    AddServiceDialog(
      onAdd = { title, cat, desc, price, pricingType ->
        WorkvayaRepository.addServiceListing(title, cat, desc, price, pricingType)
        showAddServiceDialog = false
        toastMsg = "Service listed!"
      },
      onDismiss = { showAddServiceDialog = false }
    )
  }

  val sections = listOf("Applications", "Bookings", "Employer Hub", "Skills & Learn", "Attendance")

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          brush = com.example.ui.theme.WorkvayaHeaderGradient,
          shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
        )
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(strings.tabWork, style = MaterialTheme.typography.headlineMedium, color = androidx.compose.ui.graphics.Color.White)
        Text("Active role: ${activeUser.activeRole.displayName}", style = MaterialTheme.typography.bodySmall, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f))
      }
      if (activeSection == 2) {
        WorkvayaWhitePillButton(text = strings.postJob, onClick = { showPostJobDialog = true }, modifier = Modifier.testTag("post_job_button"))
      } else if (activeSection == 1 && activeUser.activeRole == UserRole.PARTNER) {
        WorkvayaWhitePillButton(text = "Add Service", onClick = { showAddServiceDialog = true })
      }
    }

    Column(
      modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(sections.size) { idx ->
        FilterChip(
          selected = activeSection == idx,
          onClick = { activeSection = idx },
          label = { Text(sections[idx]) },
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
      when (activeSection) {
        0 -> {
          item { SectionHeader("7-Stage Application Tracker (${applications.size})") }
          items(applications) { app ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(app.jobTitle, style = MaterialTheme.typography.titleSmall)
                    Text("${app.employerName} • Applied ${app.appliedDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  StatusPill(app.stage.label)
                }
                ApplicationTimeline(stage = app.stage)
                if (app.interviewDate.isNotBlank()) {
                  Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Filled.Event, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                      Text("Interview: ${app.interviewDate}", style = MaterialTheme.typography.bodySmall)
                    }
                  }
                }
              }
            }
          }
        }
        1 -> {
          item { SectionHeader("Service Bookings & Quotations (${bookings.size})") }
          items(bookings) { b ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(b.serviceTitle, style = MaterialTheme.typography.titleSmall)
                    Text("${b.providerName} • ${b.date} at ${b.time}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  StatusPill(b.status.label)
                }
                BookingTimeline(status = b.status)
                Text("Address: ${b.address}", style = MaterialTheme.typography.bodySmall)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  PriceText(amount = b.amount, unit = b.paymentMethod)
                  TextButton(onClick = { invoiceBooking = b }) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (b.isQuotationRequest) "Quote" else "Invoice")
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  if (b.status == BookingStatus.SCHEDULED || b.status == BookingStatus.ACCEPTED) {
                    OutlinedButton(
                      onClick = { WorkvayaRepository.updateBookingStatus(b.id, BookingStatus.PROVIDER_ARRIVING) },
                      modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("On The Way") }
                  }
                  if (b.status == BookingStatus.PROVIDER_ARRIVING) {
                    OutlinedButton(
                      onClick = { WorkvayaRepository.updateBookingStatus(b.id, BookingStatus.IN_PROGRESS) },
                      modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Start Job") }
                  }
                  if (b.status == BookingStatus.IN_PROGRESS) {
                    Button(
                      onClick = { WorkvayaRepository.updateBookingStatus(b.id, BookingStatus.COMPLETED) },
                      modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Complete") }
                  }
                  if (b.status == BookingStatus.COMPLETED && b.reviewRating == null) {
                    Button(
                      onClick = { reviewBooking = b },
                      modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Leave Review") }
                  }
                  if (b.status == BookingStatus.COMPLETED || b.status == BookingStatus.REVIEWED) {
                    OutlinedButton(
                      onClick = {
                        val rebooked = WorkvayaRepository.rebookService(b)
                        toastMsg = if (rebooked != null) "One-Tap Rebooked ${b.serviceTitle}!" else "Unable to rebook."
                      },
                      modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                      Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Rebook")
                    }
                  }
                }
                b.reviewRating?.let { stars ->
                  Text("Your Review: ${"★".repeat(stars)} — ${b.reviewText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                }
              }
            }
          }
          item { SectionHeader("My Listed Services (${listings.size})") }
          items(listings.take(3)) { s ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(s.title, style = MaterialTheme.typography.titleSmall)
                  Text("${s.category.displayName} • ₹${s.price.toInt()} (${s.pricingType})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                VerifiedBadge("Active")
              }
            }
          }
        }
        2 -> {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              SectionHeader("Employer Hiring Pipeline (${jobs.size} Jobs)", modifier = Modifier.weight(1f))
            }
          }
          items(jobs.take(4)) { j ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text(j.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                  StatusPill(j.status)
                }
                Text("${j.applicantCount} applicants • ${j.vacancies} vacancies • ${j.salaryText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = { WorkvayaRepository.updateJobStatus(j.id, if (j.status == "PUBLISHED") "PAUSED" else "PUBLISHED") },
                    modifier = Modifier.weight(1f).height(48.dp)
                  ) { Text(if (j.status == "PUBLISHED") "Pause" else "Publish") }
                  OutlinedButton(
                    onClick = { WorkvayaRepository.updateJobStatus(j.id, "CLOSED") },
                    modifier = Modifier.weight(1f).height(48.dp)
                  ) { Text("Close") }
                }
              }
            }
          }
          item { SectionHeader("Shortlist & Interview Applicants") }
          items(applications) { app ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${app.applicantName} (${app.applicantWorkVayaId})", style = MaterialTheme.typography.titleSmall)
                Text("${app.jobTitle} • Stage: ${app.stage.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  OutlinedButton(onClick = { WorkvayaRepository.updateApplicationStage(app.id, ApplicationStage.SHORTLISTED) }, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Shortlist", maxLines = 1)
                  }
                  OutlinedButton(onClick = { WorkvayaRepository.updateApplicationStage(app.id, ApplicationStage.INTERVIEW_SCHEDULED, "26 Dec 2026, 3:00 PM") }, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Interview", maxLines = 1)
                  }
                  Button(onClick = { WorkvayaRepository.updateApplicationStage(app.id, ApplicationStage.HIRED) }, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Hire", maxLines = 1)
                  }
                }
              }
            }
          }
        }
        3 -> {
          item { SectionHeader("Skills & Learning Ecosystem") }
          items(courses) { c ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text(c.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                  StatusPill(if (c.certificateIssued) "Certified" else if (c.price == 0.0) "FREE" else "₹${c.price.toInt()}")
                }
                Text("${c.instructor} • ${c.category} • ${c.duration} • ★ ${c.rating}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (c.isEnrolled) {
                  LinearProgressIndicator(progress = { c.progressPercent / 100f }, modifier = Modifier.fillMaxWidth().height(7.dp))
                  Text("Progress: ${c.progressPercent}%", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                  onClick = {
                    WorkvayaRepository.enrollOrProgressCourse(c.id)
                    toastMsg = "Updated progress for ${c.title}"
                  },
                  modifier = Modifier.fillMaxWidth().height(48.dp),
                  shape = RoundedCornerShape(12.dp)
                ) {
                  Text(when {
                    c.certificateIssued -> "Added to Skill Passport"
                    c.isEnrolled -> "Complete Next Module"
                    else -> "Enroll & Learn"
                  })
                }
              }
            }
          }
        }
        4 -> {
          item {
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Work Attendance & Timesheets", style = MaterialTheme.typography.titleSmall)
                  Text("Log daily shifts & track approved hours.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                  onClick = {
                    WorkvayaRepository.checkInAttendance("Daily Shift • ${activeUser.location.cityOrVillage}")
                    toastMsg = "Checked in successfully!"
                  },
                  modifier = Modifier.height(48.dp),
                  shape = RoundedCornerShape(12.dp)
                ) { Text("Check In") }
              }
            }
          }
          items(attendance) { rec ->
            WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(rec.jobTitle, style = MaterialTheme.typography.titleSmall)
                  Text("${rec.date} • ${rec.checkIn} - ${rec.checkOut}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                  StatusPill(rec.status)
                  if (rec.hoursWorked > 0) Text("${rec.hoursWorked} hrs", style = MaterialTheme.typography.labelSmall)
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

@Composable
private fun PostJobDialog(
  onPost: (String, JobCategory, String, List<String>, String, WorkMode, WorkType, Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  var title by remember { mutableStateOf("") }
  var desc by remember { mutableStateOf("") }
  var salary by remember { mutableStateOf("₹25,000 / mo") }
  var skills by remember { mutableStateOf("Electrical, Safety") }
  var urgent by remember { mutableStateOf(true) }
  var mode by remember { mutableStateOf(WorkMode.ONSITE) }
  var type by remember { mutableStateOf(WorkType.FULL_TIME) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Post a New Job", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Job Title *") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Requirements & Description") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        OutlinedTextField(value = salary, onValueChange = { salary = it }, label = { Text("Salary / Payment") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("Skills (comma-separated)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          WorkMode.entries.forEach { m ->
            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) }, modifier = Modifier.heightIn(min = 48.dp))
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = urgent, onCheckedChange = { urgent = it })
          Text("Mark as Urgent Hiring", style = MaterialTheme.typography.bodyMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
          Button(
            onClick = {
              if (title.isNotBlank()) {
                onPost(title, JobCategory.ELECTRICAL, desc.ifBlank { "Hiring verified skilled professionals." }, skills.split(","), salary, mode, type, urgent)
              }
            },
            modifier = Modifier.weight(1f).height(48.dp)
          ) { Text("Publish") }
        }
      }
    }
  }
}

@Composable
private fun AddServiceDialog(
  onAdd: (String, ServiceCategory, String, Double, String) -> Unit,
  onDismiss: () -> Unit
) {
  var title by remember { mutableStateOf("") }
  var desc by remember { mutableStateOf("") }
  var price by remember { mutableStateOf("599") }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Add Service Listing", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Service Title *") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        OutlinedTextField(value = price, onValueChange = { price = it.filter { c -> c.isDigit() } }, label = { Text("Charge (₹)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
          Button(
            onClick = {
              if (title.isNotBlank()) {
                onAdd(title, ServiceCategory.HOME_SERVICES, desc.ifBlank { "Verified doorstep service." }, price.toDoubleOrNull() ?: 499.0, "Fixed")
              }
            },
            modifier = Modifier.weight(1f).height(48.dp)
          ) { Text("Add") }
        }
      }
    }
  }
}

@Composable
private fun ReviewSubmissionDialog(
  title: String,
  onSubmit: (Int, String) -> Unit,
  onDismiss: () -> Unit
) {
  var stars by remember { mutableIntStateOf(5) }
  var comment by remember { mutableStateOf("") }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Rate & Review", style = MaterialTheme.typography.titleLarge)
        Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          (1..5).forEach { i ->
            IconButton(onClick = { stars = i }) {
              Icon(
                if (i <= stars) Icons.Filled.Star else Icons.Filled.StarBorder,
                contentDescription = "$i stars",
                tint = MaterialTheme.colorScheme.secondary
              )
            }
          }
        }
        OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Share your experience") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
          Button(onClick = { onSubmit(stars, comment.ifBlank { "Great verified service!" }) }, modifier = Modifier.weight(1f).height(48.dp)) {
            Text("Submit")
          }
        }
      }
    }
  }
}
