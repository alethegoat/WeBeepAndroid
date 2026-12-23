package it.polimi.webeep.core.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import it.polimi.webeep.R

/**
 * Back arrow for any top bar, so the icon and its content description stay identical everywhere. Over a picture,
 * [containerColor] gives it a circle of its own, so that its contrast does not depend on what is behind.
 */
@Composable
fun BackNavigationIcon(onBack: () -> Unit, modifier: Modifier = Modifier, containerColor: Color = Color.Transparent) {
    IconButton(
        onClick = onBack,
        modifier = modifier,
        colors = IconButtonDefaults.iconButtonColors(containerColor = containerColor)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.cd_back)
        )
    }
}

/** Standard top bar of a detail screen: back arrow (none without [onBack]), title slot and optional actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(
    title: @Composable () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    backContainerColor: Color = Color.Transparent,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = title,
        modifier = modifier,
        navigationIcon = { if (onBack != null) BackNavigationIcon(onBack, containerColor = backContainerColor) },
        actions = actions,
        colors = colors
    )
}

/** Large title that collapses into the app bar while the content scrolls, as on the settings screens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LargeBackTopBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    LargeTopAppBar(
        title = { Text(text = title) },
        modifier = modifier,
        navigationIcon = { BackNavigationIcon(onBack) },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        scrollBehavior = scrollBehavior
    )
}
