package com.example.ui.employer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*
import com.example.ui.customer.ChatsScreen
import com.example.ui.customer.NotificationScreen
import com.example.ui.customer.SettingsScreen

/**
 * Focused Employer workspace showing job posting, posted jobs, applicant review,
 * chats, and profile — with compact role switcher beside the notification bell.
 */
@Composable
fun EmployerMainScreen(
  authViewModel: AuthViewModel,
  onLogout: () -> Unit
) {
  val user by authViewModel.currentUser.collectAsState()
  val activeUser = user ?: return
  val jobs by WorkvayaRepository.jobs.collectAsState()
  val applications by WorkvayaRepository.applications.collectAsState()
  val notifications by WorkvayaRepository.notifications.collectAsState()
  val unreadCount = notifications.count { !it.isRead }

  var selectedTab by remember { mutableIntStateOf(0) }
  var showNotifications by remember { mutableStateOf(false) }
  var showSettings by remember { mutableStateOf(false) }
  var showPostJobDialog by remember { mutableStateOf(false) }
  var feedbackMsg by remember { mutableStateOf("") }

  val myJobs = remember(jobs, activeUser.id) {
    jobs.filter { it.employerId == activeUser.id }
  }
  val myApplicants = remember(applications, myJobs) {
    val ids = myJobs.map { it.id }.toSet()
    applications.filter { it.jobId in ids || ids.isEmpty() }
  }

  if (showPostJobDialog) {
    EmployerPostJobDialog(
      defaultLocation = activeUser.location.publicAreaLabel(),
      onDismiss = { showPostJobDialog = false },
      onPost = { title, desc, salary, category, workType, _ ->
        WorkvayaRepository.postJob(
          title = title,
          category = category,
          description = desc,
          skills = emptyList(),
          salaryText = salary,
          paymentType = "Monthly",
          workMode = WorkMode.ONSITE,
          workType = workType,
          vacancies = 1,
          isUrgent = false
        )
        showPostJobDialog = false
        feedbackMsg = "Job posted: $title"
      }
    )
  }

  val labels = listOf("Dashboard", "Jobs", "Applicants", "Chats", "Profile")
  val activeIcons = listOf(Icons.Filled.Dashboard, Icons.Filled.PostAdd, Icons.Filled.Groups, Icons.Filled.Chat, Icons.Filled.Business)
  val inactiveIcons = listOf(Icons.Outlined.Dashboard, Icons.Outlined.PostAdd, Icons.Outlined.Groups, Icons.Outlined.ChatBubbleOutline, Icons.Outlined.Business)
  val hideChrome = showNotifications || showSettings

  Scaffold(
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    floatingActionButton = {
      if (!hideChrome && (selectedTab == 0 || selectedTab == 1)) {
        ExtendedFloatingActionButton(
          onClick = { showPostJobDialog = true },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.testTag("employer_post_job_fab")
        ) {
          Icon(Icons.Filled.Add, contentDescription = "Post Job")
          Spacer(modifier = Modifier.width(6.dp))
          Text("Post Job")
        }
      }
    },
    bottomBar = {
      if (!hideChrome) {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
          labels.forEachIndexed { idx, label ->
            val selected = selectedTab == idx
            NavigationBarItem(
              selected = selected,
              onClick = { selectedTab = idx },
              icon = { Icon(if (selected) activeIcons[idx] else inactiveIcons[idx], contentDescription = label) },
              label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
          }
        }
      }
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(bottom = innerPadding.calculateBottomPadding())
        .background(MaterialTheme.colorScheme.background)
    ) {
      when {
        showNotifications -> NotificationScreen(onBack = { showNotifications = false })
        showSettings -> SettingsScreen(
          authViewModel = authViewModel,
          onBack = { showSettings = false },
          onOpenNotifications = { showSettings = false; showNotifications = true },
          onLogout = onLogout
        )
        selectedTab == 3 -> ChatsScreen(
          viewModel = authViewModel,
          onOpenNotificationHistory = { showNotifications = true }
        )
        else -> {
          LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 720.dp).align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            item {
              Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Employer Hub",
                      style = MaterialTheme.typography.titleLarge,
                      fontWeight = FontWeight.Bold
                    )
                    Text(
                      text = activeUser.companyName.ifBlank { activeUser.name },
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  RoleSwitcherButton(user = activeUser, authViewModel = authViewModel)
                  IconButton(onClick = { showNotifications = true }) {
                    BadgedBox(
                      badge = {
                        if (unreadCount > 0) Badge { Text(if (unreadCount > 9) "9+" else "$unreadCount") }
                      }
                    ) {
                      Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                    }
                  }
                }
              }
            }

            if (feedbackMsg.isNotBlank()) {
              item {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                  Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(feedbackMsg, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    IconButton(onClick = { feedbackMsg = "" }) {
                      Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            }

            when (selectedTab) {
              0 -> {
                item {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    WorkvayaCard(modifier = Modifier.weight(1f)) {
                      Column(modifier = Modifier.padding(14.dp)) {
                        Text("${myJobs.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Active Jobs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                    }
                    WorkvayaCard(modifier = Modifier.weight(1f)) {
                      Column(modifier = Modifier.padding(14.dp)) {
                        Text("${myApplicants.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Applicants", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                    }
                  }
                }
                item {
                  WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Verification Status", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.weight(1f))
                        StatusPill(activeUser.employerVerificationStatus.label)
                      }
                      Text(
                        "Post local vacancies, review applicants, and shortlist candidates using your unified WORKVAYA account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                  }
                }
              }
              1 -> {
                if (myJobs.isEmpty()) {
                  item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                      EmptyStateView(
                        icon = Icons.Filled.PostAdd,
                        title = "No jobs available.",
                        message = "Tap Post Job to publish your first opening."
                      )
                    }
                  }
                } else {
                  items(myJobs, key = { it.id }) { job ->
                    WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                          Text(job.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                          StatusPill(job.status)
                        }
                        Text("${job.category.displayName} • ${job.workType.label} • ${job.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(job.salaryText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                      }
                    }
                  }
                }
              }
              2 -> {
                if (myApplicants.isEmpty()) {
                  item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                      EmptyStateView(
                        icon = Icons.Filled.Groups,
                        title = "No applicants yet",
                        message = "Candidate applications will appear here once workers apply."
                      )
                    }
                  }
                } else {
                  items(myApplicants, key = { it.id }) { app ->
                    WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                          Column(modifier = Modifier.weight(1f)) {
                            Text(app.applicantName, fontWeight = FontWeight.Bold)
                            Text("For: ${app.jobTitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                          }
                          StatusPill(app.stage.label)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                          OutlinedButton(
                            onClick = {
                              WorkvayaRepository.updateApplicationStage(app.id, ApplicationStage.SHORTLISTED)
                              feedbackMsg = "Shortlisted ${app.applicantName}"
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                          ) { Text("Shortlist") }
                          Button(
                            onClick = {
                              WorkvayaRepository.updateApplicationStage(app.id, ApplicationStage.HIRED)
                              feedbackMsg = "Marked ${app.applicantName} as Hired"
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                          ) { Text("Hire") }
                        }
                      }
                    }
                  }
                }
              }
              4 -> {
                item {
                  WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                      Text(activeUser.companyName.ifBlank { activeUser.name }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                      Text("WORKVAYA ID: ${activeUser.workVayaId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      Text("Location: ${activeUser.location.publicAreaLabel().ifBlank { "Not set" }}", style = MaterialTheme.typography.bodySmall)
                      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showSettings = true }, modifier = Modifier.weight(1f).height(48.dp)) {
                          Text("Settings")
                        }
                        Button(onClick = onLogout, modifier = Modifier.weight(1f).height(48.dp)) {
                          Text("Sign Out")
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
  }
}

@Composable
private fun EmployerPostJobDialog(
  defaultLocation: String,
  onDismiss: () -> Unit,
  onPost: (title: String, desc: String, salary: String, category: JobCategory, workType: WorkType, location: String) -> Unit
) {
  var title by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var salary by remember { mutableStateOf("") }
  var location by remember { mutableStateOf(defaultLocation) }
  var errorMsg by remember { mutableStateOf("") }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text("Post a Job", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = title, onValueChange = { title = it; errorMsg = "" }, label = { Text("Job title") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp))
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description & requirements") }, modifier = Modifier.fillMaxWidth(), minLines = 2, shape = RoundedCornerShape(12.dp))
        OutlinedTextField(value = salary, onValueChange = { salary = it }, label = { Text("Salary (e.g., ₹18,000/month)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp))
        OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Work location") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp))
        if (errorMsg.isNotBlank()) Text(errorMsg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
          Button(
            onClick = {
              if (title.trim().length < 3) errorMsg = "Enter a valid job title."
              else onPost(title.trim(), description.trim(), salary.trim().ifBlank { "Negotiable" }, JobCategory.OFFICE, WorkType.FULL_TIME, location.trim())
            },
            modifier = Modifier.weight(1f).height(48.dp)
          ) { Text("Publish") }
        }
      }
    }
  }
}
