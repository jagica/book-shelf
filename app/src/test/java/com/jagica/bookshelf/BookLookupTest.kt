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

    @Test fun mergePrefersOpenLibraryButGenreFromGoogle() {
        val m = BookLookup.merge(BookLookup.parseOpenLibrary(ol, "9780140328721"), BookLookup.parseGoogle(gb))
        assertEquals("Fantastic Mr Fox", m.item.title)
        assertEquals("Juvenile Fiction", m.item.genre)
        assertEquals(96, m.item.count)
    }
}
