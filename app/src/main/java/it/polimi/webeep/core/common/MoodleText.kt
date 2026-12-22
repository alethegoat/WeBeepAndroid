package it.polimi.webeep.core.common

/** Cleaning of the user-visible strings Moodle returns (multi-language tags, HTML markup and entities). */
object MoodleText {
    private val singleMlangRegex = """\{mlang\s+([a-zA-Z0-9_-]+)\}(.*?)\{mlang\}""".toRegex(RegexOption.DOT_MATCHES_ALL)
    private val whitespaceRegex = Regex("""\s+""")

    // One alternation for every kind of entity, so that a single pass decodes each of them exactly once.
    private val entityRegex = Regex("""&(#[0-9]+|#[xX][0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]*);""")

    private const val HEX_RADIX = 16
    private const val NO_BREAK_SPACE = 0xA0
    private val surrogates = Char.MIN_SURROGATE.code..Char.MAX_SURROGATE.code

    /** Latin-1 letters found in Italian and in people's names, listed in lower case only. */
    private val accentedLetters = mapOf(
        "agrave" to 'à', "egrave" to 'è', "igrave" to 'ì', "ograve" to 'ò', "ugrave" to 'ù',
        "aacute" to 'á', "eacute" to 'é', "iacute" to 'í', "oacute" to 'ó', "uacute" to 'ú',
        "acirc" to 'â', "ecirc" to 'ê', "icirc" to 'î', "ocirc" to 'ô', "ucirc" to 'û',
        "auml" to 'ä', "euml" to 'ë', "iuml" to 'ï', "ouml" to 'ö', "uuml" to 'ü',
        "atilde" to 'ã', "ntilde" to 'ñ', "otilde" to 'õ', "ccedil" to 'ç'
    )

    /** Entity names are case-sensitive: `&Egrave;` and `&egrave;` are different letters. */
    private val namedEntities: Map<String, Char> = accentedLetters +
        accentedLetters.map { (name, letter) -> name.replaceFirstChar { it.uppercaseChar() } to letter.uppercaseChar() } +
        mapOf(
            "amp" to '&', "quot" to '"', "apos" to '\'', "lt" to '<', "gt" to '>', "nbsp" to ' ', "szlig" to 'ß',
            "laquo" to '«', "raquo" to '»', "lsquo" to '‘', "rsquo" to '’', "sbquo" to '‚',
            "ldquo" to '“', "rdquo" to '”', "bdquo" to '„', "ndash" to '–', "mdash" to '—',
            "bull" to '•', "middot" to '·', "hellip" to '…', "euro" to '€', "copy" to '©', "reg" to '®', "trade" to '™',
            "deg" to '°', "times" to '×', "divide" to '÷', "plusmn" to '±', "frac12" to '½', "sup2" to '²', "sup3" to '³',
            "le" to '≤', "ge" to '≥', "ne" to '≠', "larr" to '←', "rarr" to '→'
        )

    /**
     * Plain-text fields (course, section and module names): resolves the multi-language tags and unescapes the
     * entities Moodle puts in them (`&amp;` for `&`), so the result can be shown as is.
     *
     * Not for HTML fields: unescaping before the markup is stripped would turn an escaped `&lt;` into a tag.
     * Use [resolveLanguage] there and let [cleanHtml] unescape.
     */
    fun parse(text: String?, preferredLang: String): String = unescapeHtml(resolveLanguage(text, preferredLang))

    /**
     * Resolves Moodle multi-language tags (`{mlang xx}...{mlang}`) to a single language, leaving markup and entities alone.
     * Picks the block matching [preferredLang], or the first available one if there is no match.
     */
    fun resolveLanguage(text: String?, preferredLang: String): String {
        if (text.isNullOrEmpty()) return ""
        if (!text.contains("{mlang")) return text

        val tags = singleMlangRegex.findAll(text).toList()
        if (tags.isEmpty()) return text

        val hasPreferredLang = tags.any { it.groupValues[1] == preferredLang }
        val firstLang = tags.firstOrNull()?.groupValues?.get(1)
        val langToKeep = if (hasPreferredLang) preferredLang else firstLang

        return text.replace(singleMlangRegex) { matchResult ->
            val lang = matchResult.groupValues[1]
            val content = matchResult.groupValues[2]
            if (lang == langToKeep) content else ""
        }.trim()
    }

    private val HTML_TAG_REGEX = Regex("<[^>]*>")

    /**
     * Strips HTML tags, unescapes entities and collapses whitespace; blank input gives `""`.
     */
    fun cleanHtml(text: String?): String {
        if (text.isNullOrBlank()) return ""
        val withoutTags = text.replace(HTML_TAG_REGEX, " ")
        return unescapeHtml(withoutTags).replace(whitespaceRegex, " ").trim()
    }

    /**
     * Decodes the numeric and known named HTML entities of Moodle titles, summaries and descriptions. A decoded text is
     * not scanned again (`&amp;lt;` gives `&lt;`); anything unknown or invalid is left as written.
     */
    fun unescapeHtml(text: String?): String {
        if (text.isNullOrEmpty()) return ""
        if (!text.contains('&')) return text
        return entityRegex.replace(text) { match -> decodeEntity(match.groupValues[1]) ?: match.value }
    }

    private fun decodeEntity(entity: String): String? {
        if (!entity.startsWith('#')) return namedEntities[entity]?.toString()

        val number = entity.drop(1)
        val codePoint = if (number.startsWith('x') || number.startsWith('X')) {
            number.drop(1).toIntOrNull(HEX_RADIX)
        } else {
            number.toIntOrNull()
        }
        return when {
            codePoint == null || codePoint == 0 || codePoint in surrogates || !Character.isValidCodePoint(codePoint) -> null
            codePoint == NO_BREAK_SPACE -> " "
            else -> String(Character.toChars(codePoint))
        }
    }
}
