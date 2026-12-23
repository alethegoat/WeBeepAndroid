package it.polimi.webeep

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashGateTest {

    private var now = 10_000L
    private val gate = SplashGate { now }

    @Test
    fun `the splash stays while nothing is ready`() {
        assertTrue(gate.keepOnScreen)
    }

    @Test
    fun `the session alone does not let the splash go`() {
        gate.onSessionLoaded()

        assertTrue(gate.keepOnScreen)
    }

    @Test
    fun `the theme alone does not let the splash go`() {
        gate.onThemeRead()

        assertTrue(gate.keepOnScreen)
    }

    @Test
    fun `session and theme together let the splash go`() {
        gate.onSessionLoaded()
        gate.onThemeRead()

        assertFalse(gate.keepOnScreen)
    }

    @Test
    fun `the splash goes at the cap whatever is missing`() {
        now += SplashGate.MAX_HOLD_MILLIS - 1
        assertTrue(gate.keepOnScreen)

        now += 1
        assertFalse(gate.keepOnScreen)
    }

    @Test
    fun `a load that failed ends the wait`() {
        gate.onLoadFailed()

        assertFalse(gate.keepOnScreen)
    }

    @Test
    fun `once let go the splash is never held again`() {
        gate.onSessionLoaded()
        gate.onThemeRead()
        assertFalse(gate.keepOnScreen)

        // What a recreated activity reports again.
        gate.onThemeRead()
        now += 1

        assertFalse(gate.keepOnScreen)
    }
}
