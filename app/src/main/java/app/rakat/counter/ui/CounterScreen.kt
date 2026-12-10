@file:OptIn(ExperimentalMaterial3Api::class)

package app.rakat.counter.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.rakat.counter.DetectionMode
import app.rakat.counter.Fard
import app.rakat.counter.Prayer
import app.rakat.counter.PrayerActivity
import app.rakat.counter.R
import app.rakat.counter.Settings
import kotlin.math.roundToInt

@Composable
fun CounterScreen(settings: Settings) {
    val ctx = LocalContext.current
    var prayer by remember { mutableStateOf(settings.prayer) }
    var custom by remember { mutableIntStateOf(settings.customRakats) }
    var mode by remember { mutableStateOf(settings.mode) }
    var brightness by remember { mutableFloatStateOf(settings.brightnessPct.toFloat()) }
    var sensitivity by remember { mutableFloatStateOf(settings.cameraSensitivity.toFloat()) }
    var vibrate by remember { mutableStateOf(settings.vibrateOnRakat) }
    var showHelp by rememberSaveable { mutableStateOf(false) }

    fun launchPrayer() {
        val p = settings.prayer
        ctx.startActivity(
            Intent(ctx, PrayerActivity::class.java)
                .putExtra(PrayerActivity.EXTRA_NAME, p.label)
                .putExtra(PrayerActivity.EXTRA_RAKATS, settings.rakatsFor(p))
                .putExtra(PrayerActivity.EXTRA_FARD, Fard.entries.firstOrNull { it.name == p.name }?.ordinal ?: -1)
        )
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            Toast.makeText(ctx, R.string.camera_denied, Toast.LENGTH_LONG).show()
            mode = DetectionMode.PROXIMITY_ONLY
            settings.mode = mode
        }
        launchPrayer()
    }

    fun start() {
        val hasCamera = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (settings.mode.useCamera && !hasCamera) cameraPermission.launch(Manifest.permission.CAMERA) else launchPrayer()
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(HeaderBrush)
                    .padding(20.dp)
            ) {
                Column {
                    Text("RAKAT COUNTER", color = Gold, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${prayer.label} · ${if (prayer == Prayer.CUSTOM) custom else prayer.rakats} rakats",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = FontFamily.Serif,
                    )
                    Text(
                        "Lay the phone on your mat. Each sujood is counted and shown on a dim screen.",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { start() },
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF2A1E05)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start prayer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            SectionCard {
                CardTitle("Prayer")
                val options = Prayer.entries
                options.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                        pair.forEach { p ->
                            PrayerOption(
                                prayer = p,
                                rakats = if (p == Prayer.CUSTOM) custom else p.rakats,
                                selected = p == prayer,
                                modifier = Modifier.weight(1f),
                            ) {
                                prayer = p
                                settings.prayer = p
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                AnimatedVisibility(visible = prayer == Prayer.CUSTOM) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Rakats", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        OutlinedIconButtonText("−") {
                            settings.customRakats = custom - 1
                            custom = settings.customRakats
                        }
                        Text(
                            "$custom",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        OutlinedIconButtonText("+") {
                            settings.customRakats = custom + 1
                            custom = settings.customRakats
                        }
                    }
                }
            }
        }

        item {
            SectionCard {
                CardTitle("Detection")
                ModeOption(
                    "Camera + proximity sensor", "Recommended", mode == DetectionMode.CAMERA_AND_PROXIMITY,
                ) { mode = DetectionMode.CAMERA_AND_PROXIMITY; settings.mode = mode }
                ModeOption("Front camera only", "Needs some light in the room", mode == DetectionMode.CAMERA_ONLY) {
                    mode = DetectionMode.CAMERA_ONLY; settings.mode = mode
                }
                ModeOption("Proximity sensor only", "Best in the dark", mode == DetectionMode.PROXIMITY_ONLY) {
                    mode = DetectionMode.PROXIMITY_ONLY; settings.mode = mode
                }
            }
        }

        item {
            SectionCard {
                CardTitle("Screen and feedback")
                LabeledValue("Screen brightness while praying", "${brightness.roundToInt()}%")
                Slider(
                    value = brightness,
                    onValueChange = { brightness = it; settings.brightnessPct = it.roundToInt() },
                    valueRange = 1f..40f,
                )
                LabeledValue("Camera sensitivity", "${sensitivity.roundToInt()}")
                Slider(
                    value = sensitivity,
                    onValueChange = { sensitivity = it; settings.cameraSensitivity = it.roundToInt() },
                    valueRange = 0f..100f,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Vibrate after each rakat", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it; settings.vibrateOnRakat = it })
                }
            }
        }

        item {
            SectionCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showHelp = !showHelp },
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "How to place your phone",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        if (showHelp) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                    )
                }
                AnimatedVisibility(visible = showHelp) {
                    Text(
                        "1. Tap Start prayer. You have 5 seconds to put the phone down.\n" +
                            "2. Lay it flat, screen up, just in front of where your forehead goes, bottom edge towards you.\n" +
                            "3. In each sujood your face comes over the phone. Two sujood make one rakat.\n" +
                            "4. The small dot in the corner lights up when the phone sees you.\n" +
                            "5. Tap the screen (not during sujood) to correct the count or finish.\n" +
                            "6. Don't press the power button while praying; it pauses counting.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CardTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 12.dp),
    )
}

@Composable
private fun PrayerOption(prayer: Prayer, rakats: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.5f),
        border = if (selected) BorderStroke(2.dp, scheme.primary) else null,
        modifier = modifier,
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PrayerBadge(prayer, 34.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(prayer.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("$rakats rakats", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PrayerBadge(prayer: Prayer, size: Dp) {
    val fard = when (prayer) {
        Prayer.WITR -> Fard.ISHA
        Prayer.CUSTOM -> null
        else -> Fard.entries.firstOrNull { it.name == prayer.name }
    }
    if (fard != null) {
        TimeBadge(fard, size)
    } else {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(Gold),
            contentAlignment = Alignment.Center,
        ) {
            Text("+", color = Color(0xFF2A1E05), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ModeOption(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LabeledValue(label: String, value: String) {
    Row(Modifier.padding(top = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun OutlinedIconButtonText(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, shape = CircleShape, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(44.dp)) {
        Text(text, style = MaterialTheme.typography.titleLarge)
    }
}
