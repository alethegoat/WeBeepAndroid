package it.polimi.webeep.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle

/** Only a very long site name reaches it. */
private const val MAX_META_LINES = 5

/** [meta] after [lead], which stands out. */
@Composable
fun metaWithLead(lead: String?, meta: String?): AnnotatedString {
    val style = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    return buildAnnotatedString {
        if (lead != null) withStyle(style) { append(lead) }
        if (lead != null && !meta.isNullOrBlank()) append(" · ")
        append(meta.orEmpty())
    }
}

/**
 * Name (max 2 lines) plus optional metadata, shared by the rows of files and modules; [lead] comes first in it and stands
 * out. The metadata can end with the state of a download, so it gets the lines that takes with large text.
 * [tabularFigures] keeps it still while a percentage changes.
 */
@Composable
fun RowLabels(title: String, meta: String?, modifier: Modifier = Modifier, lead: String? = null, tabularFigures: Boolean = false) {
    RowLabels(title = AnnotatedString(title), meta = metaWithLead(lead, meta), modifier = modifier, tabularFigures = tabularFigures)
}

/** Same as the plain version, for texts with parts that stand out. */
@Composable
fun RowLabels(title: AnnotatedString, meta: AnnotatedString, modifier: Modifier = Modifier, tabularFigures: Boolean = false) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (meta.isNotBlank()) {
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall.let { if (tabularFigures) it.copy(fontFeatureSettings = "tnum") else it },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = MAX_META_LINES,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
