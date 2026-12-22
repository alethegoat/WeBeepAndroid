package it.polimi.webeep.core.ui.util

import android.app.UiModeManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/** The system offers standard (0), medium (0.5) and high (1) contrast: both raised levels count. */
private const val HIGH_CONTRAST_FROM = 0.5f

/**
 * True when the user asked the system for more contrast (Android 14+, false before). Follows changes
 * made while the app is open. Previews have no system setting to read, so they get false.
 */
@Composable
fun rememberHighContrast(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || LocalInspectionMode.current) return false
    return rememberSystemContrast() >= HIGH_CONTRAST_FROM
}

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun rememberSystemContrast(): Float {
    val context = LocalContext.current
    val uiModeManager = remember(context) { context.getSystemService(UiModeManager::class.java) }
    var contrast by remember(uiModeManager) { mutableFloatStateOf(uiModeManager.contrast) }
    DisposableEffect(uiModeManager) {
        val listener = UiModeManager.ContrastChangeListener { contrast = it }
        uiModeManager.addContrastChangeListener(context.mainExecutor, listener)
        // The setting may have changed between the first read and the registration.
        contrast = uiModeManager.contrast
        onDispose { uiModeManager.removeContrastChangeListener(listener) }
    }
    return contrast
}
