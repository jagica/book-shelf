package com.jagica.bookshelf

import com.jagica.bookshelf.lookup.BookLookup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookLookupTest {
    private val ol = """
        {"ISBN:9780140328721": {"title": "Fantastic Mr Fox", "authors": [{"name": "Roald Dahl"}],
         "publishers": [{"name": "Puffin"}], "publish_date": "October 1, 1988", "number_of_pages": 96,
         "subjects": [{"name": "Foxes"}],
         "cover": {"small": "https://covers.openlibrary.org/b/id/1-S.jpg", "large": "https://covers.openlibrary.org/b/id/1-L.jpg"}}}
    """.trimIndent()

    private val gb = """
        {"totalItems": 1, "items": [{"volumeInfo": {"title": "Fantastic Mr. Fox", "subtitle": "Illustrated",
         "authors": ["Roald Dahl", "Quentin Blake"], "publisher": "Puffin Books", "publishedDate": "1988-10-01",
         "pageCount": 90, "categories": ["Juvenile Fiction"],
         "imageLinks": {"thumbnail": "http://books.google.com/books/content?id=x&printsec=frontcover&img=1&zoom=1&edge=curl"}}}]}
    """.trimIndent()

    @Test fun openLibrary() {
        val f = BookLookup.parseOpenLibrary(ol, "9780140328721")!!
        assertEquals("Fantastic Mr Fox", f.item.title)
        assertEquals("Roald Dahl", f.item.creator)
        assertEquals("Puffin", f.item.publisher)
        assertEquals(1988, f.item.year)
        assertEquals(96, f.item.count)
        assertEquals("https://covers.openlibrary.org/b/id/1-L.jpg", f.coverUrl)
    }

    @Test fun openLibraryEmpty() {
        assertNull(BookLookup.parseOpenLibrary("{}", "9780140328721"))
    }

    @Test fun google() {
        val f = BookLookup.parseGoogle(gb)!!
        assertEquals("Fantastic Mr. Fox: Illustrated", f.item.title)
        assertEquals("Roald Dahl, Quentin Blake", f.item.creator)
        assertEquals(1988, f.item.year)
        assertEquals("Juvenile Fiction", f.item.genre)
        assertEquals("https://books.google.com/books/content?id=x&printsec=frontcover&img=1&zoom=1", f.coverUrl)
    }

    @Test fun googleEmpty() {
        assertNull(BookLookup.parseGoogle("""{"kind": "books#volumes", "totalItems": 0}"""))
    }

    @Test fun mergeTakesFirstValueAndGoogleGenre() {
        val a = BookLookup.parseOpenLibrary(ol, "9780140328721")!!
        val g = BookLookup.parseGoogle(gb)!!
        val m = BookLookup.mergeAll(listOf(a, g), g, "9780140328721")
        assertEquals("Fantastic Mr Fox", m.item.title)
        assertEquals("Juvenile Fiction", m.item.genre)
        assertEquals(96, m.item.count)
        assertEquals("https://covers.openlibrary.org/b/id/1-L.jpg", m.coverUrl)
    }

    @Test fun openLibrarySearch() {
        val f = BookLookup.parseOpenLibrarySearch(
            """{"numFound": 1, "docs": [{"title": "L'Étranger", "author_name": ["Albert Camus"],
               "publisher": ["Gallimard"], "first_publish_year": 1942, "cover_i": 12345}]}"""
        )!!
        assertEquals("L'Étranger", f.item.title)
        assertEquals("Albert Camus", f.item.creator)
        assertEquals(1942, f.item.year)
        assertEquals("https://covers.openlibrary.org/b/id/12345-L.jpg", f.coverUrl)
        assertNull(BookLookup.parseOpenLibrarySearch("""{"numFound": 0, "docs": []}"""))
    }

    @Test fun bnf() {
        val xml = """<srw:searchRetrieveResponse><srw:numberOfRecords>1</srw:numberOfRecords><srw:records><srw:record>
            <srw:recordData><oai_dc:dc xmlns:dc="http://purl.org/dc/elements/1.1/">
            <dc:identifier>https://catalogue.bnf.fr/ark:/12148/cb1</dc:identifier>
            <dc:title>L&apos;étranger / Albert Camus</dc:title>
            <dc:creator>Camus, Albert (1913-1960). Auteur du texte</dc:creator>
            <dc:publisher>Gallimard (Paris)</dc:publisher>
            <dc:date>1972</dc:date>
            <dc:format>186 p. ; 18 cm</dc:format>
            </oai_dc:dc></srw:recordData></srw:record></srw:records></srw:searchRetrieveResponse>"""
        val f = BookLookup.parseDublinCore(xml)!!
        assertEquals("L'étranger", f.item.title)
        assertEquals("Albert Camus", f.item.creator)
        assertEquals("Gallimard", f.item.publisher)
        assertEquals(1972, f.item.year)
        assertEquals(186, f.item.count)
    }

    @Test fun dnb() {
        val xml = """<record><dc:title>Der Vorleser : Roman / Bernhard Schlink</dc:title>
            <dc:creator>Schlink, Bernhard [Verfasser]</dc:creator>
            <dc:publisher>Zürich : Diogenes</dc:publisher><dc:date>2009</dc:date></record>"""
        val f = BookLookup.parseDublinCore(xml)!!
        assertEquals("Der Vorleser: Roman", f.item.title)
        assertEquals("Bernhard Schlink", f.item.creator)
        assertEquals("Diogenes", f.item.publisher)
        assertEquals(2009, f.item.year)
    }

    @Test fun noRecord() {
        assertNull(BookLookup.parseDublinCore("<srw:searchRetrieveResponse><srw:numberOfRecords>0</srw:numberOfRecords></srw:searchRetrieveResponse>"))
    }
}
