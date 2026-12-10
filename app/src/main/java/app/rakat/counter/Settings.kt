package app.rakat.counter

import android.content.Context

enum class Prayer(val label: String, val rakats: Int) {
    FAJR("Fajr", 2),
    DHUHR("Dhuhr", 4),
    ASR("Asr", 4),
    MAGHRIB("Maghrib", 3),
    ISHA("Isha", 4),
    WITR("Witr", 3),
    CUSTOM("Custom", 2),
}

enum class DetectionMode(val useCamera: Boolean, val useProximity: Boolean) {
    CAMERA_AND_PROXIMITY(true, true),
    CAMERA_ONLY(true, false),
    PROXIMITY_ONLY(false, true),
}

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var prayer: Prayer
        get() = Prayer.entries.getOrElse(prefs.getInt("prayer", 1)) { Prayer.DHUHR }
        set(v) = prefs.edit().putInt("prayer", v.ordinal).apply()

    var customRakats: Int
        get() = prefs.getInt("custom_rakats", 2)
        set(v) = prefs.edit().putInt("custom_rakats", v.coerceIn(1, 20)).apply()

    var mode: DetectionMode
        get() = DetectionMode.entries.getOrElse(prefs.getInt("mode", 0)) { DetectionMode.CAMERA_AND_PROXIMITY }
        set(v) = prefs.edit().putInt("mode", v.ordinal).apply()

    /** Screen brightness on the prayer screen, 1..40 (%). */
    var brightnessPct: Int
        get() = prefs.getInt("brightness", 5)
        set(v) = prefs.edit().putInt("brightness", v.coerceIn(1, 40)).apply()

    /** Camera sensitivity 0..100 -> nearRatio 0.20..0.60 */
    var cameraSensitivity: Int
        get() = prefs.getInt("cam_sens", 40)
        set(v) = prefs.edit().putInt("cam_sens", v.coerceIn(0, 100)).apply()

    val cameraNearRatio: Float get() = 0.20f + cameraSensitivity / 100f * 0.40f

    var vibrateOnRakat: Boolean
        get() = prefs.getBoolean("vibrate", false)
        set(v) = prefs.edit().putBoolean("vibrate", v).apply()

    var reminderOn: Boolean
        get() = prefs.getBoolean("reminder_on", false)
        set(v) = prefs.edit().putBoolean("reminder_on", v).apply()

    var reminderHour: Int
        get() = prefs.getInt("reminder_hour", 22)
        set(v) = prefs.edit().putInt("reminder_hour", v).apply()

    var reminderMinute: Int
        get() = prefs.getInt("reminder_minute", 0)
        set(v) = prefs.edit().putInt("reminder_minute", v).apply()

    fun rakatsFor(p: Prayer): Int = if (p == Prayer.CUSTOM) customRakats else p.rakats
}
