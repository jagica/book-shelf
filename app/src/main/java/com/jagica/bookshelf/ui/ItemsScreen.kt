package com.jagica.bookshelf.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jagica.bookshelf.Kind
import com.jagica.bookshelf.data.Item

private val sorts = listOf(Kind.CREATOR, "Title", "Year", "Recently added")

@Composable
fun ItemsScreen(vm: MainViewModel, openItem: (Long) -> Unit, addItem: () -> Unit, scan: () -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var format by rememberSaveable { mutableStateOf<String?>(null) }
    var unplacedOnly by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableIntStateOf(0) }

    val q = norm(query.trim())
    val shown = items.filter { i ->
        (format == null || i.format == format) &&
            (!unplacedOnly || i.shelfId == null) &&
            (q.isEmpty() || norm(
                listOf(i.title, i.creator, i.publisher, i.genre, i.code, i.notes, i.year?.toString() ?: "")
                    .joinToString(" ")
            ).contains(q))
    }.let { list ->
        when (sort) {
            1 -> list.sortedBy { norm(it.title) }
            2 -> list.sortedWith(compareBy<Item> { it.year ?: Int.MAX_VALUE }.thenBy { norm(it.title) })
            3 -> list.sortedByDescending { it.createdAt }
            else -> list // creator order from the database
        }
    }

    ScreenScaffold(
        title = "My ${Kind.MANY} · ${items.size}",
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SmallFloatingActionButton(onClick = addItem) { Icon(Icons.Filled.Add, "Add by hand") }
                FloatingActionButton(onClick = scan) { Icon(Icons.Filled.QrCodeScanner, "Scan") }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text(Kind.SEARCH_HINT) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    AssistChip(
                        onClick = { sort = (sort + 1) % sorts.size },
                        label = { Text(sorts[sort]) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, null) },
                    )
                }
                item { FilterChip(unplacedOnly, { unplacedOnly = !unplacedOnly }, { Text("Not on a shelf") }) }
                items(Kind.FORMATS) { f ->
                    FilterChip(selected = format == f, onClick = { format = if (format == f) null else f }, label = { Text(f) })
                }
            }
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (items.isEmpty()) "No ${Kind.MANY} yet.\nTap the scan button to read a barcode, or + to add one by hand."
                        else "Nothing matches.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                    items(shown, key = { it.id }) { i ->
                        ListItem(
                            modifier = Modifier.clickable { openItem(i.id) },
                            leadingContent = { CoverThumb(vm.repo.photoFile(i.photo), i.creator) },
                            headlineContent = {
                                Text(i.label(), fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            },
                            supportingContent = {
                                val extra = listOf(i.format, if (i.shelfId == null) "not on a shelf" else "")
                                    .filter { it.isNotBlank() }.joinToString(" · ")
                                Text(listOf(i.byLine(), extra).filter { it.isNotBlank() }.joinToString("  —  "))
                            },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
