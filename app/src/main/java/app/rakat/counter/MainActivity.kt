package app.rakat.counter

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import android.content.res.Configuration
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    private lateinit var settings: Settings
    private lateinit var customRow: View
    private lateinit var tvCustom: TextView

    private val cameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                launchPrayer()
            } else {
                Toast.makeText(this, R.string.camera_denied, Toast.LENGTH_LONG).show()
                settings.mode = DetectionMode.PROXIMITY_ONLY
                recreate()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        settings = Settings(this)
        fitContentInsideSystemBars()

        customRow = findViewById(R.id.customRow)
        tvCustom = findViewById(R.id.tvCustom)

        setupPrayers()
        setupCustom()
        setupModes()
        setupSliders()

        val cbVibrate = findViewById<CheckBox>(R.id.cbVibrate)
        cbVibrate.isChecked = settings.vibrateOnRakat
        cbVibrate.setOnCheckedChangeListener { _, checked -> settings.vibrateOnRakat = checked }

        findViewById<Button>(R.id.btnStart).setOnClickListener { onStartClicked() }
    }

    /** Android 15+ draws apps edge-to-edge: keep the content clear of the status bar,
     *  navigation bar and camera cut-out so nothing (e.g. Fajr) is hidden. */
    private fun fitContentInsideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !isNight
        val root = findViewById<View>(R.id.mainRoot)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private fun setupPrayers() {
        val group = findViewById<RadioGroup>(R.id.prayerGroup)
        Prayer.entries.forEach { p ->
            val rb = RadioButton(this)
            rb.id = View.generateViewId()
            rb.text = if (p == Prayer.CUSTOM) getString(R.string.custom_sunnah)
            else getString(R.string.prayer_line, p.label, p.rakats)
            rb.textSize = 18f
            rb.tag = p
            group.addView(rb)
            if (p == settings.prayer) rb.isChecked = true
        }
        group.setOnCheckedChangeListener { g, checkedId ->
            val p = g.findViewById<RadioButton>(checkedId)?.tag as? Prayer ?: return@setOnCheckedChangeListener
            settings.prayer = p
            customRow.visibility = if (p == Prayer.CUSTOM) View.VISIBLE else View.GONE
        }
        customRow.visibility = if (settings.prayer == Prayer.CUSTOM) View.VISIBLE else View.GONE
    }

    private fun setupCustom() {
        tvCustom.text = settings.customRakats.toString()
        findViewById<Button>(R.id.btnMinus).setOnClickListener {
            settings.customRakats = settings.customRakats - 1
            tvCustom.text = settings.customRakats.toString()
        }
        findViewById<Button>(R.id.btnPlus).setOnClickListener {
            settings.customRakats = settings.customRakats + 1
            tvCustom.text = settings.customRakats.toString()
        }
    }

    private fun setupModes() {
        val group = findViewById<RadioGroup>(R.id.modeGroup)
        val labels = mapOf(
            DetectionMode.CAMERA_AND_PROXIMITY to R.string.mode_both,
            DetectionMode.CAMERA_ONLY to R.string.mode_camera,
            DetectionMode.PROXIMITY_ONLY to R.string.mode_proximity,
        )
        DetectionMode.entries.forEach { m ->
            val rb = RadioButton(this)
            rb.id = View.generateViewId()
            rb.text = getString(labels.getValue(m))
            rb.tag = m
            group.addView(rb)
            if (m == settings.mode) rb.isChecked = true
        }
        group.setOnCheckedChangeListener { g, checkedId ->
            val m = g.findViewById<RadioButton>(checkedId)?.tag as? DetectionMode ?: return@setOnCheckedChangeListener
            settings.mode = m
        }
    }

    private fun setupSliders() {
        val tvB = findViewById<TextView>(R.id.tvBrightness)
        val sbB = findViewById<SeekBar>(R.id.sbBrightness)
        sbB.progress = settings.brightnessPct - 1
        tvB.text = getString(R.string.brightness_label, settings.brightnessPct)
        sbB.setOnSeekBarChangeListener(simpleSeek { v ->
            settings.brightnessPct = v + 1
            tvB.text = getString(R.string.brightness_label, settings.brightnessPct)
        })

        val tvS = findViewById<TextView>(R.id.tvSensitivity)
        val sbS = findViewById<SeekBar>(R.id.sbSensitivity)
        sbS.progress = settings.cameraSensitivity
        tvS.text = getString(R.string.sensitivity_label, settings.cameraSensitivity)
        sbS.setOnSeekBarChangeListener(simpleSeek { v ->
            settings.cameraSensitivity = v
            tvS.text = getString(R.string.sensitivity_label, settings.cameraSensitivity)
        })
    }

    private fun onStartClicked() {
        val needsCamera = settings.mode.useCamera
        val hasCamera = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (needsCamera && !hasCamera) {
            cameraPermission.launch(Manifest.permission.CAMERA)
        } else {
            launchPrayer()
        }
    }

    private fun launchPrayer() {
        val p = settings.prayer
        startActivity(
            Intent(this, PrayerActivity::class.java)
                .putExtra(PrayerActivity.EXTRA_NAME, if (p == Prayer.CUSTOM) getString(R.string.custom) else p.label)
                .putExtra(PrayerActivity.EXTRA_RAKATS, settings.rakatsFor(p))
        )
    }

    private fun simpleSeek(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) onChange(progress)
        }
        override fun onStartTrackingTouch(sb: SeekBar?) = Unit
        override fun onStopTrackingTouch(sb: SeekBar?) = Unit
    }
}
