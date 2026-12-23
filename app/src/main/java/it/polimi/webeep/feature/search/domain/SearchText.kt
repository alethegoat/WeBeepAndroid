package it.polimi.webeep.feature.search.domain

import java.text.Normalizer

private const val LAST_ASCII = '\u007F'

/** Characters the search reads as a letter plus a mark: "è", but also an "e" followed by the accent alone, as macOS writes names. */
private fun Char.isMark(): Boolean = category == CharCategory.NON_SPACING_MARK

/** The letter without case and accents, or null for an accent on its own. */
private fun fold(char: Char): Char? = when {
    char <= LAST_ASCII -> char.lowercaseChar()
    char.isMark() -> null
    else -> Normalizer.normalize(char.toString(), Normalizer.Form.NFD).first().lowercaseChar()
}

/** This text as the search compares it: without case and accents, so that "perche" finds "Perché". */
internal fun String.foldedForSearch(): String = buildString(length) {
    for (char in this@foldedForSearch) fold(char)?.let(::append)
}

/** The words of a query, folded; each one has to be found. */
internal fun searchWords(query: String): List<String> = query.foldedForSearch().split(Regex("\\s+")).filter { it.isNotEmpty() }.distinct()

/** Whether [query] says enough to search: with one letter nearly everything would match. */
fun isSearchable(query: String): Boolean = searchWords(query).sumOf { it.length } >= MIN_QUERY_LETTERS

private const val MIN_QUERY_LETTERS = 2

/**
 * Where the words of [query] are in [text], as ranges of [text] itself, accents included; in order and without overlaps.
 */
fun matchesOf(query: String, text: String): List<IntRange> {
    // The folded text can be shorter than the original: this leads back from one to the other.
    val origins = IntArray(text.length)
    val folded = StringBuilder(text.length)
    text.forEachIndexed { index, char ->
        fold(char)?.let {
            origins[folded.length] = index
            folded.append(it)
        }
    }
    val found = searchWords(query).flatMap { word -> occurrences(folded, word) }.sortedBy { it.first }
    return merged(found).map { range ->
        var last = origins[range.last]
        while (last < text.lastIndex && text[last + 1].isMark()) last++
        origins[range.first]..last
    }
}

private fun occurrences(text: CharSequence, word: String): List<IntRange> =
    generateSequence(text.indexOf(word)) { text.indexOf(word, startIndex = it + word.length) }
        .takeWhile { it >= 0 }
        .map { it until it + word.length }
        .toList()

private fun merged(sorted: List<IntRange>): List<IntRange> = buildList {
    for (range in sorted) {
        val previous = lastOrNull()
        if (previous != null && range.first <= previous.last + 1) {
            set(lastIndex, previous.first..maxOf(previous.last, range.last))
        } else {
            add(range)
        }
    }
}
