package it.polimi.webeep.core.ui.components

import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription

private const val MAX_COUNT = 9

/** How many things are waiting, "9+" beyond nine. Screen readers say [description] instead, or nothing without one. */
@Composable
fun CountBadge(count: Int, modifier: Modifier = Modifier, description: String? = null) {
    Badge(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier.clearAndSetSemantics { if (description != null) contentDescription = description }
    ) {
        Text(text = if (count > MAX_COUNT) "$MAX_COUNT+" else "$count")
    }
}
