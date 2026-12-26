package com.example.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

data class SearchableOption(
  val id: String,
  val label: String,
  val subtitle: String = ""
)

/**
 * Reusable searchable, alphabetically sorted selector button + modal dialog
 * used for Indian States/UTs, Districts, Sub-districts/Mandals/Taluks/Tehsils, and Localities.
 */
@Composable
fun SearchablePickerField(
  title: String,
  selectedLabel: String,
  placeholder: String,
  options: List<SearchableOption>,
  enabled: Boolean = true,
  isLoading: Boolean = false,
  emptyMessage: String = "No matching options available.",
  testTag: String = "",
  onSelected: (SearchableOption) -> Unit
) {
  var showDialog by remember { mutableStateOf(false) }

  OutlinedButton(
    onClick = { showDialog = true },
    enabled = enabled && !isLoading,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier),
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(
      1.dp,
      if (enabled) MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
      else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    )
  ) {
    if (isLoading) {
      CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
      Spacer(modifier = Modifier.width(8.dp))
    } else {
      Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = when {
          isLoading -> "Loading $title..."
          selectedLabel.isNotBlank() -> selectedLabel
          else -> placeholder
        },
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (selectedLabel.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selectedLabel.isNotBlank()) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
    Icon(Icons.Filled.Search, contentDescription = "Search $title", modifier = Modifier.size(18.dp))
  }

  if (showDialog) {
    var query by remember { mutableStateOf("") }
    val filtered by remember(options, query) {
      derivedStateOf {
        val q = query.trim()
        val sorted = options.sortedBy { it.label.lowercase() }
        if (q.isBlank()) sorted
        else sorted.filter {
          it.label.contains(q, ignoreCase = true) ||
            it.subtitle.contains(q, ignoreCase = true) ||
            it.id.equals(q, ignoreCase = true)
        }
      }
    }

    Dialog(onDismissRequest = { showDialog = false }) {
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = { showDialog = false }) {
              Icon(Icons.Filled.Close, contentDescription = "Close")
            }
          }

          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search $title...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
              if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
                  Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
          )

          if (filtered.isEmpty()) {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(emptyMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              items(filtered, key = { it.id }) { opt ->
                val isSelected = opt.label.equals(selectedLabel, ignoreCase = true)
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                  else MaterialTheme.colorScheme.surface,
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                      onSelected(opt)
                      showDialog = false
                    }
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        opt.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                      )
                      if (opt.subtitle.isNotBlank()) {
                        Text(
                          opt.subtitle,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                      }
                    }
                    if (isSelected) {
                      Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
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
