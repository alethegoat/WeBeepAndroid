package it.polimi.webeep.core.common

/** Two-letter code of the language the UI is shown in; used to choose among the languages of a Moodle text. */
fun interface ContentLanguage {
    /** The code to use now: the user can change the language while the app is running. */
    fun current(): String
}
