package com.jagica.bookshelf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jagica.bookshelf.Kind
import java.io.File
import java.text.Normalizer

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Kind.primary,
            onPrimary = Color.White,
            primaryContainer = Kind.primaryLight,
            secondary = Color(0xFF6E5B3E),
            secondaryContainer = Color(0xFFF3E3C7),
            background = Color(0xFFFCFAF6),
            surface = Color(0xFFFCFAF6),
        ),
        content = content,
    )
}

/** Screen with a top bar. Insets: the top bar handles the status bar, the outer scaffold the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = actions,
            )
        },
        floatingActionButton = floatingActionButton,
        content = content,
    )
}

/** Small cover picture, or a coloured block with the app icon when there is none. */
@Composable
fun CoverThumb(file: File?, seed: String, width: Dp = 40.dp, height: Dp = 56.dp) {
    val shape = RoundedCornerShape(4.dp)
    if (file != null) {
        AsyncImage(
            model = file, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(width, height).clip(shape),
        )
    } else {
        Box(
            Modifier.size(width, height).background(colourFor(seed), shape),
            contentAlignment = Alignment.Center,
        ) { Icon(Kind.icon, null, tint = Color.White.copy(alpha = 0.85f)) }
    }
}

private val palette = listOf(
    0xFF8E3B46, 0xFF3E6A8A, 0xFF5B7F3A, 0xFFB07A2A, 0xFF6B4C8A, 0xFF2F7F78,
    0xFF9A5B3C, 0xFF46567A, 0xFF7E7A2E, 0xFF8A3F72, 0xFF3D7A4F, 0xFF5E5E5E,
).map { Color(it) }

/** Stable colour for a name, so items by the same author / artist look alike. */
fun colourFor(seed: String): Color = palette[Math.floorMod(norm(seed).hashCode(), palette.size)]

/** Lower case, no accents: for search. */
fun norm(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("""\p{Mn}+"""), "").lowercase()

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
