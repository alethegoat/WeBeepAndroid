package it.polimi.webeep.feature.course.presentation

import it.polimi.webeep.feature.news.domain.model.UnseenFile
import it.polimi.webeep.feature.sync.domain.model.ChangeType

/** Which file of a course a change is about, told as the sync does: the URL of a file changes with every revision. */
internal data class CourseFileId(val moduleId: Int, val filepath: String, val filename: String)

internal fun List<UnseenFile>.changesByFile(): Map<CourseFileId, ChangeType> =
    associate { (_, change) -> CourseFileId(change.moduleId, change.filepath, change.filename) to change.type }

/** The same sections, with the files in [changes] marked as news. */
internal fun List<SectionUiModel>.withChanges(changes: Map<CourseFileId, ChangeType>): List<SectionUiModel> {
    if (changes.isEmpty()) return this
    return map { section -> section.copy(modules = section.modules.map { it.withChanges(changes) }) }
}

private fun ModuleUiModel.withChanges(changes: Map<CourseFileId, ChangeType>): ModuleUiModel =
    copy(files = files.map { it.copy(change = changes[CourseFileId(id, it.filepath, it.filename)]) })
