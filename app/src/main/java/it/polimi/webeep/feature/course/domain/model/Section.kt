package it.polimi.webeep.feature.course.domain.model

/**
 * A course section, the unit the course screen groups modules by.
 *
 * @property sectionNumber Position of the section on screen, only good for sorting. It is not Moodle's section number:
 * Moodle lists the sections of subsections at the end, while here each follows the section it is in.
 */
data class Section(val id: Int, val name: String, val summary: String?, val sectionNumber: Int, val modules: List<Module>)
