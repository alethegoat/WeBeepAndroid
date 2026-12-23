// Icons are coordinates on a 24 dp grid: a name for each number would hide the shape.
@file:Suppress("MagicNumber")

package it.polimi.webeep.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** What a row holds, as far as its icon is concerned. [Folder] and [Link] are never guessed from a name. */
enum class FileKind { Pdf, Document, Sheet, Slides, Archive, Image, Video, Audio, Code, Text, Generic, Link, Folder }

private val extensionsByKind = mapOf(
    FileKind.Pdf to "pdf",
    FileKind.Document to "doc docx odt rtf pages",
    FileKind.Sheet to "xls xlsx ods csv tsv numbers",
    FileKind.Slides to "ppt pptx pps ppsx odp key",
    FileKind.Archive to "zip rar 7z tar gz tgz",
    FileKind.Image to "png jpg jpeg gif webp svg heic bmp",
    FileKind.Video to "mp4 mkv webm mov avi m4v",
    FileKind.Audio to "mp3 m4a wav ogg flac aac",
    FileKind.Code to "java kt kts py c h cpp hpp cs js ts html css json xml yaml yml sql m r ipynb sh tex asm v",
    FileKind.Text to "txt md log"
)

private val kindByExtension: Map<String, FileKind> =
    extensionsByKind.flatMap { (kind, extensions) -> extensions.split(' ').map { it to kind } }.toMap()

/** Kind of [filename] from its last extension, ignoring case; [FileKind.Generic] when it says nothing. */
fun fileKindOf(filename: String): FileKind = kindByExtension[filename.substringAfterLast('.', "").lowercase()] ?: FileKind.Generic

/**
 * Icons of the file kinds and of the course activities on a 24 dp grid. They have one colour, chosen by the caller's tint:
 * the second tone is the same colour at [BODY_ALPHA], so they work on every surface and theme.
 */
