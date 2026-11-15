package com.example.note_app_kotllin.domain.models

import java.text.Normalizer

@ConsistentCopyVisibility
data class NoteHashtag internal constructor(val name: String, val key: String) {
    val label: String get() = "#$name"
}

internal object NoteHashtags {
    private const val NAME = """[\p{L}\p{Nd}_][\p{L}\p{M}\p{Nd}_]*"""
    private val namePattern = Regex(NAME)
    // URL tokens are consumed before looking for tags, including fragments after URL punctuation.
    private val tokens = Regex(
        """(?i:(?<![A-Z0-9+.-])(?:[A-Z][A-Z0-9+.-]*://|www\.|mailto:|data:)[^\s\p{Z}<>"']*)|(#$NAME)"""
    )

    fun ranges(text: String): Sequence<IntRange> =
        if ('#' !in text) emptySequence()
        else tokens.findAll(text).mapNotNull { match ->
            match.groups[1]?.range?.takeIf { it.first == 0 || isBoundary(text.codePointBefore(it.first)) }
        }

    fun keys(text: String): Set<String> = ranges(text).mapTo(linkedSetOf()) { range ->
        keyFor(text.substring(range.first + 1, range.last + 1))
    }

    fun fromName(input: String): NoteHashtag? {
        val name = input.trim()
        return if (namePattern.matches(name)) NoteHashtag(name, keyFor(name)) else null
    }

    private fun isBoundary(previous: Int): Boolean =
        !Character.isLetterOrDigit(previous) &&
            Character.getType(previous) !in Character.NON_SPACING_MARK.toInt()..Character.COMBINING_SPACING_MARK.toInt() &&
            (previous > Char.MAX_VALUE.code || previous.toChar() !in "_#/@\\?&=%")

    private fun keyFor(name: String): String {
        val canonical = Normalizer.normalize(name, Normalizer.Form.NFC)
        return buildString(canonical.length) {
            var offset = 0
            while (offset < canonical.length) {
                val codePoint = canonical.codePointAt(offset)
                appendCodePoint(Character.toLowerCase(Character.toUpperCase(codePoint)))
                offset += Character.charCount(codePoint)
            }
        }
    }
}
