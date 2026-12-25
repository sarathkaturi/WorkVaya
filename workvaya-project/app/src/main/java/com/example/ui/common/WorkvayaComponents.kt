package com.example.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.*
import com.example.ui.theme.WorkvayaBurgundy
import com.example.ui.theme.WorkvayaButtonGradient
import com.example.ui.theme.WorkvayaHeaderGradient
import com.example.ui.theme.WorkvayaPurple

@Composable
fun WorkvayaBrandMark(modifier: Modifier = Modifier, size: Int = 44, onGradient: Boolean = false) {
  Box(
    modifier = modifier
      .size(size.dp)
      .clip(RoundedCornerShape((size * 0.3f).dp))
      .background(
        if (onGradient) Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.12f)))
        else WorkvayaHeaderGradient
      ),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = Icons.Filled.VerifiedUser,
      contentDescription = "WorkVaya Brand Mark",
      tint = Color.White,
      modifier = Modifier.size((size * 0.56f).dp)
    )
  }
}

@Composable
fun WorkvayaGradientButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  icon: ImageVector? = null
) {
  val shape = RoundedCornerShape(999.dp)
  Box(
    modifier = modifier
      .heightIn(min = 52.dp)
      .clip(shape)
      .background(
        if (enabled) WorkvayaButtonGradient
        else Brush.horizontalGradient(listOf(Color(0xFFBDBDC4), Color(0xFFA0A0AA)))
      )
      .clickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      if (icon != null) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = Color.White,
        fontWeight = FontWeight.Bold
      )
    }
  }
}

