package it.polimi.webeep.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.util.LocalReduceMotion

/**
 * The photo of a course, cropped to the size of [modifier] and decorative; it draws nothing if it cannot be loaded.
 * The card and the course screen ask for it under one memory cache key, which is also the placeholder, so what one of
 * them has loaded shows at once in the other.
 */
@Composable
fun CourseImage(url: String, modifier: Modifier = Modifier, onShow: () -> Unit = {}) {
    val context = LocalContext.current
    val fadeMillis = WeBeepMotion.duration(WeBeepMotion.SHORT_MS, LocalReduceMotion.current)
    AsyncImage(
        model = remember(context, url, fadeMillis) {
            ImageRequest.Builder(context)
                .data(url)
                .memoryCacheKey(url)
                .placeholderMemoryCacheKey(url)
                .crossfade(fadeMillis)
                .build()
        },
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Crop,
        onSuccess = { onShow() }
    )
}
