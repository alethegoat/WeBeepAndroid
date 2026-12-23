package it.polimi.webeep.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.LocalReduceMotion

private val RingSize = 24.dp
private val RingStrokeWidth = 2.dp
private val CancelIconSize = 14.dp

/**
 * A running download as a button that cancels it: a progress ring around a small cross. The ring spins while
 * [percent] is null. [description] replaces the generic "downloading" when the button stands for more than one file.
 */
@Composable
fun DownloadProgressButton(percent: Int?, onCancel: () -> Unit, modifier: Modifier = Modifier, description: String? = null) {
    val label = description ?: stringResource(R.string.cd_downloading)
    val cancelLabel = stringResource(R.string.cd_cancel_download)
    val fraction = percent?.let { it / 100f }
    Box(
        modifier = modifier
            .size(WeBeepSpacing.touchTarget)
            .clip(CircleShape)
            .clickable(onClickLabel = cancelLabel, role = Role.Button, onClick = onCancel)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = fraction?.let { ProgressBarRangeInfo(it, 0f..1f) } ?: ProgressBarRangeInfo.Indeterminate
            },
        contentAlignment = Alignment.Center
    ) {
        // The button describes the progress itself; the ring would announce it a second time.
        val ringModifier = Modifier
            .size(RingSize)
            .clearAndSetSemantics {}
        if (fraction == null) {
            CircularProgressIndicator(modifier = ringModifier, strokeWidth = RingStrokeWidth)
        } else {
            val reduceMotion = LocalReduceMotion.current
            val animated by animateFloatAsState(
                targetValue = fraction,
                animationSpec = if (reduceMotion) snap() else WeBeepMotion.smooth(),
                label = "download_progress"
            )
            CircularProgressIndicator(progress = { animated }, modifier = ringModifier, strokeWidth = RingStrokeWidth)
        }
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(CancelIconSize)
        )
    }
}
