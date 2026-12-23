package it.polimi.webeep.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.core.ui.util.RefreshProblem
import it.polimi.webeep.core.ui.util.lastUpdateText
import java.time.ZoneId

private val NoticeIconSize = 20.dp
private const val LARGE_FONT_SCALE = 1.3f

/**
 * The part of a list header that says how fresh the list is: a [RefreshNotice] when there is a [problem], and the time
 * of the last update, left out when the offline notice already gives it. Takes no space when there is nothing to say.
 */
@Composable
fun RefreshStatus(problem: RefreshProblem?, lastUpdatedAt: Long?, hasContent: Boolean, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val reduceMotion = LocalReduceMotion.current
    // Keeps the last words while the notice closes.
    var shown by remember { mutableStateOf(problem) }
    if (problem != null) shown = problem

    Column(modifier = modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = problem != null,
            enter = expandVertically(WeBeepMotion.enter(reduceMotion = reduceMotion)) +
                fadeIn(WeBeepMotion.enter(reduceMotion = reduceMotion)),
            exit = shrinkVertically(WeBeepMotion.exit(reduceMotion = reduceMotion)) +
                fadeOut(WeBeepMotion.exit(reduceMotion = reduceMotion))
        ) {
            shown?.let { RefreshNotice(problem = it, lastUpdatedAt = lastUpdatedAt, hasContent = hasContent, onRetry = onRetry) }
        }
        if (lastUpdatedAt != null && problem != RefreshProblem.Offline) {
            Text(
                text = rememberLastUpdateText(lastUpdatedAt, offline = false),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = WeBeepSpacing.xxs)
            )
        }
    }
}

/**
 * Offline, or a refresh that failed, above content that stays on screen. Offline is information and offers nothing to
 * press, as the app refreshes by itself when the connection returns; a failure offers to try again.
 */
@Composable
fun RefreshNotice(problem: RefreshProblem, lastUpdatedAt: Long?, hasContent: Boolean, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val failed = problem is RefreshProblem.Failed
    val text = when (problem) {
        is RefreshProblem.Failed -> stringResource(R.string.refresh_failed, stringResource(problem.messageRes))
        RefreshProblem.Offline -> when {
            !hasContent -> stringResource(R.string.offline_no_connection_message)
            lastUpdatedAt == null -> stringResource(R.string.offline_cache_message)
            else -> rememberLastUpdateText(lastUpdatedAt, offline = true)
        }
    }
    val colors = MaterialTheme.colorScheme
    // Beside a button, large text would be left with a column too narrow for its words.
    val largeText = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (failed) colors.errorContainer else colors.surfaceContainerHigh,
        contentColor = if (failed) colors.onErrorContainer else colors.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = WeBeepSpacing.xxs)
    ) {
        Column(modifier = Modifier.padding(horizontal = WeBeepSpacing.md, vertical = WeBeepSpacing.xs)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (failed) Icons.Rounded.ErrorOutline else Icons.Rounded.CloudOff,
                    contentDescription = null,
                    modifier = Modifier.size(NoticeIconSize)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = WeBeepSpacing.xxs)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
                if (failed && !largeText) RetryButton(onRetry)
            }
            if (failed && largeText) RetryButton(onRetry, Modifier.align(Alignment.End))
        }
    }
}

/** In the colour of the notice around it. */
@Composable
private fun RetryButton(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onRetry,
        modifier = modifier.heightIn(min = WeBeepSpacing.touchTarget),
        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)
    ) {
        Text(text = stringResource(R.string.retry), style = MaterialTheme.typography.labelLarge)
    }
}

/** Read again on every resume, so that "today" does not outlive the day while the app waits in the background. */
@Composable
private fun rememberLastUpdateText(updatedAt: Long, offline: Boolean): String {
    var now by remember(updatedAt) { mutableLongStateOf(System.currentTimeMillis()) }
    LifecycleResumeEffect(updatedAt) {
        now = System.currentTimeMillis()
        onPauseOrDispose {}
    }
    return LocalContext.current.lastUpdateText(updatedAt, now, ZoneId.systemDefault(), offline)
}

@Preview(showBackground = true, name = "Refresh status: offline")
@Composable
private fun RefreshStatusOfflinePreview() {
    WeBeepTheme(darkTheme = false) {
        RefreshStatus(problem = RefreshProblem.Offline, lastUpdatedAt = 0L, hasContent = true, onRetry = {})
    }
}

@Preview(showBackground = true, name = "Refresh status: failed")
@Composable
private fun RefreshStatusFailedPreview() {
    WeBeepTheme(darkTheme = false) {
        RefreshStatus(
            problem = RefreshProblem.Failed(R.string.error_data_server),
            lastUpdatedAt = 0L,
            hasContent = true,
            onRetry = {}
        )
    }
}
