package com.jagica.bookshelf.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jagica.bookshelf.Kind
import com.jagica.bookshelf.data.Item
import com.jagica.bookshelf.lookup.Codes
import com.jagica.bookshelf.scan.Scanner
import kotlinx.coroutines.launch

/** Text-only copy of an item, so every field can be edited freely. */
private data class Form(
    val title: String, val creator: String, val publisher: String, val year: String, val code: String,
    val genre: String, val format: String, val count: String, val price: String, val notes: String,
) {
    fun toItem(base: Item, photo: String?) = base.copy(
        title = title.trim(), creator = creator.trim(), publisher = publisher.trim(), year = year.toIntOrNull(),
        code = code.filter { it.isDigit() || it == 'X' }, genre = genre.trim(), format = format,
        count = count.toIntOrNull(), price = price.replace(',', '.').toDoubleOrNull(), notes = notes.trim(),
        photo = photo,
    )

    /** Fills in what an online lookup found; keeps the user's text where nothing was found. */
    fun merge(i: Item) = copy(
        title = i.title.ifBlank { title }, creator = i.creator.ifBlank { creator },
        publisher = i.publisher.ifBlank { publisher }, year = i.year?.toString() ?: year,
        genre = i.genre.ifBlank { genre }, format = i.format.ifBlank { format },
        count = i.count?.toString() ?: count,
    )

    companion object {
        fun of(i: Item) = Form(
            i.title, i.creator, i.publisher, i.year?.toString() ?: "", i.code, i.genre, i.format,
            i.count?.toString() ?: "",
            i.price?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "",
            i.notes,
        )
    }
}

@Composable
fun ItemEditScreen(vm: MainViewModel, itemId: Long, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    var base by remember { mutableStateOf<Item?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(itemId) {
        base = if (itemId == 0L) {
            val d = vm.takeDraft()
            note = d?.note
            d?.item ?: Item()
        } else vm.repo.dao.item(itemId) ?: Item()
    }
    val b = base
    if (b == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    ItemForm(vm, b, note, isNew = itemId == 0L, onBack = onBack, onSaved = onSaved)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemForm(
    vm: MainViewModel, base: Item, firstNote: String?, isNew: Boolean,
    onBack: () -> Unit, onSaved: (Long) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var f by remember(base) { mutableStateOf(Form.of(base)) }
    var photo by remember(base) { mutableStateOf(base.photo) }
    var note by remember { mutableStateOf(firstNote) }
    var looking by remember { mutableStateOf(false) }
    val canSave = f.title.isNotBlank() || f.creator.isNotBlank()
    val save = { if (canSave) vm.save(f.toItem(base, photo), onSaved) }
    val codeOk = Codes.normalise(f.code) != null

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { Scanner.save(Scanner.load(context, uri), vm.repo.coversDir) }
                .onSuccess { photo = it }
                .onFailure { note = "Could not read this image." }
        }
    }

    ScreenScaffold(
        title = if (isNew) "New ${Kind.ONE}" else "Edit ${Kind.ONE}",
        onBack = onBack,
        actions = { IconButton(onClick = { save() }, enabled = canSave) { Icon(Icons.Filled.Check, "Save") } },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                val file = vm.repo.photoFile(photo)
                if (file != null) {
                    AsyncImage(
                        model = file, contentDescription = "Cover", contentScale = ContentScale.Crop,
                        modifier = Modifier.size(96.dp, 132.dp).clip(RoundedCornerShape(8.dp)),
                    )
                } else {
                    CoverThumb(null, f.creator, 96.dp, 132.dp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text(if (file == null) "Add a cover photo" else "Change photo") }
                    if (file != null) OutlinedButton(onClick = { photo = null }) { Text("Remove photo") }
                }
            }
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(Kind.CODE, f.code, number = true, modifier = Modifier.weight(1f)) {
                    f = f.copy(code = it.uppercase().filter { c -> c.isDigit() || c == 'X' || c == '-' }.take(17))
                }
                if (looking) CircularProgressIndicator(Modifier.size(32.dp))
                else IconButton(
                    enabled = codeOk,
                    onClick = {
                        val code = Codes.normalise(f.code) ?: return@IconButton
                        looking = true
                        vm.lookup(code) { d ->
                            looking = false
                            note = d.note
                            if (d.found) {
                                f = f.merge(d.item).copy(code = code)
                                if (photo == null) photo = d.item.photo
                            }
                        }
                    },
                ) { Icon(Icons.Filled.CloudDownload, "Look up online") }
            }
            if (f.code.isNotBlank() && !codeOk) Text(
                "This ${Kind.CODE} looks wrong (check digit).", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            Field("Title", f.title) { f = f.copy(title = it) }
            Field(Kind.CREATOR, f.creator) { f = f.copy(creator = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("Year", f.year, number = true, modifier = Modifier.weight(1f)) {
                    f = f.copy(year = it.filter(Char::isDigit).take(4))
                }
                Field(Kind.COUNT, f.count, number = true, modifier = Modifier.weight(1f)) {
                    f = f.copy(count = it.filter(Char::isDigit).take(5))
                }
            }
            Field(Kind.PUBLISHER, f.publisher) { f = f.copy(publisher = it) }
            Field("Genre", f.genre) { f = f.copy(genre = it) }
            Text("Format", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kind.FORMATS.forEach { fm ->
                    FilterChip(
                        selected = f.format == fm, onClick = { f = f.copy(format = if (f.format == fm) "" else fm) },
                        label = { Text(fm) },
                    )
                }
            }
            Field("Price €", f.price, number = true) {
                f = f.copy(price = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(8))
            }
            Field("Notes", f.notes, singleLine = false) { f = f.copy(notes = it) }
            Button(onClick = { save() }, enabled = canSave, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Save")
            }
        }
    }
}

@Composable
private fun Field(
    label: String, value: String, number: Boolean = false, singleLine: Boolean = true,
    modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = singleLine, minLines = if (singleLine) 1 else 3,
        keyboardOptions = if (number) numberKeyboard else KeyboardOptions.Default,
        modifier = modifier,
    )
}
