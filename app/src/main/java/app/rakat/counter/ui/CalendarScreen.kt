@file:OptIn(ExperimentalMaterial3Api::class)

package app.rakat.counter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.rakat.counter.DayRecord
import app.rakat.counter.Fard
import app.rakat.counter.Mark
import app.rakat.counter.TrackerStats
import app.rakat.counter.TrackerStore
import app.rakat.counter.hijriText
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun CalendarScreen(store: TrackerStore, version: Int, onChanged: () -> Unit) {
    val today = LocalDate.now()
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val month = YearMonth.parse(monthText)
    var selectedDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var allTime by rememberSaveable { mutableStateOf(false) }

    val records = remember(monthText, version) {
        store.range(month.atDay(1), month.atEndOfMonth()).associateBy { it.date }
    }
    val stats = remember(monthText, version, allTime) { store.stats(if (allTime) null else month, today) }
    val currentStreak = remember(version) { store.currentStreak(today) }
    val selected = LocalDate.ofEpochDay(selectedDay)
    val selectedRecord = remember(selectedDay, version) { store.get(selected) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionCard {
                MonthHeader(
                    month = month,
                    canGoNext = month.isBefore(YearMonth.from(today)),
                    onPrev = { monthText = month.minusMonths(1).toString() },
                    onNext = { monthText = month.plusMonths(1).toString() },
                )
                Spacer(Modifier.height(12.dp))
                MonthGrid(month, records, today, selectedDay) { selectedDay = it.toEpochDay() }
                Spacer(Modifier.height(14.dp))
                Legend()
            }
        }
        if (!selected.isAfter(today)) {
            item {
                Column(Modifier.padding(start = 4.dp, top = 6.dp)) {
                    Text(
                        selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val hijri = hijriText(selected)
                    if (hijri.isNotEmpty()) {
                        Text(hijri, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(Fard.entries) { fard ->
                PrayerRow(fard, selectedRecord.marks[fard.ordinal], compact = true, onMark = { m ->
                    store.set(selected, fard, m)
                    onChanged()
                })
            }
        }
        item { StatsCard(stats, currentStreak, allTime, month) { allTime = it } }
    }
}

@Composable
private fun MonthHeader(month: YearMonth, canGoNext: Boolean, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
        }
        Text(
            month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
            style = MaterialTheme.typography.titleLarge,
            fontFamily = FontFamily.Serif,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    records: Map<LocalDate, DayRecord>,
    today: LocalDate,
    selectedDay: Long,
    onSelect: (LocalDate) -> Unit,
) {
    val firstDow = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val lead = (month.atDay(1).dayOfWeek.value - firstDow.value + 7) % 7
    val length = month.lengthOfMonth()
    val rows = (lead + length + 6) / 7

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until 7) {
                Text(
                    firstDow.plus(i.toLong()).getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        for (r in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0 until 7) {
                    val day = r * 7 + c - lead + 1
                    if (day < 1 || day > length) {
                        Spacer(Modifier.weight(1f).aspectRatio(0.82f))
                    } else {
                        val d = month.atDay(day)
                        DayCell(
                            date = d,
                            record = records[d],
                            today = today,
                            selected = d.toEpochDay() == selectedDay,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelect(d) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    record: DayRecord?,
    today: LocalDate,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val future = date.isAfter(today)
    val prayed = record?.prayed ?: 0
    val missed = record?.missed ?: 0
    val scheme = MaterialTheme.colorScheme
    val bg = when {
        future -> Color.Transparent
        prayed == 5 -> PrayedGreen.copy(alpha = 0.24f)
        missed > 0 -> MissedRed.copy(alpha = 0.13f)
        prayed > 0 -> Gold.copy(alpha = 0.2f)
        else -> scheme.surfaceVariant.copy(alpha = 0.6f)
    }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .aspectRatio(0.82f)
            .clip(shape)
            .background(bg)
            .then(if (selected) Modifier.border(2.dp, scheme.primary, shape) else Modifier)
            .clickable(enabled = !future, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            "${date.dayOfMonth}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal,
            color = when {
                date == today -> scheme.primary
                future -> scheme.onSurface.copy(alpha = 0.3f)
                else -> scheme.onSurface
            },
        )
        if (!future) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                (record?.marks ?: List(5) { Mark.NONE }).forEach { m ->
                    Dot(
                        when (m) {
                            Mark.PRAYED -> PrayedGreen
                            Mark.MISSED -> MissedRed
                            Mark.NONE -> scheme.onSurfaceVariant.copy(alpha = 0.25f)
                        },
                        size = 4.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun Legend() {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(PrayedGreen, "All 5 prayed")
        LegendItem(Gold, "Some prayed")
        LegendItem(MissedRed, "Missed")
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(color)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatsCard(
    stats: TrackerStats,
    currentStreak: Int,
    allTime: Boolean,
    month: YearMonth,
    onScope: (Boolean) -> Unit,
) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Your progress",
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !allTime,
                onClick = { onScope(false) },
                label = { Text(month.format(DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH))) },
            )
            FilterChip(selected = allTime, onClick = { onScope(true) }, label = { Text("All time") })
        }
        Spacer(Modifier.height(16.dp))

        if (stats.days == 0) {
            Text(
                "Mark your prayers on the Today tab to see your progress here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
                Donut(stats.prayed, stats.missed, stats.unmarked, Modifier.fillMaxSize())
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${stats.prayedPercent}%",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("prayed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatLine(PrayedGreen, "Prayed", stats.prayed)
                StatLine(MissedRed, "Missed", stats.missed)
                StatLine(MaterialTheme.colorScheme.outline, "Not marked", stats.unmarked)
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Current streak", "$currentStreak", "days", Modifier.weight(1f))
            StatTile("Best streak", "${stats.bestStreak}", "days", Modifier.weight(1f))
            StatTile("Perfect days", "${stats.perfectDays}", "of ${stats.days}", Modifier.weight(1f))
        }

        Spacer(Modifier.height(18.dp))
        Text("By prayer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Fard.entries.forEach { f ->
                val (p, m) = stats.perPrayer[f.ordinal]
                PrayerBar(f, p, m, stats.days)
            }
        }
    }
}

@Composable
private fun StatLine(color: Color, label: String, value: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(color, 10.dp)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(84.dp))
        Text("$value", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StatTile(label: String, value: String, unit: String, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .padding(12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(4.dp))
            Text(
                unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
    }
}

@Composable
private fun PrayerBar(fard: Fard, prayed: Int, missed: Int, days: Int) {
    val rest = (days - prayed - missed).coerceAtLeast(0)
    Row(verticalAlignment = Alignment.CenterVertically) {
        TimeBadge(fard, 26.dp)
        Spacer(Modifier.width(8.dp))
        Text(fard.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(64.dp))
        Box(
            Modifier
                .weight(1f)
                .height(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(Modifier.fillMaxSize()) {
                if (prayed > 0) Box(Modifier.weight(prayed.toFloat()).fillMaxHeight().background(PrayedGreen))
                if (missed > 0) Box(Modifier.weight(missed.toFloat()).fillMaxHeight().background(MissedRed))
                if (rest > 0) Spacer(Modifier.weight(rest.toFloat()))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            "$prayed/$days",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(44.dp),
        )
    }
}
