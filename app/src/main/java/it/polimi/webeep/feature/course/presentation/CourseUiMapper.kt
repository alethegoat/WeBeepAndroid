package it.polimi.webeep.feature.course.presentation

import android.text.format.DateFormat
import it.polimi.webeep.core.common.CourseTitleParser
import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.core.common.MoodleText
import it.polimi.webeep.core.ui.components.courseArtKey
import it.polimi.webeep.feature.course.domain.model.CourseSummary
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.domain.model.Module
import it.polimi.webeep.feature.course.domain.model.ModuleType
import it.polimi.webeep.feature.course.domain.model.Section
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the texts of the rows depend on besides the files: the current time and the language of the texts. */
internal data class FileTextContext(val now: Long, val zone: ZoneId, val locale: Locale)

/**
 * Maps domain sections to UI models. The first section starts open unless [wasExpanded] says
 * otherwise, so a refresh keeps what the user opened or closed. HTML is cleaned and the rows' texts
 * are written here, off the main thread, never while rows compose.
 */
internal fun List<Section>.toUiModels(wasExpanded: Map<Int, Boolean>, courseId: Int, context: FileTextContext): List<SectionUiModel> =
    mapIndexed { index, section ->
        section.toUiModel(isExpanded = wasExpanded[section.id] ?: (index == 0), courseId = courseId, context = context)
    }

internal fun Section.toUiModel(isExpanded: Boolean, courseId: Int, context: FileTextContext) = SectionUiModel(
    id = id,
    name = name,
    summary = MoodleText.cleanHtml(summary).takeIf { it.isNotBlank() },
    modules = modules.map { it.toUiModel(courseId, context) },
    isExpanded = isExpanded
)

internal fun Module.toUiModel(courseId: Int, context: FileTextContext): ModuleUiModel {
    // A module with one file is a row under the name of the module, not under the name of the file.
    val rowTitle = name.takeIf { modName != ModuleType.FOLDER && modName !in ModuleType.Link && files.size == 1 }
    return ModuleUiModel(
        id = id,
        name = name,
        type = modName,
        iconUrl = iconUrl,
        description = MoodleText.cleanHtml(description).takeIf { it.isNotBlank() },
        url = url,
        files = files.map { it.toUiModel(courseId, context, title = rowTitle ?: it.filename) },
        browserHost = url?.takeIf { modName in ModuleType.Link }?.let(::browserHostOf)
    )
}

internal fun FileResource.toUiModel(courseId: Int, context: FileTextContext, title: String = filename): FileUiModel {
    val browserHost = browserHostOf(fileUrl)
    return FileUiModel(
        filename = filename,
        filepath = filepath,
        download = DownloadableFile.of(fileUrl, filename, fileSize, timeModified, courseId),
        fileUrl = fileUrl,
        fileSize = fileSize,
        mimeType = mimeType,
        meta = browserHost ?: fileMetaText(title, context),
        opensBrowser = browserHost != null
    )
}

/** "PDF · 2,4 MB · 12 dic", leaving out what Moodle does not say and a type the [title] already ends with. */
private fun FileResource.fileMetaText(title: String, context: FileTextContext): String {
    val type = FileUtils.extensionOf(filename)
        ?.takeUnless { title.endsWith(".$it", ignoreCase = true) }
        ?.uppercase(Locale.ROOT)
    val size = fileSize.takeIf { it > 0 }?.let(FileUtils::formatFileSize)
    val date = timeModified?.takeIf { it > 0 }?.let { fileDateText(it, context.now, context.zone, context.locale) }
    return listOfNotNull(type, size, date).joinToString(" · ")
}

/**
 * "12 dic", or with the year when it is not the one of [now] (epoch milliseconds), in the order and words of [locale].
 * [epochSeconds] is a time as Moodle gives it.
 */
internal fun fileDateText(epochSeconds: Long, now: Long, zone: ZoneId, locale: Locale): String {
    val date = Instant.ofEpochSecond(epochSeconds).atZone(zone)
    val thisYear = Instant.ofEpochMilli(now).atZone(zone).year
    val pattern = DateFormat.getBestDateTimePattern(locale, if (date.year == thisYear) "dMMM" else "dMMMy")
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

/** The header of [courseId]; [summary] is null when the course is not cached. */
internal fun courseHeaderOf(courseId: Int, summary: CourseSummary?): CourseHeaderUiModel {
    val name = summary?.name?.takeIf { it.isNotBlank() }
    return CourseHeaderUiModel(
        title = name?.let(CourseTitleParser::parse),
        artKey = name?.let(::courseArtKey) ?: courseId.toString(),
        imageUrl = summary?.imageUrl
    )
}

/** Expansion of every section, to carry over when the contents are rebuilt. */
internal fun List<SectionUiModel>.expansionById(): Map<Int, Boolean> = associate { it.id to it.isExpanded }
