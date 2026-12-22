package it.polimi.webeep.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Colour families of the course covers. A course keeps its family whatever the theme, dynamic
 * colour included, because the cover is how the user recognises it.
 */
enum class CourseArtFamily { Blue, Cyan, Teal, Green, Amber, Coral, Rose, Violet }

/** Gradient from [start] to [end], the [pattern] drawn over it and the [content] (text) on top. */
@Immutable
data class CourseCoverColors(val start: Color, val end: Color, val pattern: Color, val content: Color)

/** Upper bound of the pattern opacity: ColorContrastTest checks the text against it. */
internal const val COURSE_PATTERN_MAX_ALPHA = 0.6f

internal val CourseCoversLight = listOf(
    // blue
    CourseCoverColors(Color(0xFFC9E0FF), Color(0xFFABBAFA), Color(0xFFEAF3FF), Color(0xFF002C5F)),
    // cyan
    CourseCoverColors(Color(0xFFA0ECFF), Color(0xFF7EC8F0), Color(0xFFDCF8FF), Color(0xFF02343E)),
    // teal
    CourseCoverColors(Color(0xFF9DF1E0), Color(0xFF6DD0D3), Color(0xFFC9FFF3), Color(0xFF01362F)),
    // green
    CourseCoverColors(Color(0xFFBBEEBC), Color(0xFF83D1AD), Color(0xFFD6FFD6), Color(0xFF003909)),
    // amber
    CourseCoverColors(Color(0xFFFFD7A0), Color(0xFFD2BD76), Color(0xFFFEEFDC), Color(0xFF402801)),
    // coral
    CourseCoverColors(Color(0xFFFED2CA), Color(0xFFF0AC89), Color(0xFFFEEEEB), Color(0xFF5C0300)),
    // rose
    CourseCoverColors(Color(0xFFFED0D9), Color(0xFFF4A6A2), Color(0xFFFFECF0), Color(0xFF5A0026)),
    // violet
    CourseCoverColors(Color(0xFFE3D6FE), Color(0xFFD7ABE5), Color(0xFFF4EFFE), Color(0xFF38185F))
)

internal val CourseCoversDark = listOf(
    // blue
    CourseCoverColors(Color(0xFF274D80), Color(0xFF202561), Color(0xFF5073A3), Color(0xFFE5F0FE)),
    // cyan
    CourseCoverColors(Color(0xFF045766), Color(0xFF023247), Color(0xFF257E91), Color(0xFFD5F5FD)),
    // teal
    CourseCoverColors(Color(0xFF045A4F), Color(0xFF013537), Color(0xFF298273), Color(0xFFD6F7EF)),
    // green
    CourseCoverColors(Color(0xFF265A2A), Color(0xFF003824), Color(0xFF507F52), Color(0xFFE1F5E0)),
    // amber
    CourseCoverColors(Color(0xFF684503), Color(0xFF382D01), Color(0xFF8F6A34), Color(0xFFFDECD5)),
    // coral
    CourseCoverColors(Color(0xFF78362D), Color(0xFF4D1E01), Color(0xFF9D5E53), Color(0xFFFFE9E5)),
    // rose
    CourseCoverColors(Color(0xFF763446), Color(0xFF570E13), Color(0xFF9C5C6B), Color(0xFFFEE8EC)),
    // violet
    CourseCoverColors(Color(0xFF553F79), Color(0xFF42174F), Color(0xFF79669C), Color(0xFFF1EBFE))
)
