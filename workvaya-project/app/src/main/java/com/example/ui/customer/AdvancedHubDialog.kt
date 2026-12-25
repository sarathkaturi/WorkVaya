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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.*
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaCard
import com.example.ui.common.WorkvayaGradientButton
import com.example.ui.theme.WorkvayaHeaderGradient

/**
 * WORKVAYA 2.0 Advanced Platform Hub covering all 15 frozen areas:
 * 0 = Plans & Groups (Parent multi-service plan + split payments)
 * 1 = Quotes & Agreements (Price transparency + milestone approval)
 * 2 = Recurring & Waitlist (Subscriptions + weekly orders + waitlist)
 * 3 = Vouchers & Protection (Gift cards + customer/provider protection)
 * 4 = CRM, API & Status (Repeat customers + masked API keys + status centre + active sessions)
 */
@Composable
fun AdvancedHubDialog(
  onDismiss: () -> Unit
) {
  val plans by AdvancedPlatformEngine.plans.collectAsState()
  val groups by AdvancedPlatformEngine.groupBookings.collectAsState()
  val recurring by AdvancedPlatformEngine.recurringPlans.collectAsState()
  val waitlist by AdvancedPlatformEngine.waitlist.collectAsState()
  val quotes by AdvancedPlatformEngine.quotes.collectAsState()
  val agreements by AdvancedPlatformEngine.agreements.collectAsState()
  val cases by AdvancedPlatformEngine.protectionCases.collectAsState()
  val vouchers by AdvancedPlatformEngine.vouchers.collectAsState()
  val crm by AdvancedPlatformEngine.crmCustomers.collectAsState()
  val apis by AdvancedPlatformEngine.partnerApis.collectAsState()
  val statusNotices by AdvancedPlatformEngine.statusNotices.collectAsState()
  val sessions by AdvancedPlatformEngine.sessions.collectAsState()
  val analyticsConsent by AdvancedPlatformEngine.analyticsConsent.collectAsState()

  var activeTab by remember { mutableIntStateOf(0) }
  var banner by remember { mutableStateOf("") }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Column(modifier = Modifier.fillMaxSize()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(WorkvayaHeaderGradient)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Advanced Platform Hub", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Plans, Groups, Quotes, Subscriptions, CRM & Status", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
          }
          IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White) }
        }

        val tabs = listOf("Plans & Groups", "Quotes & Deals", "Recurring & Waitlist", "Vouchers & Trust", "CRM & Status")
        LazyRow(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(tabs.size) { idx ->
            FilterChip(
              selected = activeTab == idx,
              onClick = { activeTab = idx },
              label = { Text(tabs[idx]) },
              modifier = Modifier.heightIn(min = 48.dp)
            )
          }
        }

        if (banner.isNotBlank()) {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer
          ) {
            Text(banner, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
          }
        }

        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          when (activeTab) {
            0 -> {
              item { Text("Multi-Service Parent Plans", style = MaterialTheme.typography.titleMedium) }
              items(plans, key = { it.id }) { plan ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(plan.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Target: ${plan.targetDate} • Separate linked transactions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                      StatusPill("${plan.progressPercent}%")
                    }
                    LinearProgressIndicator(progress = { plan.progressPercent / 100f }, modifier = Modifier.fillMaxWidth().height(6.dp))
                    plan.items.forEach { li ->
                      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(li.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                          Text("${li.transactionRef} • ${li.providerName} • ₹${li.amount.toInt()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (li.status == "COMPLETED") {
                          StatusPill("Done")
                        } else {
                          TextButton(onClick = { AdvancedPlatformEngine.markPlanItemCompleted(plan.id, li.id) }) {
                            Text("Mark Done")
                          }
                        }
                      }
                    }
                  }
                }
              }

              item { Text("Group Bookings & Split Payments", style = MaterialTheme.typography.titleMedium) }
              items(groups, key = { it.id }) { grp ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(grp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${grp.categoryName} • ${grp.date} • Total ₹${grp.totalAmount.toInt()} (₹${grp.splitAmountPerPerson.toInt()}/person)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    grp.participants.forEach { p ->
                      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${p.name} (${p.role})", style = MaterialTheme.typography.bodySmall)
                        if (p.paid) {
                          StatusPill("Paid")
                        } else {
                          OutlinedButton(
                            onClick = { AdvancedPlatformEngine.markParticipantPaid(grp.id, p.name) },
                            modifier = Modifier.height(48.dp)
                          ) { Text("Mark Paid") }
                        }
                      }
                    }
                  }
                }
              }
            }

            1 -> {
              item { Text("Quote Comparison & Price Transparency", style = MaterialTheme.typography.titleMedium) }
              items(quotes, key = { it.id }) { q ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text("${q.providerName} • ${q.requestTitle}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                      StatusPill(q.status)
                    }
                    Text("Base ₹${q.basePrice.toInt()} + Materials ₹${q.materialCharges.toInt()} + GST ₹${q.gstAmount.toInt()} = ₹${q.finalPayable.toInt()}", style = MaterialTheme.typography.bodySmall)
                    Text(q.etaLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (q.status == "PENDING") {
                      WorkvayaGradientButton(
                        text = "ACCEPT QUOTE (₹${q.finalPayable.toInt()})",
                        onClick = {
                          AdvancedPlatformEngine.acceptQuote(q.id)
                          banner = "Accepted quote from ${q.providerName}. Competing quote declined."
                        },
                        modifier = Modifier.fillMaxWidth()
                      )
                    }
                  }
                }
              }

              item { Text("Digital Agreements & Milestones", style = MaterialTheme.typography.titleMedium) }
              items(agreements, key = { it.id }) { agr ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(agr.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Counterparty: ${agr.counterparty}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    agr.milestones.forEach { ms ->
                      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text("${ms.title} • ₹${ms.amount.toInt()}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                          Text(ms.evidenceNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (ms.status == "APPROVED") {
                          StatusPill("Approved")
                        } else {
                          Button(onClick = { AdvancedPlatformEngine.approveMilestone(agr.id, ms.id) }, modifier = Modifier.height(48.dp)) {
                            Text("Approve")
                          }
                        }
                      }
                    }
                  }
                }
              }
            }

            2 -> {
              item { Text("Subscriptions & Recurring Orders", style = MaterialTheme.typography.titleMedium) }
              items(recurring, key = { it.id }) { rec ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(rec.title, style = MaterialTheme.typography.titleSmall)
                        Text("${rec.cadence} • ₹${rec.amount.toInt()} • Next: ${rec.nextRunDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                      StatusPill(rec.status)
                    }
                    if (rec.status != "CANCELLED") {
                      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                          onClick = { AdvancedPlatformEngine.updateRecurringStatus(rec.id, if (rec.status == "ACTIVE") "PAUSED" else "ACTIVE") },
                          modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text(if (rec.status == "ACTIVE") "Pause" else "Resume") }
                        OutlinedButton(
                          onClick = { AdvancedPlatformEngine.updateRecurringStatus(rec.id, "CANCELLED") },
                          modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Cancel") }
                      }
                    }
                  }
                }
              }

              item { Text("Service Waitlist", style = MaterialTheme.typography.titleMedium) }
              items(waitlist, key = { it.id }) { wl ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(wl.serviceTitle, style = MaterialTheme.typography.titleSmall)
                      Text("Slot: ${wl.preferredSlot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(wl.status.replace("_", " "))
                    IconButton(onClick = { AdvancedPlatformEngine.removeWaitlist(wl.id) }) {
                      Icon(Icons.Filled.DeleteOutline, contentDescription = "Leave waitlist")
                    }
                  }
                }
              }
            }

            3 -> {
              item { Text("Gift Cards & Promotional Vouchers", style = MaterialTheme.typography.titleMedium) }
              items(vouchers, key = { it.code }) { v ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text("${v.code} • ₹${v.valueAmount.toInt()}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                      Text("${v.title} • Expires ${v.expiryDate}", style = MaterialTheme.typography.bodySmall)
                      Text(v.eligibleScope, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (v.redeemed) {
                      StatusPill("Redeemed")
                    } else {
                      Button(
                        onClick = {
                          val res = AdvancedPlatformEngine.redeemVoucher(v.code)
                          banner = res.fold(
                            onSuccess = { "Redeemed ${it.code} (₹${it.valueAmount.toInt()}) for eligible checkout." },
                            onFailure = { it.message ?: "Voucher error" }
                          )
                        },
                        modifier = Modifier.height(48.dp)
                      ) { Text("Redeem") }
                    }
                  }
                }
              }

              item { Text("Customer & Provider Protection", style = MaterialTheme.typography.titleMedium) }
              items(cases, key = { it.id }) { pc ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text("${pc.partyType.replace("_", " ")} • ${pc.referenceId}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                      StatusPill(pc.status.replace("_", " "))
                    }
                    Text(pc.summary, style = MaterialTheme.typography.bodySmall)
                    Text("Evidence: ${pc.evidenceLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
            }

            4 -> {
              item { Text("Platform Status Centre", style = MaterialTheme.typography.titleMedium) }
              items(statusNotices, key = { it.categoryId }) { sn ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(sn.categoryName, style = MaterialTheme.typography.titleSmall)
                      Text(sn.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(
                      sn.health.label,
                      containerColor = if (sn.health == ServiceHealth.SUSPENDED) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                      contentColor = if (sn.health == ServiceHealth.SUSPENDED) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                  }
                }
              }

              item { Text("Business CRM • Repeat Customers", style = MaterialTheme.typography.titleMedium) }
              items(crm, key = { it.id }) { c ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${c.name} • ${c.bookingsCount} orders (₹${c.lifetimeSpend.toInt()})", style = MaterialTheme.typography.titleSmall)
                    Text(c.lastNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }

              item { Text("Partner API Integrations (Masked Keys)", style = MaterialTheme.typography.titleMedium) }
              items(apis, key = { it.id }) { api ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(api.appName, style = MaterialTheme.typography.titleSmall)
                      Text("${api.maskedKey} • ${api.scope}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (api.active) {
                      TextButton(onClick = { AdvancedPlatformEngine.revokePartnerApi(api.id) }) { Text("Revoke") }
                    } else {
                      StatusPill("Revoked")
                    }
                  }
                }
              }

              item { Text("Account Security & Privacy Consent", style = MaterialTheme.typography.titleMedium) }
              item {
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("Personalized Recommendations Consent", style = MaterialTheme.typography.titleSmall)
                      Text("Optional AI insights; core workflows work even when off.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = analyticsConsent, onCheckedChange = { AdvancedPlatformEngine.toggleAnalyticsConsent() })
                  }
                }
              }
              items(sessions, key = { it.id }) { ses ->
                WorkvayaCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(ses.device, style = MaterialTheme.typography.titleSmall)
                      Text("${ses.location} • ${if (ses.revoked) "Revoked" else ses.lastActive}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!ses.isCurrent && !ses.revoked) {
                      TextButton(onClick = { AdvancedPlatformEngine.revokeSession(ses.id) }) { Text("Sign Out") }
                    } else {
                      StatusPill(if (ses.revoked) "Revoked" else "Active")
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
