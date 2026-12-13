package com.jagica.bookshelf.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jagica.bookshelf.Kind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(vm: MainViewModel) {
    val items by vm.items.collectAsStateWithLifecycle()
    val shelves by vm.shelves.collectAsStateWithLifecycle()
    var result by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) { busy = true; vm.exportBackup(uri) { result = it; busy = false } }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        restoreUri = uri
    }

    ScreenScaffold(title = "Backup") { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "${items.size} ${Kind.MANY} · ${shelves.size} ${Kind.SHELF.lowercase()}s",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Your data lives only on this phone. Make a backup regularly. " +
                    "In the file picker, choose kDrive, Google Drive or your NAS to keep a copy off the phone.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                enabled = !busy, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val day = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                    exportLauncher.launch("${Kind.FILE_PREFIX}-backup-$day.zip")
                },
            ) { Text("Save a backup (.zip)") }
            OutlinedButton(
                enabled = !busy, modifier = Modifier.fillMaxWidth(),
                onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
            ) { Text("Restore from a backup…") }
            result?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            Text(
                "A backup contains all ${Kind.MANY}, ${Kind.SHELF.lowercase()}s, places and cover photos.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    restoreUri?.let { uri ->
        ConfirmDialog(
            title = "Restore this backup?",
            text = "Everything in the app is replaced by the content of the backup.",
            confirm = "Restore", onDismiss = { restoreUri = null },
            onConfirm = {
                restoreUri = null; busy = true
                vm.importBackup(uri) { result = it; busy = false }
            },
        )
    }
}
