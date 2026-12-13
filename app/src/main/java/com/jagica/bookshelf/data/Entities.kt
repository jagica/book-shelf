package com.jagica.bookshelf.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One book or one CD. The meaning of some fields depends on the app (see Kind):
 * creator = author / artist, publisher = publisher / label, count = pages / tracks.
 * shelfId/slotRow/slotCol are null when the item is not on a shelf.
 */
@Entity(
    tableName = "items",
    indices = [Index("code"), Index(value = ["shelfId", "slotRow", "slotCol"], unique = true)],
)
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val creator: String = "",
    val publisher: String = "",
    val year: Int? = null,
    /** Barcode: ISBN-13 / EAN / UPC, digits only. */
    val code: String = "",
    val genre: String = "",
    val format: String = "",
    val count: Int? = null,
    val price: Double? = null,
    val notes: String = "",
    /** File name inside filesDir/covers, or null. */
    val photo: String? = null,
    val shelfId: Long? = null,
    val slotRow: Int? = null,
    val slotCol: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun label(): String = title.ifBlank { "(no title)" }

    /** "Creator · year" line for lists. */
    fun byLine(): String = listOf(creator, year?.toString() ?: "").filter { it.isNotBlank() }.joinToString(" · ")
}

/** A bookcase or a CD rack: rows (shelves) × columns (places). */
@Entity(tableName = "shelves")
data class Shelf(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val rowCount: Int,
    val colCount: Int,
)
