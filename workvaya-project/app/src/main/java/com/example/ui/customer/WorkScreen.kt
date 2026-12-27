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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*

/**
 * Simplified Customer-only Work screen.
 * Shows My Applications (5 simple stages), My Bookings, Saved Jobs, and Skills.
 * Employer Hub and Attendance have been removed from customer accounts.
 */
@Composable
fun WorkScreen(viewModel: AuthViewModel) {
  val user by viewModel.currentUser.collectAsState()
  val activeUser = user ?: return

  val applications by WorkvayaRepository.applications.collectAsState()
  val bookings by WorkvayaRepository.bookings.collectAsState()
  val jobs by WorkvayaRepository.jobs.collectAsState()
  val savedJobIds by WorkvayaRepository.savedJobIds.collectAsState()
  val courses by WorkvayaRepository.courses.collectAsState()

  var activeSection by remember { mutableIntStateOf(0) }
  var invoiceBooking by remember { mutableStateOf<Booking?>(null) }
  var reviewBooking by remember { mutableStateOf<Booking?>(null) }
  var toastMsg by remember { mutableStateOf("") }

  invoiceBooking?.let { InvoiceDialog(booking = it, onDismiss = { invoiceBooking = null }) }
  reviewBooking?.let { b ->
    ReviewSubmissionDialog(
      title = b.serviceTitle,
      onSubmit = { stars, comment ->
        WorkvayaRepository.submitReview(b.id, stars, comment)
        toastMsg = "Thank you for your review!"
        reviewBooking = null
      },
      onDismiss = { reviewBooking = null }
    )
  }

  val savedJobs = remember(jobs, savedJobIds) { jobs.filter { savedJobIds.contains(it.id) } }
  val myBookings = remember(bookings, activeUser.id) {
    bookings.filter { it.customerId == activeUser.id }
  }
  val sections = listOf("My Applications", "My Bookings", "Saved Jobs", "Skills")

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
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
          Text("My Work", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
          Text(
            "Track your job applications, service bookings, and saved jobs",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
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

      LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        when (activeSection) {
          0 -> {
            if (applications.isEmpty()) {
              item {
                EmptyStateView(
                  icon = Icons.Filled.WorkOutline,
                  title = "No applications yet",
                  message = "Apply to jobs from Home or Explore to track your progress here."
                )
              }
            } else {
              items(applications, key = { it.id }) { app ->
                val customerStage = app.stage.toCustomerStage()
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(app.jobTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${app.employerName} • Applied ${app.appliedDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                      StatusPill(customerStage.label)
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
          }

          1 -> {
            if (myBookings.isEmpty()) {
              item {
                EmptyStateView(
                  icon = Icons.Filled.EventNote,
                  title = "No bookings yet",
                  message = "When you book a local service, track status and receipts here."
                )
              }
            } else {
              items(myBookings, key = { it.id }) { b ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(b.serviceTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${b.providerName} • ${b.date} at ${b.time}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                      StatusPill(b.status.label)
                    }
                    com.example.ui.common.WorkVayaDirectPay(b.id, b.status.name)
                    BookingTimeline(status = b.status)
                    Text("Address: ${b.address}", style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      PriceText(amount = b.amount, unit = b.paymentMethod)
                      TextButton(onClick = { invoiceBooking = b }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (b.isQuotationRequest) "Quote" else "Invoice")
                      }
                    }
                    BookingContactActionsRow(booking = b, isWorkerView = false)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      if (b.status == BookingStatus.COMPLETED && b.reviewRating == null) {
                        Button(
                          onClick = { reviewBooking = b },
                          modifier = Modifier.weight(1f).height(48.dp),
                          shape = RoundedCornerShape(12.dp)
                        ) { Text("Leave Review") }
                      }
                      if (b.status == BookingStatus.COMPLETED || b.status == BookingStatus.REVIEWED) {
                        OutlinedButton(
                          onClick = {
                            val rebooked = WorkvayaRepository.rebookService(b)
                            toastMsg = if (rebooked != null) "Rebooked ${b.serviceTitle}." else "Unable to rebook right now."
                          },
                          modifier = Modifier.weight(1f).height(48.dp),
                          shape = RoundedCornerShape(12.dp)
                        ) {
                          Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(modifier = Modifier.width(4.dp))
                          Text("Rebook")
                        }
                      }
                    }
                    b.reviewRating?.let { stars ->
                      Text("Your review: ${"★".repeat(stars)} — ${b.reviewText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                  }
                }
              }
            }
          }

          2 -> {
            if (savedJobs.isEmpty()) {
              item {
                EmptyStateView(
                  icon = Icons.Filled.BookmarkBorder,
                  title = "No saved jobs",
                  message = "Bookmark jobs in Explore so you can review and apply later."
                )
              }
            } else {
              items(savedJobs, key = { it.id }) { job ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(job.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${job.employerName} • ${job.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                      IconButton(onClick = { WorkvayaRepository.toggleSaveJob(job.id) }) {
                        Icon(Icons.Filled.BookmarkRemove, contentDescription = "Remove saved job")
                      }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Text(job.salaryText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                      Button(
                        onClick = {
                          val ok = WorkvayaRepository.applyForJob(job, "Applied from Saved Jobs.")
                          toastMsg = if (ok) "Applied to ${job.title}." else "Already applied."
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                      ) { Text("Apply") }
                    }
                  }
                }
              }
            }
          }

          3 -> {
            if (courses.isEmpty()) {
              item {
                EmptyStateView(
                  icon = Icons.Filled.School,
                  title = "No skills courses available",
                  message = "Optional learning courses will appear here when published."
                )
              }
            } else {
              items(courses, key = { it.id }) { c ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Text(c.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                      StatusPill(if (c.price == 0.0) "Free" else "₹${c.price.toInt()}")
                    }
                    Text("${c.instructor} • ${c.category} • ${c.duration}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (c.isEnrolled) {
                      LinearProgressIndicator(progress = { c.progressPercent / 100f }, modifier = Modifier.fillMaxWidth().height(6.dp))
                      Text("Progress: ${c.progressPercent}%", style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                      onClick = {
                        WorkvayaRepository.enrollOrProgressCourse(c.id)
                        toastMsg = "Updated progress for ${c.title}."
                      },
                      modifier = Modifier.fillMaxWidth().height(48.dp),
                      shape = RoundedCornerShape(12.dp)
                    ) {
                      Text(if (c.isEnrolled) "Continue" else "Start Learning")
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
        OutlinedTextField(
          value = comment,
          onValueChange = { comment = it },
          label = { Text("Share your experience") },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
          Button(onClick = { onSubmit(stars, comment.ifBlank { "Service completed." }) }, modifier = Modifier.weight(1f).height(48.dp)) {
            Text("Submit")
          }
        }
      }
    }
  }
}
