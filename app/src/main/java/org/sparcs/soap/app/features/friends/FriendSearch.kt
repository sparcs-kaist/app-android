package org.sparcs.soap.app.features.friends

import org.sparcs.soap.app.domain.models.otl.Friend
import java.text.Normalizer
import java.util.Locale

/**
 * The friends whose names contain [query], ignoring case and accents, as iOS's
 * `localizedStandardContains` does. Everyone when the query is blank.
 *
 * Both sides are decomposed, so a Hangul syllable still being typed matches too: "혀" finds "혁원".
 */
internal fun List<Friend>.matching(query: String): List<Friend> {
    val needle = query.trim().searchKey()
    if (needle.isEmpty()) return this
    return filter { needle in it.name.searchKey() }
}

private val diacritics = Regex("\\p{Mn}+")

private fun String.searchKey(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(diacritics, "").lowercase(Locale.ROOT)
