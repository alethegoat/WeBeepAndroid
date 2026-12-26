package it.polimi.webeep.core.common

/** A token parameter, on its own or inside a value that is itself a URL. */
private val AUTH_PARAM = Regex("""(?:^|[?&;#])\s*(?:ws|private_?)?token=""", RegexOption.IGNORE_CASE)
private val PERCENT_ESCAPE = Regex("%([0-9a-fA-F]{2})")

/** Rewrites `/pluginfile.php/` to its token-authenticated `/webservice/pluginfile.php/` twin. */
fun normalizePluginFileUrl(url: String): String = if (url.contains("/webservice/pluginfile.php/")) {
    url
} else {
    url.replace("/pluginfile.php/", "/webservice/pluginfile.php/")
}

/**
 * Removes tokens from query strings and fragments before persisting URLs to disk (Room, nav args). Servers decode the names
 * of the parameters and PHP code may ignore their case, so any spelling counts, also inside the URL of a redirect.
 * Pure string logic, so every layer can use it without depending on the network package.
 */
fun stripAuthFromUrl(url: String): String {
    if (url.isBlank()) return url

    val normalizedUrl = normalizePluginFileUrl(url)
    val address = normalizedUrl.substringBefore('#')
    val fragment = normalizedUrl.substring(address.length).takeUnless(::carriesAuth).orEmpty()
    val base = address.substringBefore('?')
    val keptParams = address.substringAfter('?', "").split('&').filter { it.substringBefore('=').isNotEmpty() && !carriesAuth(it) }
    val query = if (keptParams.isEmpty()) "" else "?${keptParams.joinToString("&")}"
    return base + query + fragment
}

// Twice: a URL inside a parameter is escaped once more. Unlike URLDecoder, this never fails on a stray percent sign.
private fun carriesAuth(part: String): Boolean = AUTH_PARAM.containsMatchIn(unescape(unescape(part)))

private fun unescape(text: String): String = PERCENT_ESCAPE.replace(text) { it.groupValues[1].toInt(radix = 16).toChar().toString() }
