package app.rakat.counter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.rakat.counter.ui.CalendarScreen
import app.rakat.counter.ui.CounterScreen
import app.rakat.counter.ui.RakatTheme
import app.rakat.counter.ui.TodayScreen

class MainActivity : ComponentActivity() {

    /** Bumped on every resume so screens re-read data (e.g. a prayer auto-marked by the counter). */
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = Settings(this)
        val store = TrackerStore(this)
        if (settings.reminderOn) Reminders.ensure(this, settings.reminderHour, settings.reminderMinute)

        setContent {
            RakatTheme {
                RakatApp(settings, store, resumeTick.intValue)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }
}

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Today", Icons.Filled.CheckCircle),
    Tab("Calendar", Icons.Filled.DateRange),
    Tab("Counter", Icons.Filled.PlayArrow),
)

@Composable
private fun RakatApp(settings: Settings, store: TrackerStore, resumeTick: Int) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var edits by remember { mutableIntStateOf(0) }
    val version = edits + resumeTick * 100_000

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                0 -> TodayScreen(store, settings, version) { edits++ }
                1 -> CalendarScreen(store, version) { edits++ }
                else -> CounterScreen(settings)
            }
        }
    }
}
