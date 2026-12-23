package it.polimi.webeep.core.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity

private const val LARGE_FONT_SCALE = 1.3f

/** Whether the text is so large that what is usually side by side, such as a sentence and its button, has to be stacked. */
@Composable
fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
