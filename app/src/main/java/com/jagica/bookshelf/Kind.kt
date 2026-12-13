package com.jagica.bookshelf

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.jagica.bookshelf.data.Item
import com.jagica.bookshelf.lookup.BookLookup
import com.jagica.bookshelf.lookup.Found

/** Everything that differs between the books app and the CD app. */
object Kind {
    const val APP = "Bookshelf"
    const val FILE_PREFIX = "books"
    const val ONE = "book"
    const val MANY = "books"
    const val One = "Book"
    const val Many = "Books"
    const val CREATOR = "Author"
    const val PUBLISHER = "Publisher"
    const val CODE = "ISBN"
    const val COUNT = "Pages"
    const val SEARCH_HINT = "Search title, author, genre, ISBN…"

    const val SHELF = "Bookcase"
    const val SHELF_EXAMPLE = "Living room"
    const val ROW = "Shelf"
    const val ROWS = "Shelves"
    const val COLS = "Books per shelf"
    const val DEFAULT_ROWS = 5
    const val DEFAULT_COLS = 30

    /** Size of one place in the shelf grid (dp): a narrow, tall spine. */
    const val CELL_W = 30
    const val CELL_H = 64

    val FORMATS = listOf("Hardcover", "Paperback", "Pocket", "Comic")

    val icon: ImageVector get() = Icons.AutoMirrored.Filled.MenuBook
    val primary = Color(0xFF1F4E79)
    val primaryLight = Color(0xFFD6E4F2)

    /** Short text on a spine in the shelf grid: author's surname, else the title. */
    fun spine(i: Item): String {
        val surname = i.creator.split(',', ';', '&').first().trim().split(' ').lastOrNull().orEmpty()
        return surname.ifBlank { i.title }.take(8)
    }

    suspend fun lookup(code: String): Found? = BookLookup.lookup(code)
}
