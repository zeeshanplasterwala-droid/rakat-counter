@file:OptIn(ExperimentalMaterial3Api::class)

package app.rakat.counter.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.rakat.counter.Fard
import app.rakat.counter.Mark
import kotlin.math.cos
import kotlin.math.sin

/** Round badge with a sky gradient and a sun/moon glyph for the time of each prayer. */
@Composable
fun TimeBadge(fard: Fard, size: Dp = 48.dp) {
    val colors = when (fard) {
        Fard.FAJR -> listOf(Color(0xFF34407E), Color(0xFFE79A9A))
        Fard.DHUHR -> listOf(Color(0xFF2C86D1), Color(0xFF8FCBF2))
        Fard.ASR -> listOf(Color(0xFFD9932E), Color(0xFFF4D27C))
        Fard.MAGHRIB -> listOf(Color(0xFFB8486A), Color(0xFFF2985A))
        Fard.ISHA -> listOf(Color(0xFF0F1633), Color(0xFF34407A))
    }
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.verticalGradient(colors))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val r = this.size.minDimension * 0.2f
            val glyph = Color.White.copy(alpha = 0.95f)
            val horizonStroke = w * 0.045f
            when (fard) {
                Fard.FAJR, Fard.MAGHRIB -> {
                    val horizon = h * if (fard == Fard.FAJR) 0.64f else 0.6f
                    val sunY = horizon + if (fard == Fard.FAJR) -r * 0.1f else r * 0.35f
                    clipRect(bottom = horizon) { drawCircle(glyph, r * 1.1f, Offset(w / 2, sunY)) }
                    drawLine(
                        glyph, Offset(w * 0.2f, horizon), Offset(w * 0.8f, horizon),
                        strokeWidth = horizonStroke, cap = StrokeCap.Round
                    )
                }
                Fard.DHUHR -> {
                    val c = Offset(w / 2, h / 2)
                    drawCircle(glyph, r, c)
                    for (i in 0 until 8) {
                        val a = Math.toRadians(i * 45.0)
                        val x1 = c.x + cos(a).toFloat() * r * 1.55f
                        val y1 = c.y + sin(a).toFloat() * r * 1.55f
                        val x2 = c.x + cos(a).toFloat() * r * 2.05f
                        val y2 = c.y + sin(a).toFloat() * r * 2.05f
                        drawLine(glyph, Offset(x1, y1), Offset(x2, y2), strokeWidth = horizonStroke, cap = StrokeCap.Round)
                    }
                }
                Fard.ASR -> {
                    drawCircle(glyph, r * 1.05f, Offset(w * 0.58f, h * 0.56f))
                    drawCircle(glyph.copy(alpha = 0.35f), r * 1.6f, Offset(w * 0.58f, h * 0.56f))
                }
                Fard.ISHA -> {
                    val c = Offset(w * 0.46f, h * 0.52f)
                    val outer = Path().apply { addOval(Rect(c, r * 1.35f)) }
                    val inner = Path().apply { addOval(Rect(Offset(c.x + r * 0.7f, c.y - r * 0.35f), r * 1.15f)) }
                    val crescent = Path().apply { op(outer, inner, PathOperation.Difference) }
                    drawPath(crescent, glyph)
                    drawCircle(glyph, w * 0.03f, Offset(w * 0.72f, h * 0.3f))
                    drawCircle(glyph.copy(alpha = 0.7f), w * 0.02f, Offset(w * 0.78f, h * 0.48f))
                }
            }
        }
    }
}

/** Pill button that fills with [color] when selected. */
@Composable
fun MarkButton(
    text: String,
    icon: ImageVector,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(if (selected) color else Color.Transparent, label = "markBg")
    val fg by animateColorAsState(
        if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, label = "markFg"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = bg,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, color = fg, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** One prayer with Prayed / Missed toggles. Tapping a selected button again clears it. */
@Composable
fun PrayerRow(fard: Fard, mark: Mark, onMark: (Mark) -> Unit, compact: Boolean = false) {
    val target = when (mark) {
        Mark.PRAYED -> PrayedGreen.copy(alpha = 0.12f)
        Mark.MISSED -> MissedRed.copy(alpha = 0.12f)
        Mark.NONE -> MaterialTheme.colorScheme.surface
    }
    val container by animateColorAsState(target, label = "rowBg")
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = if (mark == Mark.NONE) 1.dp else 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeBadge(fard, if (compact) 40.dp else 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(fard.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(fard.arabic, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            MarkButton(
                "Prayed", Icons.Filled.Check, mark == Mark.PRAYED, PrayedGreen,
                onClick = { onMark(if (mark == Mark.PRAYED) Mark.NONE else Mark.PRAYED) },
            )
            Spacer(Modifier.width(6.dp))
            MarkButton(
                "Missed", Icons.Filled.Close, mark == Mark.MISSED, MissedRed,
                onClick = { onMark(if (mark == Mark.MISSED) Mark.NONE else Mark.MISSED) },
            )
        }
    }
}

/** Ring of five segments, one per prayer: gold = prayed, red = missed, faint = not marked. */
@Composable
fun SegmentRing(marks: List<Mark>, modifier: Modifier = Modifier, stroke: Dp = 9.dp, track: Color = Color.White.copy(alpha = 0.18f)) {
    Canvas(modifier) {
        val sw = stroke.toPx()
        val gap = 10f
        val arcSize = Size(size.width - sw, size.height - sw)
        marks.forEachIndexed { i, m ->
            val color = when (m) {
                Mark.PRAYED -> Gold
                Mark.MISSED -> MissedRed
                Mark.NONE -> track
            }
            drawArc(
                color = color,
                startAngle = -90f + i * 72f + gap / 2,
                sweepAngle = 72f - gap,
                useCenter = false,
                topLeft = Offset(sw / 2, sw / 2),
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
        }
    }
}

/** Donut of prayed / missed / not marked. */
@Composable
fun Donut(prayed: Int, missed: Int, unmarked: Int, modifier: Modifier = Modifier, stroke: Dp = 14.dp) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier) {
        val sw = stroke.toPx()
        val arcSize = Size(size.width - sw, size.height - sw)
        val tl = Offset(sw / 2, sw / 2)
        drawArc(track, 0f, 360f, false, tl, arcSize, style = Stroke(sw))
        val total = (prayed + missed + unmarked).toFloat()
        if (total <= 0f) return@Canvas
        var start = -90f
        listOf(prayed to PrayedGreen, missed to MissedRed).forEach { (n, c) ->
            if (n > 0) {
                val sweep = 360f * n / total
                drawArc(c, start, sweep, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Butt))
                start += sweep
            }
        }
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}
