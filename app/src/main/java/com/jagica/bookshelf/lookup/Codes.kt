package com.jagica.bookshelf.lookup

/** Barcode helpers: EAN-13 / EAN-8 / UPC-A checks, ISBN-10 → ISBN-13, finding an ISBN in OCR text. */
object Codes {
    /** True if [d] (digits only, length 8, 12, 13 or 14) has a correct GTIN check digit. */
    fun isGtin(d: String): Boolean {
        if (d.length !in setOf(8, 12, 13, 14) || !d.all { it.isDigit() }) return false
        return gtinCheck(d.dropLast(1)) == d.last().digitToInt()
    }

    /** Check digit for a GTIN payload (all digits but the last). */
    fun gtinCheck(payload: String): Int {
        var sum = 0
        payload.reversed().forEachIndexed { i, c -> sum += c.digitToInt() * (if (i % 2 == 0) 3 else 1) }
        return (10 - sum % 10) % 10
    }

    fun isIsbn10(s: String): Boolean {
        if (s.length != 10 || !s.take(9).all { it.isDigit() }) return false
        val last = s[9]
        if (!(last.isDigit() || last == 'X')) return false
        var sum = 0
        for (i in 0 until 9) sum += (10 - i) * s[i].digitToInt()
        sum += if (last == 'X') 10 else last.digitToInt()
        return sum % 11 == 0
    }

    fun isbn10to13(s: String): String {
        val payload = "978" + s.take(9)
        return payload + gtinCheck(payload)
    }

    /**
     * Cleans a scanned or typed code. Returns digits of a valid GTIN, an ISBN-13 for a
     * valid ISBN-10, or null if the code is not valid.
     */
    fun normalise(raw: String): String? {
        val s = raw.uppercase().filter { it.isDigit() || it == 'X' }
        return when {
            isIsbn10(s) -> isbn10to13(s)
            isGtin(s) -> s
            else -> null
        }
    }

    private val isbnLike = Regex("""(?<![0-9])(97[89][\s-]?(?:[0-9][\s-]?){9}[0-9]|(?:[0-9][\s-]?){9}[0-9Xx])(?![0-9])""")

    /** Finds the first valid ISBN (13 or 10) in free text such as OCR output. */
    fun findIsbn(text: String): String? =
        isbnLike.findAll(text).mapNotNull { normalise(it.value) }.firstOrNull()
}
