package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import coil.compose.AsyncImage
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.CountBadge
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.feature.dashboard.presentation.components.CourseCard

/**
 * Greeting lives in the app bar so there is no empty band above it; the bar
 * turns opaque once content scrolls underneath (no see-through collapsed bar).
 * Without [onDeadlinesClick] there is no button for the deadlines.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardTopBar(
    userName: String?,
    avatarUrl: String,
    scrollBehavior: TopAppBarScrollBehavior,
    newsCount: Int,
    onNewsClick: () -> Unit,
    onDeadlinesClick: (() -> Unit)?,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        modifier = modifier,
        title = {
            if (userName == null) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge
                )
            } else {
                GreetingHeader(
                    userName = userName.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.student_placeholder),
                    avatarUrl = avatarUrl
                )
            }
        },
        actions = {
            if (onDeadlinesClick != null) {
                IconButton(onClick = onDeadlinesClick) {
                    Icon(imageVector = Icons.Rounded.Event, contentDescription = stringResource(R.string.deadlines_title))
                }
            }
            NewsButton(count = newsCount, onClick = onNewsClick)
            IconButton(onClick = onSettingsClick) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        scrollBehavior = scrollBehavior
    )
}

/** The badge is part of the name of the button, so screen readers say the two together. */
@Composable
private fun NewsButton(count: Int, onClick: () -> Unit) {
    val description = if (count > 0) pluralStringResource(R.plurals.cd_news_unseen, count, count) else stringResource(R.string.news_title)
    Box {
        IconButton(onClick = onClick) {
            Icon(imageVector = Icons.Rounded.Notifications, contentDescription = description)
        }
        // Over the button and not in it, where its round shape would cut the badge.
        if (count > 0) {
            // The bell does not grow with the text, and a badge that did would hide it. The card below has the number too.
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
                CountBadge(
                    count = count,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = WeBeepSpacing.xs, end = WeBeepSpacing.xxs)
                )
            }
        }
    }
}

@Composable
private fun GreetingHeader(userName: String, avatarUrl: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(WeBeepSpacing.touchTarget)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = userName.trim().take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (avatarUrl.isNotEmpty()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = stringResource(R.string.cd_user_avatar),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
        Spacer(modifier = Modifier.width(WeBeepSpacing.sm))
        Column {
            Text(
                text = stringResource(R.string.welcome_back),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = userName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