object FileIcons {
    val Pdf: ImageVector by lazy {
        fileIcon("Pdf") {
            // The outline stops at the label, or it would show through the letters.
            path(fill = Ink, fillAlpha = BODY_ALPHA) { pageOutline() }
            line {
                moveTo(5f, 11f)
                pageOutlineFromLeftEdge(bottom = 18f)
            }
            line { pageFold() }
            // The letters are holes in the label, so they take the colour of what is behind the icon.
            path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
                roundRect(left = 2f, top = 11f, right = 16.5f, bottom = 18f, radius = 1.5f)
                pdfLetters()
            }
        }
    }

    val Document: ImageVector by lazy {
        fileIcon("Document") {
            page()
            line {
                moveTo(8.5f, 11.5f)
                horizontalLineTo(15.5f)
                moveTo(8.5f, 14.75f)
                horizontalLineTo(15.5f)
                moveTo(8.5f, 18f)
                horizontalLineTo(12.5f)
            }
        }
    }

    val Sheet: ImageVector by lazy {
        fileIcon("Sheet") {
            body { roundRect(left = 3.5f, top = 3.5f, right = 20.5f, bottom = 20.5f, radius = 2.5f) }
            line {
                moveTo(3.5f, 9f)
                horizontalLineTo(20.5f)
                moveTo(3.5f, 14.75f)
                horizontalLineTo(20.5f)
                moveTo(10f, 9f)
                verticalLineTo(20.5f)
            }
        }
    }

    val Slides: ImageVector by lazy {
        fileIcon("Slides") {
            body { roundRect(left = 2.5f, top = 3.5f, right = 21.5f, bottom = 17f, radius = 2f) }
            line {
                moveTo(8f, 13.5f)
                verticalLineTo(11f)
                moveTo(12f, 13.5f)
                verticalLineTo(7f)
                moveTo(16f, 13.5f)
                verticalLineTo(9f)
                moveTo(12f, 17f)
                verticalLineTo(20.5f)
                moveTo(8.5f, 20.5f)
                horizontalLineTo(15.5f)
            }
        }
    }

    val Archive: ImageVector by lazy {
        fileIcon("Archive") {
            body { roundRect(left = 4f, top = 3f, right = 20f, bottom = 21f, radius = 2.5f) }
            // Teeth of the zip, then its pull tab.
            solid {
                listOf(10.25f to 4f, 12f to 6f, 10.25f to 8f, 12f to 10f).forEach { (x, y) ->
                    roundRect(left = x, top = y, right = x + 1.75f, bottom = y + 1.75f, radius = 0.3f)
                }
            }
            line { roundRect(left = 10.25f, top = 13.5f, right = 13.75f, bottom = 17.5f, radius = 1.25f) }
        }
    }

    val Image: ImageVector by lazy {
        fileIcon("Image") {
            body { roundRect(left = 3f, top = 4f, right = 21f, bottom = 20f, radius = 2.5f) }
            solid { circle(centerX = 8.5f, centerY = 9f, radius = 1.9f) }
            line {
                moveTo(5f, 20f)
                lineTo(14.5f, 11f)
                lineTo(21f, 17f)
                moveTo(9.5f, 15.75f)
                lineTo(12.5f, 18.5f)
            }
        }
    }

    val Video: ImageVector by lazy {
        fileIcon("Video") {
            body { roundRect(left = 2.5f, top = 4.5f, right = 21.5f, bottom = 19.5f, radius = 3f) }
            solid {
                moveTo(9.75f, 8.75f)
                lineTo(15.5f, 12f)
                lineTo(9.75f, 15.25f)
                close()
            }
        }
    }

    val Audio: ImageVector by lazy {
        fileIcon("Audio") {
            body { roundRect(left = 3f, top = 3f, right = 21f, bottom = 21f, radius = 5f) }
            line {
                moveTo(7f, 10.5f)
                verticalLineTo(13.5f)
                moveTo(10.33f, 7f)
                verticalLineTo(17f)
                moveTo(13.67f, 9f)
                verticalLineTo(15f)
                moveTo(17f, 11f)
                verticalLineTo(13f)
            }
        }
    }

    val Code: ImageVector by lazy {
        fileIcon("Code") {
            body { roundRect(left = 2.5f, top = 4f, right = 21.5f, bottom = 20f, radius = 3f) }
            line {
                moveTo(9.5f, 8.5f)
                lineTo(6f, 12f)
                lineTo(9.5f, 15.5f)
                moveTo(14.5f, 8.5f)
                lineTo(18f, 12f)
                lineTo(14.5f, 15.5f)
            }
        }
    }

    val Text: ImageVector by lazy {
        fileIcon("Text") {
            page()
            line {
                moveTo(8.75f, 12f)
                horizontalLineTo(15.25f)
                moveTo(12f, 12f)
                verticalLineTo(18f)
            }
        }
    }

    val Generic: ImageVector by lazy { fileIcon("Generic") { page() } }

    val Link: ImageVector by lazy {
        fileIcon("Link") {
            // Two links of a chain along the rising diagonal.
            addGroup(rotate = -45f, pivotX = 12f, pivotY = 12f)
            body {
                moveTo(10f, 15.5f)
                horizontalLineTo(5.5f)
                arcTo(3.5f, 3.5f, 0f, false, true, 5.5f, 8.5f)
                horizontalLineTo(10f)
                arcTo(3.5f, 3.5f, 0f, false, true, 13.5f, 12f)
            }
            body {
                moveTo(14f, 8.5f)
                horizontalLineTo(18.5f)
                arcTo(3.5f, 3.5f, 0f, false, true, 18.5f, 15.5f)
                horizontalLineTo(14f)
                arcTo(3.5f, 3.5f, 0f, false, true, 10.5f, 12f)
            }
            clearGroup()
        }
    }

    val Folder: ImageVector by lazy {
        fileIcon("Folder") {
            body {
                moveTo(3f, 6.5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 4.5f)
                horizontalLineTo(9f)
                lineTo(11.5f, 7f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 9f)
                verticalLineTo(17.5f)
                arcTo(2f, 2f, 0f, false, true, 19f, 19.5f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 17.5f)
                close()
            }
            line {
                moveTo(3f, 10.5f)
                horizontalLineTo(21f)
            }
        }
    }

    val Assignment: ImageVector by lazy {
        fileIcon("Assignment") {
            // A clipboard with its clip and a tick.
            body { roundRect(left = 4f, top = 4.5f, right = 20f, bottom = 21f, radius = 2.5f) }
            solid { roundRect(left = 8.5f, top = 2.75f, right = 15.5f, bottom = 6.5f, radius = 1.25f) }
            line {
                moveTo(8.5f, 13.75f)
                lineTo(11f, 16.25f)
                lineTo(15.5f, 11.25f)
            }
        }
    }

    val Quiz: ImageVector by lazy {
        fileIcon("Quiz") {
            body { circle(centerX = 12f, centerY = 12f, radius = 9f) }
            // A question mark and its dot.
            line {
                moveTo(9.25f, 9.5f)
                arcTo(2.75f, 2.75f, 0f, false, true, 14.75f, 9.5f)
                curveTo(14.75f, 11.5f, 12f, 11.5f, 12f, 13.5f)
            }
            solid { circle(centerX = 12f, centerY = 17f, radius = 1.15f) }
        }
    }

    val Forum: ImageVector by lazy {
        fileIcon("Forum") {
            // Two speech bubbles, the second behind the first.
            body {
                moveTo(3f, 6f)
                arcTo(2f, 2f, 0f, false, true, 5f, 4f)
                horizontalLineTo(14f)
                arcTo(2f, 2f, 0f, false, true, 16f, 6f)
                verticalLineTo(11.5f)
                arcTo(2f, 2f, 0f, false, true, 14f, 13.5f)
                horizontalLineTo(7f)
                lineTo(3f, 17f)
                close()
            }
            line {
                moveTo(19f, 9f)
                arcTo(2f, 2f, 0f, false, true, 21f, 11f)
                verticalLineTo(20.5f)
                lineTo(17.5f, 17.5f)
                horizontalLineTo(11f)
                arcTo(2f, 2f, 0f, false, true, 9f, 16.5f)
            }
        }
    }

    val Page: ImageVector by lazy {
        fileIcon("Page") {
            // A window with its title bar and two lines of text.
            body { roundRect(left = 3f, top = 4f, right = 21f, bottom = 20f, radius = 2.5f) }
            line {
                moveTo(3f, 8.75f)
                horizontalLineTo(21f)
                moveTo(7f, 12.5f)
                horizontalLineTo(17f)
                moveTo(7f, 16f)
                horizontalLineTo(13f)
            }
        }
    }

    val Activity: ImageVector by lazy {
        fileIcon("Activity") {
            // Three different shapes, for whatever else a course holds.
            body {
                moveTo(12f, 3f)
                lineTo(16.75f, 10.5f)
                horizontalLineTo(7.25f)
                close()
            }
            body { circle(centerX = 7.25f, centerY = 17f, radius = 3.75f) }
            body { roundRect(left = 13.5f, top = 13.5f, right = 20.5f, bottom = 20.5f, radius = 1.5f) }
        }
    }
}

