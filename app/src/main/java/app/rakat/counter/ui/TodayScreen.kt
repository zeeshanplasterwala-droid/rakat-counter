@file:OptIn(ExperimentalMaterial3Api::class)

package app.rakat.counter.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.rakat.counter.DayRecord
import app.rakat.counter.Fard
import app.rakat.counter.Mark
import app.rakat.counter.Reminders
import app.rakat.counter.Settings
import app.rakat.counter.TrackerStore
import app.rakat.counter.hijriText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(store: TrackerStore, settings: Settings, version: Int, onChanged: () -> Unit) {
    val today = LocalDate.now()
    var epochDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    val date = LocalDate.ofEpochDay(epochDay)
    val record = remember(epochDay, version) { store.get(date) }
    val streak = remember(version) { store.currentStreak(today) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DayHeader(
                date = date, today = today, record = record, streak = streak,
                onPrev = { epochDay -= 1 },
                onNext = { if (epochDay < today.toEpochDay()) epochDay += 1 },
            )
        }
        item {
            Text(
                prompt(record),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp),
            )
        }
        items(Fard.entries) { fard ->
            PrayerRow(fard, record.marks[fard.ordinal], onMark = { m ->
                store.set(date, fard, m)
                onChanged()
            })
        }
        if (record.unmarked > 0) {
            item {
                FilledTonalButton(
                    onClick = {
                        Fard.entries.forEach { if (record.marks[it.ordinal] == Mark.NONE) store.set(date, it, Mark.PRAYED) }
                        onChanged()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.Done, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Mark the rest as prayed")
                }
            }
        }
        item { ReminderCard(settings) }
        item {
            Text(
                "Prayers you finish with the Counter are marked as prayed automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

private fun prompt(r: DayRecord): String {
    val next = Fard.entries.firstOrNull { r.marks[it.ordinal] == Mark.NONE }
    return when {
        r.isPerfect -> "All five prayed. MashaAllah!"
        next != null -> "Did you pray ${next.label}?"
        else -> "${r.prayed} of 5 prayed"
    }
}

private fun relativeLabel(date: LocalDate, today: LocalDate): String {
    val weekday = date.format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH))
    return when (date) {
        today -> "Today · $weekday"
        today.minusDays(1) -> "Yesterday · $weekday"
        else -> weekday
    }
}

private fun bigDate(date: LocalDate, today: LocalDate): String =
    date.format(
        DateTimeFormatter.ofPattern(if (date.year == today.year) "d MMMM" else "d MMM yyyy", Locale.ENGLISH)
    )

@Composable
private fun DayHeader(
    date: LocalDate,
    today: LocalDate,
    record: DayRecord,
    streak: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(HeaderBrush)
            .padding(20.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        relativeLabel(date, today).uppercase(Locale.ENGLISH),
                        color = Gold,
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 1.5.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        bigDate(date, today),
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Serif,
                    )
                    val hijri = hijriText(date)
                    if (hijri.isNotEmpty()) {
                        Text(hijri, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                    SegmentRing(record.marks, Modifier.fillMaxSize())
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${record.prayed}/5",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("prayed", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeaderArrow(Icons.AutoMirrored.Filled.KeyboardArrowLeft, enabled = true, onClick = onPrev)
                Spacer(Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.12f)) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = Gold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (streak > 0) "$streak-day streak" else "Pray all 5 to start a streak",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                HeaderArrow(Icons.AutoMirrored.Filled.KeyboardArrowRight, enabled = date.isBefore(today), onClick = onNext)
            }
        }
    }
}

@Composable
private fun HeaderArrow(icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 0.12f else 0.04f)),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = if (enabled) 1f else 0.3f))
    }
}

@Composable
private fun ReminderCard(settings: Settings) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(settings.reminderOn) }
    var hour by remember { mutableIntStateOf(settings.reminderHour) }
    var minute by remember { mutableIntStateOf(settings.reminderMinute) }

    fun enable() {
        on = true
        settings.reminderOn = true
        Reminders.schedule(ctx, hour, minute)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) enable()
    }

    fun pickTime() {
        TimePickerDialog(ctx, { _, h, m ->
            hour = h
            minute = m
            settings.reminderHour = h
            settings.reminderMinute = m
            if (on) Reminders.schedule(ctx, h, m)
        }, hour, minute, false).show()
    }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text("Nightly reminder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Asks at ${formatTime(hour, minute)} about any prayer not marked",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Change time",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clickable { pickTime() },
                )
            }
            Switch(checked = on, onCheckedChange = { want ->
                if (want) {
                    val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    if (needsPermission) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else enable()
                } else {
                    on = false
                    settings.reminderOn = false
                    Reminders.cancel(ctx)
                }
            })
        }
    }
}

private fun formatTime(h: Int, m: Int): String {
    val hour12 = if (h % 12 == 0) 12 else h % 12
    return "%d:%02d %s".format(hour12, m, if (h < 12) "am" else "pm")
}
