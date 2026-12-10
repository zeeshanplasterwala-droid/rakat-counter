package app.rakat.counter

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.random.Random

/**
 * The "always-on" prayer screen: pure black, very dim, kept awake and shown over the
 * lock screen. Counts sujood from the camera and/or proximity sensor.
 */
class PrayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_NAME = "name"
        const val EXTRA_RAKATS = "rakats"
        /** Index of the fard prayer (Fajr..Isha) to mark as prayed when finished, or -1. */
        const val EXTRA_FARD = "fard"
        private const val TICK_MS = 100L
        private const val GET_READY_MS = 5000L
        private const val TOUCH_LOCK_MS = 1500L
        private const val CONTROLS_VISIBLE_MS = 5000L
        private const val SHIFT_EVERY_MS = 30_000L
        private const val MAX_LIST_LINES = 4
    }

    private lateinit var settings: Settings
    private lateinit var counter: RakatCounter
    private lateinit var detector: SujoodDetector
    private var proximity: ProximitySource? = null
    private var camera: CameraDarknessSource? = null
    private var prayerName = ""
    private var fardIndex = -1

    private val handler = Handler(Looper.getMainLooper())
    private var openedAt = 0L
    private var detecting = false
    private var lastRawNearAt = 0L
    private var lastShiftAt = 0L
    private var controlsHideAt = 0L
    private var dotOn = false

    private lateinit var content: View
    private lateinit var tvPrayer: TextView
    private lateinit var tvRakat: TextView
    private lateinit var tvOf: TextView
    private lateinit var tvRakatList: TextView
    private lateinit var tvHint: TextView
    private lateinit var tvStatus: TextView
    private lateinit var sensorDot: View
    private lateinit var controls: View

    private val tick = object : Runnable {
        override fun run() {
            onTick()
            handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = Settings(this)
        prayerName = intent.getStringExtra(EXTRA_NAME) ?: ""
        fardIndex = intent.getIntExtra(EXTRA_FARD, -1)
        counter = RakatCounter(intent.getIntExtra(EXTRA_RAKATS, 2).coerceAtLeast(1))
        detector = SujoodDetector(onSujood = ::onSujood)

        setupWindow()
        setContentView(R.layout.activity_prayer)
        hideSystemBars()

        content = findViewById(R.id.content)
        tvPrayer = findViewById(R.id.tvPrayer)
        tvRakat = findViewById(R.id.tvRakat)
        tvOf = findViewById(R.id.tvOf)
        tvRakatList = findViewById(R.id.tvRakatList)
        tvHint = findViewById(R.id.tvHint)
        tvStatus = findViewById(R.id.tvStatus)
        sensorDot = findViewById(R.id.sensorDot)
        controls = findViewById(R.id.controls)

        findViewById<View>(R.id.root).setOnClickListener { onScreenTapped() }
        findViewById<Button>(R.id.btnUndo).setOnClickListener {
            if (touchAllowed()) { counter.removeSujood(); keepControls(); render() }
        }
        findViewById<Button>(R.id.btnAdd).setOnClickListener {
            if (touchAllowed()) { counter.addSujood(); keepControls(); render() }
        }
        findViewById<Button>(R.id.btnFinish).setOnClickListener {
            if (touchAllowed()) finish()
        }

        if (settings.mode.useProximity) {
            ProximitySource(this).takeIf { it.isAvailable }?.let { proximity = it }
        }
        val camGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (settings.mode.useCamera && camGranted) {
            camera = CameraDarknessSource(this, this, settings.cameraNearRatio).also { it.start() }
        }

        openedAt = SystemClock.elapsedRealtime()
        render()
    }

    override fun onStart() {
        super.onStart()
        proximity?.start()
        if (detecting) detector.reset(SystemClock.elapsedRealtime())
        handler.post(tick)
    }

    override fun onStop() {
        handler.removeCallbacks(tick)
        proximity?.stop()
        super.onStop()
    }

    override fun onDestroy() {
        camera?.stop()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- window

    private fun setupWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val lp = window.attributes
        lp.screenBrightness = settings.brightnessPct / 100f
        window.attributes = lp
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val c = WindowCompat.getInsetsController(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    // ---------------------------------------------------------------- loop

    private fun onTick() {
        val now = SystemClock.elapsedRealtime()
        val rawNear = (proximity?.isNear == true) || (camera?.isNear == true)
        if (rawNear) lastRawNearAt = now

        if (!detecting) {
            val left = GET_READY_MS - (now - openedAt)
            if (left <= 0) {
                detecting = true
                detector.reset(now)
                render()
            } else {
                tvHint.text = getString(R.string.get_ready, ((left + 999) / 1000).toInt())
            }
        } else {
            detector.update(rawNear, now)
        }

        if (rawNear != dotOn) {
            dotOn = rawNear
            sensorDot.setBackgroundResource(if (rawNear) R.drawable.dot_on else R.drawable.dot_off)
        }
        if (rawNear && controls.visibility == View.VISIBLE) controls.visibility = View.GONE
        if (controls.visibility == View.VISIBLE && now > controlsHideAt) controls.visibility = View.GONE

        if (now - lastShiftAt > SHIFT_EVERY_MS) {
            lastShiftAt = now
            shiftForBurnIn()
        }
        updateStatus()
    }

    private fun onSujood() {
        val event = counter.addSujood()
        if (event == RakatCounter.Event.PRAYER_COMPLETED && fardIndex in Fard.entries.indices) {
            TrackerStore(this).set(java.time.LocalDate.now(), Fard.entries[fardIndex], Mark.PRAYED)
        }
        if (settings.vibrateOnRakat) {
            when (event) {
                RakatCounter.Event.RAKAT_COMPLETED -> vibrate(60)
                RakatCounter.Event.PRAYER_COMPLETED -> vibrate(250)
                else -> Unit
            }
        }
        render()
    }

    // ---------------------------------------------------------------- UI

    private fun render() {
        val total = counter.totalRakats
        tvPrayer.text = getString(R.string.prayer_header, prayerName, total)

        tvRakatList.text = buildRakatList()

        if (counter.isComplete) {
            tvRakat.text = getString(R.string.check_mark)
            tvOf.text = getString(R.string.all_done, total, total)
            if (detecting) {
                tvHint.text = if (counter.extraSujood > 0)
                    getString(R.string.sahw, counter.extraSujood)
                else getString(R.string.final_tashahhud)
            }
            return
        }

        tvRakat.text = counter.currentRakat.toString()
        tvOf.text = getString(R.string.of_total, total)
        if (detecting) {
            tvHint.text = when {
                counter.isMiddleTashahhud -> getString(R.string.middle_tashahhud)
                counter.completedRakats > 0 && counter.sujoodInCurrentRakat == 0 ->
                    getString(R.string.done_so_far, counter.completedRakats)
                else -> ""
            }
        }
    }

    /**
     * One line per rakat with a tick for each sujood done:
     *   Rakat 1  ✓ ✓
     *   Rakat 2  ✓ ○   <- current rakat, brightest
     *   Rakat 3  ○ ○
     * Long prayers (e.g. 8 or 20 rakats) show a 4-line window around the current rakat.
     */
    private fun buildRakatList(): CharSequence {
        val total = counter.totalRakats
        val current = if (counter.isComplete) total else counter.currentRakat
        val first = if (total <= MAX_LIST_LINES) 1
        else (current - 2).coerceIn(1, total - MAX_LIST_LINES + 1)
        val last = minOf(total, first + MAX_LIST_LINES - 1)

        val colDone = ContextCompat.getColor(this, R.color.aod_mid)
        val colNow = ContextCompat.getColor(this, R.color.aod_main)
        val colLater = ContextCompat.getColor(this, R.color.aod_faint)
        val width = total.toString().length

        val sb = SpannableStringBuilder()
        for (r in first..last) {
            val done = counter.sujoodDoneIn(r)
            val ticks = (1..2).joinToString(" ") { i -> if (i <= done) "✓" else "○" }
            val line = getString(R.string.rakat_line, r.toString().padStart(width), ticks)
            val start = sb.length
            sb.append(line)
            val color = when {
                r == current && !counter.isComplete -> colNow
                done == 2 -> colDone
                else -> colLater
            }
            sb.setSpan(ForegroundColorSpan(color), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (r == current && !counter.isComplete) {
                sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (r < last) sb.append('\n')
        }
        return sb
    }

    private fun updateStatus() {
        val parts = mutableListOf<String>()
        camera?.let {
            parts += getString(
                when (it.status) {
                    CameraDarknessSource.Status.STARTING -> R.string.cam_starting
                    CameraDarknessSource.Status.OK -> R.string.cam_ok
                    CameraDarknessSource.Status.TOO_DARK -> R.string.cam_dark
                    CameraDarknessSource.Status.UNAVAILABLE -> R.string.cam_unavailable
                }
            )
        }
        if (proximity != null) parts += getString(R.string.prox_ok)
        else if (settings.mode.useProximity) parts += getString(R.string.prox_missing)
        if (parts.isEmpty()) parts += getString(R.string.no_sensor)
        val text = parts.joinToString("  ·  ")
        if (tvStatus.text.toString() != text) tvStatus.text = text
    }

    private fun shiftForBurnIn() {
        val px = 12 * resources.displayMetrics.density
        content.translationX = Random.nextFloat() * 2 * px - px
        content.translationY = Random.nextFloat() * 2 * px - px
    }

    // ---------------------------------------------------------------- touch

    /** Ignore touches while (or just after) the face is over the phone. */
    private fun touchAllowed(): Boolean =
        SystemClock.elapsedRealtime() - lastRawNearAt > TOUCH_LOCK_MS

    private fun onScreenTapped() {
        if (!touchAllowed()) return
        if (controls.visibility == View.VISIBLE) {
            controls.visibility = View.GONE
        } else {
            controls.visibility = View.VISIBLE
            keepControls()
        }
    }

    private fun keepControls() {
        controlsHideAt = SystemClock.elapsedRealtime() + CONTROLS_VISIBLE_MS
    }

    @Suppress("DEPRECATION")
    private fun vibrate(ms: Long) {
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            getSystemService(VIBRATOR_SERVICE) as? Vibrator
        }
        v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
