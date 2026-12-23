package it.polimi.webeep.core.ui.util

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Switch Access has no state of its own to read: it is told by the name of its service's screen. */
private const val SWITCH_ACCESS_MARKER = "SwitchAccess"

/**
 * True while the screen is driven by TalkBack (touch exploration) or Switch Access, with which a tap may never
 * bring back controls that have been hidden.
 */
@Composable
fun rememberAssistiveNavigation(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var assistive by remember(manager) { mutableStateOf(manager.isAssistiveNavigation()) }
    DisposableEffect(manager) {
        val accessibility = AccessibilityManager.AccessibilityStateChangeListener { assistive = manager.isAssistiveNavigation() }
        val exploration = AccessibilityManager.TouchExplorationStateChangeListener { assistive = manager.isAssistiveNavigation() }
        manager.addAccessibilityStateChangeListener(accessibility)
        manager.addTouchExplorationStateChangeListener(exploration)
        // The setting may have changed between the first read and the registration.
        assistive = manager.isAssistiveNavigation()
        onDispose {
            manager.removeAccessibilityStateChangeListener(accessibility)
            manager.removeTouchExplorationStateChangeListener(exploration)
        }
    }
    return assistive
}

private fun AccessibilityManager.isAssistiveNavigation(): Boolean = isTouchExplorationEnabled ||
    getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.settingsActivityName.orEmpty().contains(SWITCH_ACCESS_MARKER) }
