package it.polimi.webeep.feature.course.data

import it.polimi.webeep.core.network.dto.CourseModuleDto
import it.polimi.webeep.core.network.dto.CourseSectionDto
import it.polimi.webeep.feature.course.domain.model.ModuleType
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val SUBSECTION_COMPONENT = "mod_subsection"

/**
 * Moodle lists the section of a subsection at the end of the course. This moves each one right after the section that holds
 * its module, after the subsections that come before it there. A section whose place cannot be told (no parent, unreadable
 * data, sections inside each other) stays where Moodle put it: none is ever left out.
 */
internal fun inSubsectionOrder(sections: List<CourseSectionDto>): List<CourseSectionDto> {
    val delegated = sections.filter { it.component == SUBSECTION_COMPONENT }.associateBy { it.id }
    val parentOf = mutableMapOf<Int, Int>()
    sections.forEach { section ->
        subsectionIdsOf(section).filter { it in delegated }.forEach { parentOf.putIfAbsent(it, section.id) }
    }
    // Found before any is removed, or the last section of a loop would look like it has a way out.
    val looping = parentOf.keys.filter { isItsOwnAncestor(it, parentOf) }
    parentOf.keys.removeAll(looping.toSet())

    val ordered = mutableListOf<CourseSectionDto>()
    fun place(section: CourseSectionDto) {
        ordered += section
        subsectionIdsOf(section).distinct()
            .filter { parentOf[it] == section.id }
            .forEach { place(delegated.getValue(it)) }
    }
    sections.filter { it.id !in parentOf }.forEach(::place)
    return ordered
}

private fun isItsOwnAncestor(id: Int, parentOf: Map<Int, Int>): Boolean {
    val seen = mutableSetOf<Int>()
    var current = parentOf[id]
    while (current != null && current != id && seen.add(current)) current = parentOf[current]
    return current == id
}

private fun subsectionIdsOf(section: CourseSectionDto): List<Int> =
    section.modules.filter { it.modname == ModuleType.SUBSECTION }.mapNotNull(::delegatedSectionId)

/** The `sectionid` of the module's `customdata`, which Moodle may write as a number or as a string. */
private fun delegatedSectionId(module: CourseModuleDto): Int? {
    val data = try {
        module.customdata?.let { Json.parseToJsonElement(it) }
    } catch (_: SerializationException) {
        null
    }
    return ((data as? JsonObject)?.get("sectionid") as? JsonPrimitive)?.content?.toIntOrNull()
}
