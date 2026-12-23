package it.polimi.webeep.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme

private val IconCircleSize = 40.dp

/**
 * Something worth attention above a list: a title, a line or two and what can be done about it.
 * [icon] is decorative, and [actions] line up at the end, wrapping when they do not fit.
 */
@Composable
fun HighlightCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actions: @Composable FlowRowScope.() -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier
            .fillMaxWidth()
            // TalkBack reads the text and the actions together, before moving on.
            .semantics { isTraversalGroup = true }
    ) {
        Column(
            modifier = Modifier.padding(WeBeepSpacing.md),
            verticalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.sm)) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(IconCircleSize)
                            .background(MaterialTheme.colorScheme.secondary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondary)
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) { heading() },
                    verticalArrangement = Arrangement.spacedBy(WeBeepSpacing.xxs)
                ) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    Text(text = body, style = MaterialTheme.typography.bodyMedium)
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs, Alignment.End),
                content = actions
            )
        }
    }
}

@Preview
@Composable
private fun HighlightCardPreview() {
    WeBeepTheme(darkTheme = false) {
        HighlightCard(title = "Title", body = "One or two lines of text.", icon = Icons.Outlined.Notifications) {
            TextButton(onClick = {}) { Text("Action") }
        }
    }
}
