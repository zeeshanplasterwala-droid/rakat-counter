package app.rakat.counter

import android.content.Context
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** The five daily (fard) prayers tracked in the Today and Calendar tabs. */
enum class Fard(val label: String, val arabic: String) {
    FAJR("Fajr", "الفجر"),
    DHUHR("Dhuhr", "الظهر"),
    ASR("Asr", "العصر"),
    MAGHRIB("Maghrib", "المغرب"),
    ISHA("Isha", "العشاء"),
}

enum class Mark(val code: Char) {
    NONE('-'), PRAYED('P'), MISSED('M');

    companion object {
        fun of(c: Char): Mark = entries.firstOrNull { it.code == c } ?: NONE
    }
}

data class DayRecord(val date: LocalDate, val marks: List<Mark>) {
    val prayed: Int get() = marks.count { it == Mark.PRAYED }
    val missed: Int get() = marks.count { it == Mark.MISSED }
    val unmarked: Int get() = marks.count { it == Mark.NONE }
    val isPerfect: Boolean get() = prayed == 5
}

data class TrackerStats(
    val days: Int,
    val prayed: Int,
    val missed: Int,
    val unmarked: Int,
    /** Per prayer (Fajr..Isha): prayed count, missed count. */
    val perPrayer: List<Pair<Int, Int>>,
    val perfectDays: Int,
    val bestStreak: Int,
) {
    val prayedPercent: Int get() = if (days == 0) 0 else prayed * 100 / (days * 5)
}

/**
 * Stores one short string per day on the phone, e.g. "PPM-P"
 * (P = prayed, M = missed, - = not marked) for Fajr..Isha.
 */
class TrackerStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("tracker", Context.MODE_PRIVATE)

    fun get(date: LocalDate): DayRecord {
        val s = prefs.getString(key(date), null) ?: EMPTY
        return DayRecord(date, List(5) { i -> Mark.of(s.getOrElse(i) { '-' }) })
    }

    fun set(date: LocalDate, fard: Fard, mark: Mark) {
        val marks = get(date).marks.toMutableList()
        marks[fard.ordinal] = mark
        val s = marks.joinToString("") { it.code.toString() }
        val edit = prefs.edit()
        if (s == EMPTY) edit.remove(key(date)) else edit.putString(key(date), s)
        edit.apply()
    }

    fun range(from: LocalDate, to: LocalDate): List<DayRecord> {
        val out = ArrayList<DayRecord>()
        var d = from
        while (!d.isAfter(to)) {
            out += get(d)
            d = d.plusDays(1)
        }
        return out
    }

    fun firstTrackedDate(): LocalDate? = prefs.all.keys
        .filter { it.startsWith(PREFIX) }
        .mapNotNull { runCatching { LocalDate.parse(it.removePrefix(PREFIX)) }.getOrNull() }
        .minOrNull()

    /** Consecutive days with all 5 prayed, ending today (or yesterday if today isn't done yet). */
    fun currentStreak(today: LocalDate): Int {
        var d = if (get(today).isPerfect) today else today.minusDays(1)
        var n = 0
        while (get(d).isPerfect) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    /** Stats for one month (up to today), or all time when [month] is null. */
    fun stats(month: YearMonth?, today: LocalDate): TrackerStats {
        val start = month?.atDay(1) ?: (firstTrackedDate() ?: today)
        val monthEnd = month?.atEndOfMonth() ?: today
        val end = if (monthEnd.isAfter(today)) today else monthEnd
        if (start.isAfter(end)) return TrackerStats(0, 0, 0, 0, List(5) { 0 to 0 }, 0, 0)

        val recs = range(start, end)
        var best = 0
        var run = 0
        recs.forEach { r ->
            if (r.isPerfect) { run++; if (run > best) best = run } else run = 0
        }
        return TrackerStats(
            days = recs.size,
            prayed = recs.sumOf { it.prayed },
            missed = recs.sumOf { it.missed },
            unmarked = recs.sumOf { it.unmarked },
            perPrayer = List(5) { i ->
                recs.count { it.marks[i] == Mark.PRAYED } to recs.count { it.marks[i] == Mark.MISSED }
            },
            perfectDays = recs.count { it.isPerfect },
            bestStreak = best,
        )
    }

    private fun key(d: LocalDate) = PREFIX + d.toString()

    private companion object {
        const val PREFIX = "d_"
        const val EMPTY = "-----"
    }
}

/** Islamic (Umm al-Qura) date, e.g. "19 Jumada II 1448 AH". Empty if the phone can't format it. */
fun hijriText(date: LocalDate): String = try {
    val millis = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val fmt = android.icu.text.SimpleDateFormat(
        "d MMMM y",
        android.icu.util.ULocale("en@calendar=islamic-umalqura")
    )
    fmt.format(java.util.Date(millis)) + " AH"
} catch (e: Exception) {
    ""
}
