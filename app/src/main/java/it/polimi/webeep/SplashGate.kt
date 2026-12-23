package it.polimi.webeep

/**
 * Decides whether the splash screen stays up: until the first screen and its theme are ready, so that neither a spinner
 * nor the wrong theme flashes by. The wait is capped, because an app that does not open is worse than a spinner.
 *
 * [keepOnScreen] is read on every frame on the main thread, so it only looks at fields. Nothing is ever reset and the
 * clock only goes forward: once the splash is let go, a recreated activity is never held again. Main thread only.
 *
 * @param uptimeMillis a monotonic clock in milliseconds; the cap counts from the construction of the gate.
 */
internal class SplashGate(private val uptimeMillis: () -> Long) {
    private val deadline = uptimeMillis() + MAX_HOLD_MILLIS
    private var sessionLoaded = false
    private var themeRead = false
    private var failed = false

    val keepOnScreen: Boolean
        get() = !failed && !(sessionLoaded && themeRead) && uptimeMillis() < deadline

    fun onSessionLoaded() {
        sessionLoaded = true
    }

    fun onThemeRead() {
        themeRead = true
    }

    /** Whatever could not be loaded will not arrive by waiting. */
    fun onLoadFailed() {
        failed = true
    }

    companion object {
        const val MAX_HOLD_MILLIS = 1_500L
    }
}
