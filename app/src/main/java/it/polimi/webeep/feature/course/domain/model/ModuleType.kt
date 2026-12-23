package it.polimi.webeep.feature.course.domain.model

/** Moodle `modname` values the app understands, and the groups call sites reason about. */
object ModuleType {
    const val RESOURCE = "resource"
    const val FOLDER = "folder"
    const val URL = "url"
    const val LTI = "lti"
    const val WEBEX = "webex"

    /** Text written straight into the course page: there is nothing to open. */
    const val LABEL = "label"

    /** Stands for a section of its own inside another one (Moodle 4.5): the section is shown, the module is not. */
    const val SUBSECTION = "subsection"

    /** Modules that carry downloadable files. */
    val FileBearing = setOf(RESOURCE, FOLDER)

    /** Modules that only point to an external page. */
    val Link = setOf(URL, LTI, WEBEX)

    /**
     * Assignments, quizzes, forums and every other module with a page of its own, which the app opens on WeBeep. Not a list,
     * so that a type the app does not know is shown too. An activity has no files.
     */
    object Activity {
        private val others = FileBearing + Link + LABEL + SUBSECTION

        /** Whether modules of the Moodle type [modName] are activities. */
        operator fun contains(modName: String): Boolean = modName !in others
    }
}
