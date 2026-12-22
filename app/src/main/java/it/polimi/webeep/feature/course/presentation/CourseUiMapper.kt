package it.polimi.webeep.feature.course.presentation

import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.core.common.MoodleText
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.domain.model.Module
import it.polimi.webeep.feature.course.domain.model.Section
import it.polimi.webeep.feature.download.domain.model.DownloadableFile

/**
 * Maps domain sections to UI models. The first section starts open unless [wasExpanded] says
 * otherwise, so a refresh keeps what the user opened or closed. HTML is cleaned here, off the
 * main thread, never while rows compose.
 */
internal fun List<Section>.toUiModels(wasExpanded: Map<Int, Boolean>, courseId: Int): List<SectionUiModel> = mapIndexed { index, section ->
    section.toUiModel(isExpanded = wasExpanded[section.id] ?: (index == 0), courseId = courseId)
}

internal fun Section.toUiModel(isExpanded: Boolean, courseId: Int) = SectionUiModel(
    id = id,
    name = name,
    summary = MoodleText.cleanHtml(summary).takeIf { it.isNotBlank() },
    modules = modules.map { it.toUiModel(courseId) },
    isExpanded = isExpanded
)

internal fun Module.toUiModel(courseId: Int) = ModuleUiModel(
    id = id,
    name = name,
    type = modName,
    iconUrl = iconUrl,
    description = MoodleText.cleanHtml(description).takeIf { it.isNotBlank() },
    url = url,
    files = files.map { it.toUiModel(courseId) }
)

internal fun FileResource.toUiModel(courseId: Int) = FileUiModel(
    filename = filename,
    filepath = filepath,
    download = DownloadableFile.of(fileUrl, filename, fileSize, timeModified, courseId),
    fileUrl = fileUrl,
    fileSize = fileSize,
    mimeType = mimeType,
    formattedSize = FileUtils.formatFileSize(fileSize)
)

/** Expansion of every section, to carry over when the contents are rebuilt. */
internal fun List<SectionUiModel>.expansionById(): Map<Int, Boolean> = associate { it.id to it.isExpanded }
