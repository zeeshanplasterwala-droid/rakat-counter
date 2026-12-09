package app.rakat.counter

/**
 * Pure counting logic: every rakat ends with two sujood,
 * so rakats completed = sujood / 2.
 */
class RakatCounter(val totalRakats: Int) {

    var sujoodCount: Int = 0
        private set

    private val sujoodNeeded get() = totalRakats * 2

    val isComplete: Boolean get() = sujoodCount >= sujoodNeeded

    /** Rakats fully finished (both sujood done). */
    val completedRakats: Int get() = minOf(sujoodCount / 2, totalRakats)

    /** The rakat the person is currently in (1-based). */
    val currentRakat: Int get() = minOf(completedRakats + 1, totalRakats)

    /** Sujood already done inside the current rakat: 0 or 1 (2 once complete). */
    val sujoodInCurrentRakat: Int get() = if (isComplete) 2 else sujoodCount % 2

    /** Sujood beyond the required ones, e.g. sujood as-sahw. */
    val extraSujood: Int get() = maxOf(0, sujoodCount - sujoodNeeded)

    /** True while sitting for the middle tashahhud of a 3- or 4-rakat prayer. */
    val isMiddleTashahhud: Boolean
        get() = totalRakats > 2 && sujoodCount == 4

    /** How many sujood (0, 1 or 2) are done in a given rakat (1-based). */
    fun sujoodDoneIn(rakat: Int): Int =
        (sujoodCount - (rakat - 1) * 2).coerceIn(0, 2)

    enum class Event { FIRST_SUJOOD, RAKAT_COMPLETED, PRAYER_COMPLETED, EXTRA_SUJOOD }

    fun addSujood(): Event {
        sujoodCount++
        return when {
            sujoodCount > sujoodNeeded -> Event.EXTRA_SUJOOD
            sujoodCount == sujoodNeeded -> Event.PRAYER_COMPLETED
            sujoodCount % 2 == 0 -> Event.RAKAT_COMPLETED
            else -> Event.FIRST_SUJOOD
        }
    }

    fun removeSujood() {
        if (sujoodCount > 0) sujoodCount--
    }
}
