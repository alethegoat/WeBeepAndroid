package it.polimi.webeep.feature.download.domain

import it.polimi.webeep.core.common.stripAuthFromUrl

private const val PLUGIN_FILE_SEGMENT = "/webservice/pluginfile.php/"
private val CONTENT_REVISION = Regex("""(/mod_[a-z0-9_]+/content/)\d+/""")

/**
 * Identity of a Moodle file across edits: the URL without token and query, with Moodle's revision number replaced.
 *
 * Moodle puts a revision in `/mod_<name>/content/<revision>/` and bumps it at every edit of the module, even when a file
 * is unchanged, so keeping it would make every edit look like a new file. Other numbers in the path identify things
 * (a book chapter, a context) and stay. URLs that are not Moodle files are only stripped of the token.
 */
fun downloadKeyOf(url: String): String {
    val clean = stripAuthFromUrl(url)
    val path = clean.substringBefore('#').substringBefore('?')
    if (PLUGIN_FILE_SEGMENT !in path) return clean
    return path.replace(CONTENT_REVISION) { "${it.groupValues[1]}0/" }
}
