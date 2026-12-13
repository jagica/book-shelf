package com.jagica.bookshelf.scan

import com.jagica.bookshelf.lookup.Codes

/** One OCR line with its height in pixels (bigger text = more important). */
data class OcrLine(val text: String, val height: Int)

data class CoverGuess(val title: String, val creator: String, val code: String?)

/**
 * Rough guess from the text on a cover: the biggest line is the title,
 * the next biggest different line is the author / artist. The user checks the result.
 */
object CoverParser {
    private val noise = Regex("""(?i)\b(isbn|ean|www\.|http|©|\(c\)|prix|price|€|\$)""")

    fun parse(lines: List<OcrLine>): CoverGuess {
        val code = Codes.findIsbn(lines.joinToString("\n") { it.text })
        val useful = lines
            .map { it.copy(text = it.text.trim()) }
            .filter { it.text.length >= 2 && !noise.containsMatchIn(it.text) }
            .filter { l -> l.text.count { it.isLetter() } >= l.text.length / 2 }
        val sorted = useful.sortedByDescending { it.height }
        val title = sorted.firstOrNull()?.text ?: ""
        val creator = sorted.drop(1).firstOrNull { !it.text.equals(title, ignoreCase = true) }?.text ?: ""
        return CoverGuess(tidy(title), tidy(creator), code)
    }

    /** "THE NAME OF THE ROSE" → "The Name Of The Rose"; mixed case is kept. */
    fun tidy(s: String): String {
        val t = s.replace(Regex("""\s+"""), " ").trim()
        if (t.any { it.isLowerCase() }) return t
        return t.lowercase().split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } }
    }
}
