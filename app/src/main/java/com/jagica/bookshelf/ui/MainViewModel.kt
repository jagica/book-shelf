package com.jagica.bookshelf.ui

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jagica.bookshelf.CollectionApp
import com.jagica.bookshelf.backup.Backup
import com.jagica.bookshelf.data.Item
import com.jagica.bookshelf.data.Shelf
import com.jagica.bookshelf.lookup.Draft
import com.jagica.bookshelf.lookup.Drafts
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val repo = (app as CollectionApp).repo
    private val dao = repo.dao

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val items = dao.items().state(emptyList())
    val shelves = dao.shelves().state(emptyList())
    val unplaced = dao.unplaced().state(emptyList())

    fun item(id: Long) = dao.itemFlow(id)
    fun shelf(id: Long) = dao.shelfFlow(id)
    fun itemsOnShelf(id: Long) = dao.itemsOnShelf(id)

    /** Result of the last scan, picked up once by the edit screen. */
    private var draft: Draft? = null
    fun setDraft(d: Draft) { draft = d }
    fun takeDraft(): Draft? = draft.also { draft = null }

    fun toast(msg: String) = Toast.makeText(getApplication(), msg, Toast.LENGTH_LONG).show()

    fun save(item: Item, onDone: (Long) -> Unit) = viewModelScope.launch { onDone(repo.save(item)) }

    fun delete(item: Item, onDone: () -> Unit) = viewModelScope.launch { repo.delete(item); onDone() }

    /** Online lookup from the edit screen. */
    fun lookup(code: String, onResult: (Draft) -> Unit) = viewModelScope.launch {
        onResult(Drafts.fromCode(code, repo.coversDir))
    }

    fun place(itemId: Long, shelfId: Long, row: Int, col: Int, onDone: () -> Unit = {}) =
        viewModelScope.launch {
            if (repo.place(itemId, shelfId, row, col)) onDone() else toast("That place is already taken.")
        }

    fun unplace(itemId: Long) = viewModelScope.launch { repo.unplace(itemId) }

    fun createShelf(name: String, rows: Int, cols: Int) =
        viewModelScope.launch { repo.createShelf(name, rows, cols) }

    fun updateShelf(shelf: Shelf) = viewModelScope.launch {
        if (!repo.updateShelf(shelf)) toast("Some ${com.jagica.bookshelf.Kind.MANY} would fall outside the new size. Move them first.")
    }

    fun deleteShelf(id: Long, onDone: () -> Unit) = viewModelScope.launch { repo.deleteShelf(id); onDone() }

    fun exportBackup(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        onResult(runCatching { Backup.export(getApplication(), repo, uri) }
            .getOrElse { "Backup failed: ${it.message}" })
    }

    fun importBackup(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        onResult(runCatching { Backup.import(getApplication(), repo, uri) }
            .getOrElse { "Restore failed: ${it.message}" })
    }
}
