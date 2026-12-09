package app.rakat.counter

/**
 * Turns a noisy "something is close to the phone" signal into clean sujood events.
 *
 * - The signal must stay NEAR for [minNearMs] before a sujood counts (filters a hand passing by).
 * - It must then stay FAR for [minFarMs] before the next sujood can count
 *   (the short sitting between the two sujood is enough).
 * - Nothing counts until the signal has been FAR once ("armed"), so putting the phone
 *   down with your hand over it does not count as a sujood.
 */
class SujoodDetector(
    private val minNearMs: Long = 600,
    private val minFarMs: Long = 600,
    private val armFarMs: Long = 500,
    private val onSujood: () -> Unit,
) {
    var isConfirmedNear: Boolean = false
        private set
    var isArmed: Boolean = false
        private set

    private var rawNear = false
    private var rawSince = 0L

    fun reset(nowMs: Long) {
        isConfirmedNear = false
        isArmed = false
        rawNear = false
        rawSince = nowMs
    }

    /** Call regularly (e.g. every 100 ms) with the latest raw reading. */
    fun update(near: Boolean, nowMs: Long) {
        if (near != rawNear) {
            rawNear = near
            rawSince = nowMs
        }
        val heldMs = nowMs - rawSince

        if (!isArmed) {
            if (!rawNear && heldMs >= armFarMs) isArmed = true
            return
        }

        if (!isConfirmedNear && rawNear && heldMs >= minNearMs) {
            isConfirmedNear = true
            onSujood()
        } else if (isConfirmedNear && !rawNear && heldMs >= minFarMs) {
            isConfirmedNear = false
        }
    }
}
