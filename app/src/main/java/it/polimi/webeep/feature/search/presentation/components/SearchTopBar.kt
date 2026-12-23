package it.polimi.webeep.feature.search.presentation.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.BackNavigationIcon
import it.polimi.webeep.core.ui.components.WeBeepSearchField
import it.polimi.webeep.core.ui.theme.WeBeepSpacing

/** Back arrow and search field. Not a `TopAppBar`, whose fixed height would cut the field with large text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchTopBar(query: String, onQueryChange: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val focusRequester = remember { FocusRequester() }
    // Saved: coming back from a result shows the list, without the keyboard over it.
    var asksForFocus by rememberSaveable { mutableStateOf(query.isEmpty()) }
    LaunchedEffect(Unit) {
        if (asksForFocus) focusRequester.requestFocus()
        asksForFocus = false
    }
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                .padding(start = WeBeepSpacing.xxs, end = WeBeepSpacing.md, top = WeBeepSpacing.xs, bottom = WeBeepSpacing.xs)
        ) {
            BackNavigationIcon(onBack = onBack)
            WeBeepSearchField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = stringResource(R.string.search_all_placeholder),
                contentDescription = stringResource(R.string.search_all_title),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
            )
        }
    }
}