private const val BODY_ALPHA = 0.22f
private const val STROKE_WIDTH = 1.75f
private const val GRID = 24f

/** The tint replaces it; only the alpha of each path survives. */
private val Ink = SolidColor(Color.Black)

private fun fileIcon(name: String, paths: ImageVector.Builder.() -> Unit): ImageVector = ImageVector.Builder(
    name = "FileIcons.$name",
    defaultWidth = GRID.dp,
    defaultHeight = GRID.dp,
    viewportWidth = GRID,
    viewportHeight = GRID
).apply(paths).build()

/** Outlined shape with the soft fill behind. */
private fun ImageVector.Builder.body(shape: PathBuilder.() -> Unit) {
    path(
        fill = Ink,
        fillAlpha = BODY_ALPHA,
        stroke = Ink,
        strokeLineWidth = STROKE_WIDTH,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = shape
    )
}

private fun ImageVector.Builder.line(shape: PathBuilder.() -> Unit) {
    path(
        stroke = Ink,
        strokeLineWidth = STROKE_WIDTH,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = shape
    )
}

private fun ImageVector.Builder.solid(shape: PathBuilder.() -> Unit) {
    path(fill = Ink, pathBuilder = shape)
}

/** Sheet of paper with a folded corner. */
private fun ImageVector.Builder.page() {
    body { pageOutline() }
    line { pageFold() }
}