@Composable
fun WorkvayaWhitePillButton(
  text: String,
  onClick: () -> Unit,
  outlined: Boolean = false,
  modifier: Modifier = Modifier
) {
  val shape = RoundedCornerShape(999.dp)
  if (outlined) {
    OutlinedButton(
      onClick = onClick,
      shape = shape,
      border = BorderStroke(1.5.dp, Color.White),
      colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
      modifier = modifier.heightIn(min = 52.dp)
    ) {
      Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
  } else {
    Button(
      onClick = onClick,
      shape = shape,
      colors = ButtonDefaults.buttonColors(
        containerColor = Color.White,
        contentColor = WorkvayaBurgundy
      ),
      modifier = modifier.heightIn(min = 52.dp)
    ) {
      Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
fun WorkvayaCard(
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  content: @Composable ColumnScope.() -> Unit
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(22.dp),
    color = containerColor,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
  ) {
    Column(content = content)
  }
}

@Composable
fun StatusPill(
  text: String,
  containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
  contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
  icon: ImageVector? = null
) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = containerColor
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      if (icon != null) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(12.dp))
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
fun VerifiedBadge(label: String = "Verified", modifier: Modifier = Modifier) {
  StatusPill(
    text = label,
    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    icon = Icons.Filled.Verified
  )
}

@Composable
fun SectionHeader(
  title: String,
  actionText: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onBackground
    )
    if (actionText != null && onAction != null) {
      TextButton(onClick = onAction) {
        Text(actionText, style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
fun RoleSwitcherDialog(
  user: User,
  onSwitchRole: (UserRole) -> Unit,
  onAddRole: (UserRole) -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 6.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Switch Active Role", style = MaterialTheme.typography.titleLarge)
            Text(
              "One account • ${user.workVayaId}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        LazyColumn(
          modifier = Modifier.heightIn(max = 320.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          val visibleRoles = UserRole.entries.filter { it != UserRole.PLATFORM_STAFF || user.roles.contains(it) }
          items(visibleRoles) { role ->
            val owned = user.roles.contains(role)
            val active = user.activeRole == role
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = when {
                active -> MaterialTheme.colorScheme.primaryContainer
                owned -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.surface
              },
              border = BorderStroke(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
              ),
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  if (owned) {
                    onSwitchRole(role)
                    onDismiss()
                  } else {
                    onAddRole(role)
                    onDismiss()
                  }
                }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = roleIcon(role),
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(role.displayName, style = MaterialTheme.typography.titleSmall)
                  Text(
                    role.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Text(
                  text = when {
                    active -> "Active"
                    owned -> "Switch"
                    else -> "+ Attach"
                  },
                  style = MaterialTheme.typography.labelMedium,
                  color = if (active) MaterialTheme.colorScheme.primary else if (owned) MaterialTheme.colorScheme.onSurface else WorkvayaPurple
                )
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        OutlinedButton(
          onClick = {
            onDismiss()
            onSignOut()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
        ) {
          Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Sign Out", fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}

fun roleIcon(role: UserRole): ImageVector = when (role) {
  UserRole.CUSTOMER -> Icons.Filled.ShoppingBag
  UserRole.PARTNER -> Icons.Filled.Handyman
  UserRole.PLATFORM_STAFF -> Icons.Filled.AdminPanelSettings
}

@Composable
fun LanguageSelectorDialog(
  selectedLanguage: AppLanguage,
  onSelect: (AppLanguage) -> Unit,
  onDismiss: () -> Unit
) {
  var langQuery by remember { mutableStateOf("") }
  val filteredLanguages = AppLanguage.entries.filter {
    langQuery.isBlank() ||
      it.displayName.contains(langQuery, ignoreCase = true) ||
      it.nativeName.contains(langQuery, ignoreCase = true)
  }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Select Language", style = MaterialTheme.typography.titleLarge)
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
          }
        }
        Text(
          "Instant update across all screens. Urdu switches live to RTL.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
          value = langQuery,
          onValueChange = { langQuery = it },
          placeholder = { Text("Search languages...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(
          modifier = Modifier.heightIn(max = 320.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          items(filteredLanguages) { lang ->
            val selected = lang == selectedLanguage
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onSelect(lang)
                  onDismiss()
                }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column {
                  Text(lang.nativeName, style = MaterialTheme.typography.titleSmall)
                  Text(
                    if (lang == AppLanguage.UR) "${lang.displayName} • RTL Layout" else lang.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                if (selected) {
                  Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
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
fun LocationPickerDialog(
  initial: UserLocation,
  onSave: (UserLocation) -> Unit,
  onDismiss: () -> Unit
) {
  var state by remember { mutableStateOf(initial.state.ifBlank { "Telangana" }) }
  var district by remember { mutableStateOf(initial.district) }
  var city by remember { mutableStateOf(initial.cityOrVillage) }
  var mandal by remember { mutableStateOf(initial.mandalOrTaluk) }
  var pin by remember { mutableStateOf(initial.pinCode) }
  var showStates by remember { mutableStateOf(false) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Location (India)", style = MaterialTheme.typography.titleLarge)
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Close")
          }
        }
        Text("28 States & 8 Union Territories supported.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        OutlinedButton(
          onClick = { showStates = !showStates },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(12.dp)
        ) {
          Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(state, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
          Icon(if (showStates) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
        }

        if (showStates) {
          LazyColumn(modifier = Modifier.height(160.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(IndiaLocations.allStates) { s ->
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (s == state) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth().clickable {
                  state = s
                  val firstDist = IndiaLocations.districtsFor(s).firstOrNull().orEmpty()
                  district = firstDist
                  city = firstDist
                  showStates = false
                }
              ) {
                Text(s, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }

        OutlinedTextField(value = district, onValueChange = { district = it }, label = { Text("District") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp))
        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City / Town / Village") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = mandal, onValueChange = { mandal = it }, label = { Text("Mandal / Taluk") }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(12.dp))
          OutlinedTextField(value = pin, onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6) }, label = { Text("PIN Code") }, modifier = Modifier.weight(0.8f), singleLine = true, shape = RoundedCornerShape(12.dp))
        }

        Button(
          onClick = {
            onSave(UserLocation("India", state, district, city, mandal, pin))
            onDismiss()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(12.dp)
        ) {
          Text("Save Location", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
