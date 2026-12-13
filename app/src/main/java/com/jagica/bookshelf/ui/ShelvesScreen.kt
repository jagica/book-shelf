package com.jagica.bookshelf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jagica.bookshelf.Kind
import com.jagica.bookshelf.data.Item
import com.jagica.bookshelf.data.Shelf

// ---------------------------------------------------------------- list of shelves

@Composable
fun ShelvesScreen(vm: MainViewModel, openShelf: (Long) -> Unit, openItem: (Long) -> Unit) {
    val shelves by vm.shelves.collectAsStateWithLifecycle()
    val unplaced by vm.unplaced.collectAsStateWithLifecycle()
    var newShelf by remember { mutableStateOf(false) }

    ScreenScaffold(
        title = "${Kind.SHELF}s",
        floatingActionButton = {
            FloatingActionButton(onClick = { newShelf = true }) { Icon(Icons.Filled.Add, "New ${Kind.SHELF}") }
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            if (shelves.isEmpty()) item {
                Text(
                    "No ${Kind.SHELF.lowercase()} yet. Tap + to describe one: a name, " +
                        "the number of ${Kind.ROWS.lowercase()} and ${Kind.COLS.lowercase()}.",
                    modifier = Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge,
                )
            }
            items(shelves, key = { it.id }) { s ->
                ListItem(
                    modifier = Modifier.clickable { openShelf(s.id) },
                    leadingContent = { Icon(Icons.Filled.GridView, null) },
                    headlineContent = { Text(s.name, fontWeight = FontWeight.Medium) },
                    supportingContent = {
                        Text("${s.rowCount} ${Kind.ROWS.lowercase()} × ${s.colCount} places · ${s.rowCount * s.colCount} places")
                    },
                )
                HorizontalDivider()
            }
            item {
                Text(
                    "Not on a ${Kind.SHELF.lowercase()} (${unplaced.size})", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp),
                )
                if (unplaced.isEmpty()) Text(
                    "Every ${Kind.ONE} has a place.", modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            items(unplaced, key = { "u${it.id}" }) { i ->
                ListItem(
                    modifier = Modifier.clickable { openItem(i.id) },
                    leadingContent = { CoverThumb(vm.repo.photoFile(i.photo), i.creator, 30.dp, 42.dp) },
                    headlineContent = { Text(i.label(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(i.byLine()) },
                )
            }
        }
    }

    if (newShelf) ShelfDialog(null, onDismiss = { newShelf = false }) { name, rows, cols ->
        newShelf = false; vm.createShelf(name, rows, cols)
    }
}

@Composable
fun ShelfDialog(shelf: Shelf?, onDismiss: () -> Unit, onSave: (String, Int, Int) -> Unit) {
    var name by remember { mutableStateOf(shelf?.name ?: "") }
    var rows by remember { mutableStateOf(shelf?.rowCount?.toString() ?: Kind.DEFAULT_ROWS.toString()) }
    var cols by remember { mutableStateOf(shelf?.colCount?.toString() ?: Kind.DEFAULT_COLS.toString()) }
    val r = rows.toIntOrNull()?.takeIf { it in 1..50 }
    val c = cols.toIntOrNull()?.takeIf { it in 1..200 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (shelf == null) "New ${Kind.SHELF.lowercase()}" else "Edit ${Kind.SHELF.lowercase()}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name (e.g. ${Kind.SHELF_EXAMPLE})") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        rows, { v -> rows = v.filter { it.isDigit() }.take(2) }, label = { Text(Kind.ROWS) },
                        singleLine = true, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        cols, { v -> cols = v.filter { it.isDigit() }.take(3) }, label = { Text(Kind.COLS) },
                        singleLine = true, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && r != null && c != null,
                onClick = { if (r != null && c != null) onSave(name.trim(), r, c) },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------- one shelf as a grid

@Composable
fun ShelfScreen(
    vm: MainViewModel, shelfId: Long, placeItemId: Long?,
    onBack: () -> Unit, openItem: (Long) -> Unit,
) {
    val shelf by remember(shelfId) { vm.shelf(shelfId) }.collectAsState(initial = null)
    val onShelf by remember(shelfId) { vm.itemsOnShelf(shelfId) }.collectAsState(initial = emptyList())
    val all by vm.items.collectAsStateWithLifecycle()
    val unplaced by vm.unplaced.collectAsStateWithLifecycle()

    // Item waiting to be dropped on a place (from the item screen, or "Move" here).
    var placing by remember { mutableStateOf(placeItemId) }
    var cellMenu by remember { mutableStateOf<Item?>(null) }
    var pickFor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var edit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val s = shelf
    val placingTitle = placing?.let { id -> all.firstOrNull { it.id == id }?.label() }

    ScreenScaffold(
        title = s?.name ?: Kind.SHELF,
        onBack = onBack,
        actions = {
            if (s != null) {
                IconButton(onClick = { edit = true }) { Icon(Icons.Filled.Edit, "Edit") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") }
            }
        },
    ) { pad ->
        if (s == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { Text("Not found.") }
            return@ScreenScaffold
        }
        val bySlot = onShelf.associateBy { (it.slotRow ?: -1) to (it.slotCol ?: -1) }
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (placing != null) {
                Card(Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Tap an empty place for: ${placingTitle ?: "this ${Kind.ONE}"}", modifier = Modifier.weight(1f))
                        TextButton(onClick = { placing = null }) { Text("Cancel") }
                    }
                }
            } else {
                Text(
                    "${onShelf.size} of ${s.rowCount * s.colCount} places used. Tap a ${Kind.ONE} for options, " +
                        "an empty place to put a ${Kind.ONE} there.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                Column(Modifier.padding(12.dp)) {
                    Row {
                        Box(Modifier.size(28.dp))
                        for (c in 0 until s.colCount) Header("${c + 1}", Kind.CELL_W)
                    }
                    for (row in 0 until s.rowCount) {
                        Row(Modifier.padding(bottom = 2.dp), verticalAlignment = Alignment.Bottom) {
                            Header("${row + 1}", 28)
                            for (col in 0 until s.colCount) {
                                val cur = bySlot[row to col]
                                Cell(cur, highlight = placing != null && cur == null) {
                                    val p = placing
                                    when {
                                        p != null && cur == null ->
                                            vm.place(p, s.id, row, col) {
                                                placing = null
                                                if (placeItemId != null) onBack()
                                            }
                                        p != null -> Unit // taken; ignore while placing
                                        cur != null -> cellMenu = cur
                                        else -> pickFor = row to col
                                    }
                                }
                            }
                        }
                        // The shelf board under each row.
                        Box(
                            Modifier.padding(start = 28.dp, bottom = 10.dp)
                                .size((s.colCount * Kind.CELL_W).dp, 4.dp)
                                .background(Color(0xFF8B6B4A), RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        }
    }

    cellMenu?.let { it ->
        AlertDialog(
            onDismissRequest = { cellMenu = null },
            title = { Text(it.label()) },
            text = {
                Text(listOf(it.byLine(), "${Kind.ROW} ${(it.slotRow ?: 0) + 1}, place ${(it.slotCol ?: 0) + 1}")
                    .filter { t -> t.isNotBlank() }.joinToString("\n"))
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { cellMenu = null; openItem(it.id) }) { Text("Open") }
                    TextButton(onClick = { cellMenu = null; placing = it.id }) { Text("Move") }
                    TextButton(onClick = { cellMenu = null; vm.unplace(it.id) }) { Text("Take off") }
                    TextButton(onClick = { cellMenu = null }) { Text("Close") }
                }
            },
        )
    }
    pickFor?.let { (row, col) ->
        PickDialog(
            title = "${Kind.ROW} ${row + 1}, place ${col + 1}",
            items = unplaced, vm = vm,
            onDismiss = { pickFor = null },
            onPick = { item -> pickFor = null; s?.let { vm.place(item.id, it.id, row, col) } },
        )
    }
    if (edit && s != null) ShelfDialog(s, onDismiss = { edit = false }) { name, rows, cols ->
        edit = false; vm.updateShelf(s.copy(name = name, rowCount = rows, colCount = cols))
    }
    if (confirmDelete && s != null) ConfirmDialog(
        title = "Delete ${s.name}?",
        text = "The ${onShelf.size} ${Kind.MANY} on it stay in your collection as \"not on a shelf\".",
        confirm = "Delete", onDismiss = { confirmDelete = false },
        onConfirm = { confirmDelete = false; vm.deleteShelf(s.id, onBack) },
    )
}

/** Choose an item that is not on a shelf yet, with a search box. */
@Composable
private fun PickDialog(title: String, items: List<Item>, vm: MainViewModel, onDismiss: () -> Unit, onPick: (Item) -> Unit) {
    var query by remember { mutableStateOf("") }
    val q = norm(query.trim())
    val shown = items.filter { q.isEmpty() || norm("${it.title} ${it.creator}").contains(q) }.take(100)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (items.isEmpty()) Text("Every ${Kind.ONE} already has a place.")
            else Column {
                OutlinedTextField(
                    query, { query = it }, singleLine = true, leadingIcon = { Icon(Icons.Filled.Search, null) },
                    placeholder = { Text("Search") }, modifier = Modifier.fillMaxWidth(),
                )
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    shown.forEach { i ->
                        ListItem(
                            modifier = Modifier.clickable { onPick(i) },
                            leadingContent = { CoverThumb(vm.repo.photoFile(i.photo), i.creator, 28.dp, 40.dp) },
                            headlineContent = { Text(i.label(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(i.byLine(), maxLines = 1) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun Header(text: String, width: Int) {
    Box(Modifier.size(width.dp, 24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
    }
}

/** One place on the shelf: a spine with a short label, or an empty outline. */
@Composable
private fun Cell(item: Item?, highlight: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(3.dp)
    val base = Modifier.padding(horizontal = 1.dp).size((Kind.CELL_W - 2).dp, Kind.CELL_H.dp)
    val mod = if (item != null) {
        base.background(colourFor(item.creator), shape).border(1.dp, Color(0x55000000), shape)
    } else {
        base.border(
            if (highlight) 2.dp else 1.dp,
            if (highlight) MaterialTheme.colorScheme.primary else Color(0x22000000), shape,
        )
    }
    Box(mod.clickable(onClick = onClick).padding(2.dp), contentAlignment = Alignment.Center) {
        if (item != null) {
            Text(
                Kind.spine(item), color = Color.White, fontSize = 9.sp, lineHeight = 10.sp,
                textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 4,
                overflow = TextOverflow.Clip,
            )
        }
    }
}