private fun PathBuilder.pageOutline() {
    moveTo(5f, 12f)
    pageOutlineFromLeftEdge(bottom = 12f)
    close()
}

/** Clockwise from a point on the left edge, over the top, back to the left edge at [bottom]. */
private fun PathBuilder.pageOutlineFromLeftEdge(bottom: Float) {
    verticalLineTo(5f)
    arcTo(2f, 2f, 0f, false, true, 7f, 3f)
    horizontalLineTo(13.5f)
    lineTo(19f, 8.5f)
    verticalLineTo(19f)
    arcTo(2f, 2f, 0f, false, true, 17f, 21f)
    horizontalLineTo(7f)
    arcTo(2f, 2f, 0f, false, true, 5f, 19f)
    verticalLineTo(bottom)
}

private fun PathBuilder.pageFold() {
    moveTo(13.5f, 3f)
    verticalLineTo(7f)
    arcTo(1.5f, 1.5f, 0f, false, false, 15f, 8.5f)
    horizontalLineTo(19f)
}

/** "PDF" in 4 units of height; the inner parts of P and D are separate shapes. */
private fun PathBuilder.pdfLetters() {
    // P
    moveTo(3.6f, 12.5f)
    horizontalLineTo(5.3f)
    arcTo(1.35f, 1.35f, 0f, false, true, 5.3f, 15.2f)
    horizontalLineTo(4.65f)
    verticalLineTo(16.5f)
    horizontalLineTo(3.6f)
    close()
    moveTo(4.65f, 13.45f)
    horizontalLineTo(5.2f)
    arcTo(0.4f, 0.4f, 0f, false, true, 5.2f, 14.25f)
    horizontalLineTo(4.65f)
    close()
    // D
    moveTo(7.7f, 12.5f)
    horizontalLineTo(9f)
    arcTo(1.9f, 2f, 0f, false, true, 9f, 16.5f)
    horizontalLineTo(7.7f)
    close()
    moveTo(8.75f, 13.45f)
    horizontalLineTo(9f)
    arcTo(0.85f, 1.05f, 0f, false, true, 9f, 15.55f)
    horizontalLineTo(8.75f)
    close()
    // F
    moveTo(12.1f, 12.5f)
    horizontalLineTo(14.9f)
    verticalLineTo(13.45f)
    horizontalLineTo(13.15f)
    verticalLineTo(14.15f)
    horizontalLineTo(14.6f)
    verticalLineTo(15.1f)
    horizontalLineTo(13.15f)
    verticalLineTo(16.5f)
    horizontalLineTo(12.1f)
    close()
}

private fun PathBuilder.roundRect(left: Float, top: Float, right: Float, bottom: Float, radius: Float) {
    moveTo(left + radius, top)
    horizontalLineTo(right - radius)
    arcTo(radius, radius, 0f, false, true, right, top + radius)
    verticalLineTo(bottom - radius)
    arcTo(radius, radius, 0f, false, true, right - radius, bottom)
    horizontalLineTo(left + radius)
    arcTo(radius, radius, 0f, false, true, left, bottom - radius)
    verticalLineTo(top + radius)
    arcTo(radius, radius, 0f, false, true, left + radius, top)
    close()
}

private fun PathBuilder.circle(centerX: Float, centerY: Float, radius: Float) {
    moveTo(centerX - radius, centerY)
    arcTo(radius, radius, 0f, false, true, centerX + radius, centerY)
    arcTo(radius, radius, 0f, false, true, centerX - radius, centerY)
    close()
}
