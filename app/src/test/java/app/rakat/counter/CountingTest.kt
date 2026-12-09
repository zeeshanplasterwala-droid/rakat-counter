package app.rakat.counter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CountingTest {

    @Test
    fun fourRakatPrayer() {
        val c = RakatCounter(4)
        assertEquals(1, c.currentRakat)
        assertEquals(RakatCounter.Event.FIRST_SUJOOD, c.addSujood())
        assertEquals(RakatCounter.Event.RAKAT_COMPLETED, c.addSujood())
        assertEquals(2, c.currentRakat)
        c.addSujood(); c.addSujood()
        assertTrue(c.isMiddleTashahhud)
        assertEquals(3, c.currentRakat)
        c.addSujood(); c.addSujood(); c.addSujood()
        assertFalse(c.isComplete)
        assertEquals(RakatCounter.Event.PRAYER_COMPLETED, c.addSujood())
        assertTrue(c.isComplete)
        assertEquals(4, c.completedRakats)
        assertEquals(RakatCounter.Event.EXTRA_SUJOOD, c.addSujood())
        assertEquals(1, c.extraSujood)
    }

    @Test
    fun sujoodTicksPerRakat() {
        val c = RakatCounter(4)
        c.addSujood(); c.addSujood(); c.addSujood() // rakat 1 done, rakat 2 has one sujood
        assertEquals(2, c.sujoodDoneIn(1))
        assertEquals(1, c.sujoodDoneIn(2))
        assertEquals(0, c.sujoodDoneIn(3))
        c.removeSujood()
        assertEquals(0, c.sujoodDoneIn(2))
    }

    @Test
    fun fajrHasNoMiddleTashahhud() {
        val c = RakatCounter(2)
        c.addSujood(); c.addSujood()
        assertFalse(c.isMiddleTashahhud)
    }

    @Test
    fun detectorDebouncesAndNeedsArming() {
        var count = 0
        val d = SujoodDetector(minNearMs = 600, minFarMs = 600, armFarMs = 500) { count++ }
        d.reset(0)
        // Hand over phone while putting it down -> not armed yet, no count
        var t = 0L
        repeat(20) { d.update(true, t); t += 100 }
        assertEquals(0, count)
        // Clear for 0.5 s -> armed
        repeat(6) { d.update(false, t); t += 100 }
        assertTrue(d.isArmed)
        // Brief 300 ms flicker -> ignored
        repeat(3) { d.update(true, t); t += 100 }
        repeat(8) { d.update(false, t); t += 100 }
        assertEquals(0, count)
        // Real sujood: 2 s near
        repeat(20) { d.update(true, t); t += 100 }
        assertEquals(1, count)
        // Short sit (1 s) then second sujood
        repeat(10) { d.update(false, t); t += 100 }
        repeat(20) { d.update(true, t); t += 100 }
        assertEquals(2, count)
    }
}
