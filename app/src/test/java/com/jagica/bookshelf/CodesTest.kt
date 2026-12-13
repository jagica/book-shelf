package com.jagica.bookshelf

import com.jagica.bookshelf.lookup.Codes
import com.jagica.bookshelf.scan.CoverParser
import com.jagica.bookshelf.scan.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodesTest {
    @Test fun gtin() {
        assertTrue(Codes.isGtin("9780306406157"))
        assertFalse(Codes.isGtin("9780306406158"))
        assertTrue(Codes.isGtin("077774644228")) // UPC-A
        assertTrue(Codes.isGtin("96385074"))     // EAN-8
    }

    @Test fun isbn10() {
        assertTrue(Codes.isIsbn10("0306406152"))
        assertTrue(Codes.isIsbn10("080442957X"))
        assertFalse(Codes.isIsbn10("0306406153"))
        assertEquals("9780306406157", Codes.isbn10to13("0306406152"))
    }

    @Test fun normalise() {
        assertEquals("9780306406157", Codes.normalise("978-0-306-40615-7"))
        assertEquals("9780306406157", Codes.normalise("0-306-40615-2"))
        assertEquals("077774644228", Codes.normalise("0 77774 64422 8"))
        assertNull(Codes.normalise("12345"))
        assertNull(Codes.normalise("9780306406158"))
    }

    @Test fun isbnInText() {
        assertEquals("9780306406157", Codes.findIsbn("Printed in France\nISBN 978-0-306-40615-7\n€ 12,50"))
        assertEquals("9780306406157", Codes.findIsbn("ISBN: 0-306-40615-2"))
        assertNull(Codes.findIsbn("Tel. 04 366 22 11 / 2024"))
    }

    @Test fun coverGuess() {
        val g = CoverParser.parse(
            listOf(
                OcrLine("UMBERTO ECO", 40),
                OcrLine("THE NAME OF THE ROSE", 70),
                OcrLine("Translated by William Weaver", 20),
                OcrLine("ISBN 978-0-306-40615-7", 12),
            )
        )
        assertEquals("The Name Of The Rose", g.title)
        assertEquals("Umberto Eco", g.creator)
        assertEquals("9780306406157", g.code)
    }
}
