package com.example.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Asia/Kolkata (IST) calendar date & appointment time utilities.
 * Enforces today/future dates and 09:00 AM – 09:00 PM IST start times consistently.
 */
object IstScheduleUtils {

  val istTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")
  private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")
  const val EARLIEST_MINUTES = 9 * 60   // 09:00 AM
  const val LATEST_MINUTES = 21 * 60    // 09:00 PM

  fun todayIso(nowMs: Long = System.currentTimeMillis()): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = istTimeZone }
    return fmt.format(nowMs)
  }

  fun currentMinutesIst(nowMs: Long = System.currentTimeMillis()): Int {
    val cal = Calendar.getInstance(istTimeZone).apply { timeInMillis = nowMs }
    return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
  }

  fun isTodayBookable(nowMs: Long = System.currentTimeMillis()): Boolean =
    currentMinutesIst(nowMs) < LATEST_MINUTES

  fun isValidDate(isoDate: String, nowMs: Long = System.currentTimeMillis()): Boolean {
    val clean = isoDate.trim()
    if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(clean)) return false
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
      timeZone = utcTimeZone
      isLenient = false
    }
    if (runCatching { fmt.parse(clean) }.getOrNull() == null) return false
    return clean >= todayIso(nowMs)
  }

  fun isValidAppointmentTime(
    isoDate: String,
    hhmm: String,
    nowMs: Long = System.currentTimeMillis()
  ): Boolean {
    if (!isValidDate(isoDate, nowMs)) return false
    val match = Regex("""^([01]\d|2[0-3]):([0-5]\d)$""").matchEntire(hhmm.trim()) ?: return false
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    val totalMinutes = hour * 60 + minute
    if (totalMinutes < EARLIEST_MINUTES || totalMinutes > LATEST_MINUTES) return false
    if (isoDate.trim() == todayIso(nowMs) && totalMinutes <= currentMinutesIst(nowMs)) return false
    return true
  }

  fun formatDisplayDate(isoDate: String): String {
    val clean = isoDate.trim()
    if (clean.isBlank()) return ""
    return runCatching {
      val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = utcTimeZone
        isLenient = false
      }
      val parsed = inFmt.parse(clean) ?: return clean
      val outFmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply { timeZone = utcTimeZone }
      outFmt.format(parsed)
    }.getOrDefault(clean)
  }

  fun formatDisplayTime(hhmm: String): String {
    val match = Regex("""^([01]\d|2[0-3]):([0-5]\d)$""").matchEntire(hhmm.trim()) ?: return hhmm
    val hour24 = match.groupValues[1].toInt()
    val min = match.groupValues[2].toInt()
    val suffix = if (hour24 < 12) "AM" else "PM"
    val hour12 = when {
      hour24 == 0 -> 12
      hour24 > 12 -> hour24 - 12
      else -> hour24
    }
    return String.format(Locale.US, "%02d:%02d %s", hour12, min, suffix)
  }

  fun formatHourLabel(hour24: Int): String {
    val suffix = if (hour24 < 12) "AM" else "PM"
    val hour12 = if (hour24 > 12) hour24 - 12 else hour24
    return String.format(Locale.US, "%02d %s", hour12, suffix)
  }

  fun minuteOptionsForHour(
    isoDate: String,
    hour24: Int,
    nowMs: Long = System.currentTimeMillis()
  ): List<Int> {
    if (hour24 < 9 || hour24 > 21) return emptyList()
    val base = if (hour24 == 21) listOf(0) else listOf(0, 15, 30, 45)
    val isToday = isoDate.trim() == todayIso(nowMs)
    val nowMin = currentMinutesIst(nowMs)
    return base.filter { m -> !isToday || (hour24 * 60 + m) > nowMin }
  }

  fun minSelectableUtcMillis(
    disableTodayWhenPastNinePm: Boolean,
    nowMs: Long = System.currentTimeMillis()
  ): Long {
    val istCal = Calendar.getInstance(istTimeZone).apply { timeInMillis = nowMs }
    val utcCal = Calendar.getInstance(utcTimeZone).apply {
      clear()
      set(istCal.get(Calendar.YEAR), istCal.get(Calendar.MONTH), istCal.get(Calendar.DAY_OF_MONTH))
      if (disableTodayWhenPastNinePm && !isTodayBookable(nowMs)) {
        add(Calendar.DAY_OF_MONTH, 1)
      }
    }
    return utcCal.timeInMillis
  }

  fun utcMillisToIso(utcMillis: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utcTimeZone }
    return fmt.format(utcMillis)
  }

  fun isoToUtcMillis(isoDate: String): Long? {
    val clean = isoDate.trim()
    if (clean.isBlank()) return null
    return runCatching {
      val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = utcTimeZone
        isLenient = false
      }
      fmt.parse(clean)?.time
    }.getOrNull()
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IstDatePickerField(
  selectedDateIso: String,
  onDateSelected: (String) -> Unit,
  label: String = "Appointment Date",
  enabled: Boolean = true,
  disableTodayWhenPastNinePm: Boolean = false,
  modifier: Modifier = Modifier
) {
  var showCalendar by remember { mutableStateOf(false) }

  if (showCalendar) {
    val minUtc = remember(disableTodayWhenPastNinePm) {
      IstScheduleUtils.minSelectableUtcMillis(disableTodayWhenPastNinePm)
    }
    val initialUtc = remember(selectedDateIso, minUtc) {
      IstScheduleUtils.isoToUtcMillis(selectedDateIso)?.takeIf { it >= minUtc } ?: minUtc
    }
    val state = rememberDatePickerState(
      initialSelectedDateMillis = initialUtc,
      selectableDates = object : SelectableDates {
        override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= minUtc
      }
    )

    DatePickerDialog(
      onDismissRequest = { showCalendar = false },
      confirmButton = {
        Button(
          onClick = {
            state.selectedDateMillis?.let { millis ->
              onDateSelected(IstScheduleUtils.utcMillisToIso(millis))
            }
            showCalendar = false
          }
        ) { Text("Select") }
      },
      dismissButton = {
        TextButton(onClick = { showCalendar = false }) { Text("Cancel") }
      }
    ) {
      DatePicker(state = state)
    }
  }

  Box(modifier = modifier.fillMaxWidth()) {
    OutlinedTextField(
      value = IstScheduleUtils.formatDisplayDate(selectedDateIso),
      onValueChange = {},
      readOnly = true,
      enabled = enabled,
      label = { Text(label) },
      placeholder = { Text("Tap to choose date") },
      trailingIcon = {
        Icon(Icons.Filled.CalendarToday, contentDescription = "Open calendar", tint = MaterialTheme.colorScheme.primary)
      },
      shape = RoundedCornerShape(12.dp),
      singleLine = true,
      modifier = Modifier.fillMaxWidth()
    )
    Box(
      modifier = Modifier
        .matchParentSize()
        .clickable(enabled = enabled) { showCalendar = true }
    )
  }
}

