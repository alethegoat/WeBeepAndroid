package it.polimi.webeep.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.recalculateWindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.LocalReduceMotion

/** Says that the session expired and offers to sign in again. Its background also covers the status bar. */
@Composable
fun SessionExpiredBanner(onLoginClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = WeBeepSpacing.md, vertical = WeBeepSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Rounded.Lock, contentDescription = null)
            // The text takes what the button leaves, so large fonts wrap it instead of pushing the button out.
            Text(
                text = stringResource(R.string.session_expired_banner),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onLoginClick,
                modifier = Modifier.heightIn(min = WeBeepSpacing.touchTarget),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
            ) {
                Text(text = stringResource(R.string.session_expired_action), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * [content] with the [SessionExpiredBanner] above it while [visible]. The banner then covers the status bar, so the
 * content recalculates its insets and does not pad for it a second time.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionExpiredHost(visible: Boolean, onLoginClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val reduceMotion = LocalReduceMotion.current
    Column(modifier = modifier) {
        AnimatedVisibility(
            visible = visible,
            enter = expandVertically(WeBeepMotion.enter(reduceMotion = reduceMotion)) +
                fadeIn(WeBeepMotion.enter(reduceMotion = reduceMotion)),
            exit = shrinkVertically(WeBeepMotion.exit(reduceMotion = reduceMotion)) +
                fadeOut(WeBeepMotion.exit(reduceMotion = reduceMotion))
        ) {
            SessionExpiredBanner(onLoginClick = onLoginClick)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                // Insets are recalculated only for a fixed size, and a column leaves the width loose.
                .fillMaxWidth()
                .recalculateWindowInsets()
        ) {
            content()
        }
    }
}

// ── previews ─────────────────────────────────────────────────────────

@Preview(showBackground = true, name = "Session expired - Light")
@Composable
private fun SessionExpiredBannerLightPreview() {
    WeBeepTheme(darkTheme = false) {
        SessionExpiredHost(visible = true, onLoginClick = {}) { Box(Modifier.fillMaxSize()) }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D1117, name = "Session expired - Dark")
@Composable
private fun SessionExpiredBannerDarkPreview() {
    WeBeepTheme(darkTheme = true) {
        SessionExpiredHost(visible = true, onLoginClick = {}) { Box(Modifier.fillMaxSize()) }
    }
}
