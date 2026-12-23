package it.polimi.webeep.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Colour families of the course covers. A course keeps its family whatever the theme, dynamic
 * colour included, because the cover is how the user recognises it.
 */
enum class CourseArtFamily { Blue, Cyan, Teal, Green, Amber, Coral, Rose, Violet }

/**
 * Gradient from [start] to [end], the [pattern] drawn over it and the [content] (text) on top. [accent] is the same
 * hue for small marks on cards, where the gradient is too faint to be seen.
 */
@Immutable
data class CourseCoverColors(val start: Color, val end: Color, val pattern: Color, val content: Color, val accent: Color)

/** Upper bound of the pattern opacity: ColorContrastTest checks the text against it. */
internal const val COURSE_PATTERN_MAX_ALPHA = 0.6f

internal val CourseCoversLight = listOf(
    // blue
    CourseCoverColors(Color(0xFFC9E0FF), Color(0xFFABBAFA), Color(0xFFEAF3FF), Color(0xFF002C5F), Color(0xFF3B72C4)),
    // cyan
    CourseCoverColors(Color(0xFFA0ECFF), Color(0xFF7EC8F0), Color(0xFFDCF8FF), Color(0xFF02343E), Color(0xFF0E7F96)),
    // teal
    CourseCoverColors(Color(0xFF9DF1E0), Color(0xFF6DD0D3), Color(0xFFC9FFF3), Color(0xFF01362F), Color(0xFF0C8276)),
    // green
    CourseCoverColors(Color(0xFFBBEEBC), Color(0xFF83D1AD), Color(0xFFD6FFD6), Color(0xFF003909), Color(0xFF35844A)),
    // amber
    CourseCoverColors(Color(0xFFFFD7A0), Color(0xFFD2BD76), Color(0xFFFEEFDC), Color(0xFF402801), Color(0xFF966A0E)),
    // coral
    CourseCoverColors(Color(0xFFFED2CA), Color(0xFFF0AC89), Color(0xFFFEEEEB), Color(0xFF5C0300), Color(0xFFC25A3C)),
    // rose
    CourseCoverColors(Color(0xFFFED0D9), Color(0xFFF4A6A2), Color(0xFFFFECF0), Color(0xFF5A0026), Color(0xFFC2486A)),
    // violet
    CourseCoverColors(Color(0xFFE3D6FE), Color(0xFFD7ABE5), Color(0xFFF4EFFE), Color(0xFF38185F), Color(0xFF8A5CC0))
)

internal val CourseCoversDark = listOf(
    // blue
    CourseCoverColors(Color(0xFF274D80), Color(0xFF202561), Color(0xFF5073A3), Color(0xFFE5F0FE), Color(0xFF6FA2E8)),
    // cyan
    CourseCoverColors(Color(0xFF045766), Color(0xFF023247), Color(0xFF257E91), Color(0xFFD5F5FD), Color(0xFF45B6CC)),
    // teal
    CourseCoverColors(Color(0xFF045A4F), Color(0xFF013537), Color(0xFF298273), Color(0xFFD6F7EF), Color(0xFF3FBCA8)),
    // green
    CourseCoverColors(Color(0xFF265A2A), Color(0xFF003824), Color(0xFF507F52), Color(0xFFE1F5E0), Color(0xFF6CB874)),
    // amber
    CourseCoverColors(Color(0xFF684503), Color(0xFF382D01), Color(0xFF8F6A34), Color(0xFFFDECD5), Color(0xFFCC9A45)),
    // coral
    CourseCoverColors(Color(0xFF78362D), Color(0xFF4D1E01), Color(0xFF9D5E53), Color(0xFFFFE9E5), Color(0xFFE08A75)),
    // rose
    CourseCoverColors(Color(0xFF763446), Color(0xFF570E13), Color(0xFF9C5C6B), Color(0xFFFEE8EC), Color(0xFFE0849A)),
    // violet
    CourseCoverColors(Color(0xFF553F79), Color(0xFF42174F), Color(0xFF79669C), Color(0xFFF1EBFE), Color(0xFFAE90DC))
)
