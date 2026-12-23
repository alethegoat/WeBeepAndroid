package it.polimi.webeep.feature.course.presentation.components

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.icons.FileIcons
import it.polimi.webeep.core.ui.theme.WeBeepColors

private val activityNames = mapOf(
    "assign" to R.string.activity_assign,
    "quiz" to R.string.activity_quiz,
    "forum" to R.string.activity_forum,
    "page" to R.string.activity_page,
    "book" to R.string.activity_book,
    "choice" to R.string.activity_choice,
    "feedback" to R.string.activity_feedback,
    "survey" to R.string.activity_feedback,
    "glossary" to R.string.activity_glossary,
    "wiki" to R.string.activity_wiki,
    "workshop" to R.string.activity_workshop,
    "data" to R.string.activity_data,
    "lesson" to R.string.activity_lesson,
    "scorm" to R.string.activity_scorm,
    "h5pactivity" to R.string.activity_h5p,
    "hvp" to R.string.activity_h5p,
    "bigbluebuttonbn" to R.string.activity_video_call
)

/** What the row calls an activity of the Moodle type [modName]; the types without a name of their own share one. */
@StringRes
internal fun activityNameRes(modName: String): Int = activityNames[modName] ?: R.string.activity_other

/**
 * The icon of an activity of the Moodle type [modName]. The colours are those of the file icons, so that contrast is
 * already checked: the shapes are what tells an activity from a file.
 */
internal fun activityIconAndColor(modName: String, colors: WeBeepColors): Pair<ImageVector, Color> = when (modName) {
    "assign" -> FileIcons.Assignment to colors.filePowerPoint
    "quiz" -> FileIcons.Quiz to colors.fileZip
    "forum" -> FileIcons.Forum to colors.fileMedia
    "page", "book" -> FileIcons.Page to colors.fileWord
    else -> FileIcons.Activity to colors.fileCode
}