@Composable
fun IstAppointmentTimeField(
  selectedDateIso: String,
  selectedTime24: String,
  onTimeSelected: (String) -> Unit,
  label: String = "Appointment Time (IST)",
  enabled: Boolean = true,
  modifier: Modifier = Modifier
) {
  var showPicker by remember { mutableStateOf(false) }

  LaunchedEffect(selectedDateIso) {
    if (selectedTime24.isNotBlank() && !IstScheduleUtils.isValidAppointmentTime(selectedDateIso, selectedTime24)) {
      onTimeSelected("")
    }
  }

  if (showPicker) {
    val isToday = selectedDateIso.trim() == IstScheduleUtils.todayIso()
    val validHours = (9..21).filter { h ->
      IstScheduleUtils.minuteOptionsForHour(selectedDateIso, h).isNotEmpty()
    }
    var pickedHour by remember(selectedDateIso, selectedTime24) {
      val cur = selectedTime24.substringBefore(":").toIntOrNull()
      mutableIntStateOf(if (cur != null && cur in validHours) cur else (validHours.firstOrNull() ?: 9))
    }
    val minuteChoices = IstScheduleUtils.minuteOptionsForHour(selectedDateIso, pickedHour)
    var pickedMinute by remember(pickedHour, selectedDateIso) {
      val curMin = selectedTime24.substringAfter(":", "").toIntOrNull()
      mutableIntStateOf(if (curMin != null && curMin in minuteChoices) curMin else (minuteChoices.firstOrNull() ?: 0))
    }

    AlertDialog(
      onDismissRequest = { showPicker = false },
      title = { Text("Select Appointment Time") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            "Appointments are available from 09:00 AM to 09:00 PM IST.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          if (selectedDateIso.isBlank()) {
            Text("Please select an appointment date first.", color = MaterialTheme.colorScheme.error)
          } else if (validHours.isEmpty() && isToday) {
            Text(
              "Today's booking window (9:00 AM – 9:00 PM IST) has ended. Select a future date.",
              color = MaterialTheme.colorScheme.error
            )
          } else {
            Text("Hour", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items((9..21).toList()) { h ->
                val allowed = h in validHours
                val selected = pickedHour == h && allowed
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = when {
                    selected -> MaterialTheme.colorScheme.primary
                    allowed -> MaterialTheme.colorScheme.surfaceVariant
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                  },
                  border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                  modifier = Modifier.clickable(enabled = allowed) { pickedHour = h }
                ) {
                  Text(
                    text = IstScheduleUtils.formatHourLabel(h),
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                      selected -> Color.White
                      allowed -> MaterialTheme.colorScheme.onSurface
                      else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                  )
                }
              }
            }

            Text("Minute", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            val allMins = if (pickedHour == 21) listOf(0) else listOf(0, 15, 30, 45)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              allMins.forEach { m ->
                val allowed = m in minuteChoices
                val selected = pickedMinute == m && allowed
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = when {
                    selected -> MaterialTheme.colorScheme.primary
                    allowed -> MaterialTheme.colorScheme.surfaceVariant
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                  },
                  modifier = Modifier.clickable(enabled = allowed) { pickedMinute = m }
                ) {
                  Text(
                    text = String.format(Locale.US, ":%02d", m),
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                      selected -> Color.White
                      allowed -> MaterialTheme.colorScheme.onSurface
                      else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          enabled = selectedDateIso.isNotBlank() && validHours.isNotEmpty() && pickedMinute in minuteChoices,
          onClick = {
            val formatted = String.format(Locale.US, "%02d:%02d", pickedHour, pickedMinute)
            onTimeSelected(formatted)
            showPicker = false
          }
        ) { Text("Confirm") }
      },
      dismissButton = {
        TextButton(onClick = { showPicker = false }) { Text("Cancel") }
      }
    )
  }

  Box(modifier = modifier.fillMaxWidth()) {
    OutlinedTextField(
      value = if (selectedTime24.isBlank()) "" else IstScheduleUtils.formatDisplayTime(selectedTime24),
      onValueChange = {},
      readOnly = true,
      enabled = enabled,
      label = { Text(label) },
      placeholder = { Text("09:00 AM – 09:00 PM IST") },
      trailingIcon = {
        Icon(Icons.Filled.Schedule, contentDescription = "Select time", tint = MaterialTheme.colorScheme.primary)
      },
      shape = RoundedCornerShape(12.dp),
      singleLine = true,
      modifier = Modifier.fillMaxWidth()
    )
    Box(
      modifier = Modifier
        .matchParentSize()
        .clickable(enabled = enabled) { showPicker = true }
    )
  }
}
