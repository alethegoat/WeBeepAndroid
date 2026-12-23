package it.polimi.webeep.feature.news.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import it.polimi.webeep.R
import it.polimi.webeep.feature.sync.domain.model.ChangeType

/** What a file that is news says before anything else. */
@Composable
fun changeLabel(change: ChangeType): String = when (change) {
    ChangeType.ADDED -> stringResource(R.string.news_added)
    ChangeType.UPDATED -> stringResource(R.string.news_updated)
}

/** How many files of a course, section or folder are news, or null for none. */
@Composable
fun newsCountLabel(count: Int): String? = if (count > 0) pluralStringResource(R.plurals.news_count, count, count) else null
