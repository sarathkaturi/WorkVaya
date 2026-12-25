package com.example.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SuperCategory
import com.example.ui.theme.WorkvayaBurgundy
import com.example.ui.theme.WorkvayaRed

/**
 * Commercial photo + icon category card required by WORKVAYA 2.0 Master Prompt.
 * Combines real bundled photography, small category icon badge, clear label, and short description.
 */
@Composable
fun CategoryPhotoCard(
  category: SuperCategory,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier
      .clip(RoundedCornerShape(20.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(4f / 3f)
      ) {
        Image(
          painter = painterResource(id = category.imageResId),
          contentDescription = category.altText,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        // Soft bottom gradient for polished visual depth
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(Color.Transparent, WorkvayaBurgundy.copy(alpha = 0.48f))
              )
            )
        )
        // Small crisp category icon badge
        Surface(
          shape = CircleShape,
          color = Color.White,
          shadowElevation = 2.dp,
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(10.dp)
            .size(34.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = category.icon,
              contentDescription = null,
              tint = WorkvayaRed,
              modifier = Modifier.size(18.dp)
            )
          }
        }
        // Service count pill
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = WorkvayaBurgundy.copy(alpha = 0.85f),
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(8.dp)
        ) {
          Text(
            text = "${category.services.size} services",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
          )
        }
      }
      Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = category.shortName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = category.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
fun CategoryWidePhotoRow(
  category: SuperCategory,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
  ) {
    Row(
      modifier = Modifier.padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(width = 86.dp, height = 66.dp)
          .clip(RoundedCornerShape(14.dp))
      ) {
        Image(
          painter = painterResource(id = category.imageResId),
          contentDescription = category.altText,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        Surface(
          shape = CircleShape,
          color = Color.White,
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(4.dp)
            .size(22.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(category.icon, contentDescription = null, tint = WorkvayaRed, modifier = Modifier.size(13.dp))
          }
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = category.name,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = category.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = category.services.take(3).joinToString(" • "),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Icon(
        imageVector = Icons.Filled.ArrowForward,
        contentDescription = "Open ${category.name}",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp)
      )
    }
  }
}

@Composable
fun CategoryQuickChipCard(
  category: SuperCategory,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier
      .width(126.dp)
      .clip(RoundedCornerShape(16.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(74.dp)
      ) {
        Image(
          painter = painterResource(id = category.imageResId),
          contentDescription = category.altText,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        Surface(
          shape = CircleShape,
          color = Color.White,
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp)
            .size(26.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(category.icon, contentDescription = null, tint = WorkvayaRed, modifier = Modifier.size(14.dp))
          }
        }
      }
      Text(
        text = category.shortName,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
      )
    }
  }
}
