package com.jagica.bookshelf.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.jagica.bookshelf.Kind
import java.text.DateFormat
import java.util.Date

@Composable
fun ItemDetailScreen(
    vm: MainViewModel, itemId: Long,
    onBack: () -> Unit, onEdit: () -> Unit, onPlace: (itemId: Long, shelfId: Long) -> Unit,
) {
    val item by remember(itemId) { vm.item(itemId) }.collectAsState(initial = null)
    val shelves by vm.shelves.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    var chooseShelf by remember { mutableStateOf(false) }
    val i = item

    ScreenScaffold(
        title = i?.label() ?: Kind.One,
        onBack = onBack,
        actions = {
            if (i != null) {
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Edit") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") }
            }
        },
    ) { pad ->
        if (i == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { Text("Not found.") }
            return@ScreenScaffold
        }
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val file = vm.repo.photoFile(i.photo)
                if (file != null) AsyncImage(
                    model = file, contentDescription = "Cover", contentScale = ContentScale.Fit,
                    modifier = Modifier.width(130.dp).height(180.dp).clip(RoundedCornerShape(8.dp)),
                ) else CoverThumb(null, i.creator, 130.dp, 180.dp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(i.label(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    if (i.creator.isNotBlank()) Text(i.creator, style = MaterialTheme.typography.titleMedium)
                    i.year?.let { Text("$it", style = MaterialTheme.typography.bodyLarge) }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Info(Kind.PUBLISHER, i.publisher)
                    Info("Genre", i.genre)
                    Info("Format", i.format)
                    Info(Kind.COUNT, i.count?.toString() ?: "")
                    Info(Kind.CODE, i.code)
                    Info("Price", i.price?.let { "%.2f €".format(it) } ?: "")
                    Info("Added", DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(i.createdAt)))
                    if (i.notes.isNotBlank()) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Text(i.notes, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Text("Place", style = MaterialTheme.typography.titleMedium)
            val shelf = shelves.firstOrNull { it.id == i.shelfId }
            if (shelf != null && i.slotRow != null && i.slotCol != null) {
                Text("${shelf.name}: ${Kind.ROW.lowercase()} ${i.slotRow + 1}, place ${i.slotCol + 1}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onPlace(i.id, shelf.id) }) { Text("Show / move") }
                    OutlinedButton(onClick = { chooseShelf = true }) { Text("Other ${Kind.SHELF.lowercase()}") }
                    OutlinedButton(onClick = { vm.unplace(i.id) }) { Text("Take off") }
                }
            } else {
                Text("Not on a ${Kind.SHELF.lowercase()}.")
                Button(onClick = { chooseShelf = true }) { Text("Put on a ${Kind.SHELF.lowercase()}") }
            }
        }
    }

    if (chooseShelf && i != null) AlertDialog(
        onDismissRequest = { chooseShelf = false },
        title = { Text("Choose a ${Kind.SHELF.lowercase()}") },
        text = {
            if (shelves.isEmpty()) Text("No ${Kind.SHELF.lowercase()} yet. Create one in the Shelves tab.")
            else Column(Modifier.verticalScroll(rememberScrollState())) {
                shelves.forEach { s ->
                    ListItem(
                        modifier = Modifier.clickable { chooseShelf = false; onPlace(i.id, s.id) },
                        leadingContent = { Icon(Icons.Filled.GridView, null) },
                        headlineContent = { Text(s.name) },
                        supportingContent = { Text("${s.rowCount} × ${s.colCount}") },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { chooseShelf = false }) { Text("Close") } },
    )
    if (confirmDelete && i != null) ConfirmDialog(
        title = "Delete this ${Kind.ONE}?", text = i.label(), confirm = "Delete",
        onDismiss = { confirmDelete = false },
        onConfirm = { confirmDelete = false; vm.delete(i, onBack) },
    )
}

@Composable
private fun Info(label: String, value: String) {
    if (value.isBlank()) return
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.width(96.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
