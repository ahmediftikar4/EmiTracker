package com.emitracker.ui.about

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.emitracker.domain.Backup
import com.emitracker.domain.BackupException
import com.emitracker.domain.Dates
import com.emitracker.domain.ImportResult
import com.emitracker.ui.components.plural
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Largest file Import will read; a real backup is a few hundred KB at most. */
private const val MAX_BACKUP_BYTES = 10L * 1024 * 1024

/**
 * Export everything to a JSON file the user picks, or import one back. Import replaces loans and
 * people with the same id or name, adds the rest, and asks first.
 */
@Composable
fun BackupCard(
    today: LocalDate,
    exportBackup: () -> String?,
    previewImport: (String) -> Result<Pair<Backup, ImportResult>>,
    applyImport: (Backup, onDone: (ImportResult) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Pair<Backup, ImportResult>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = exportBackup()
        if (text == null) {
            error = "Still loading, try again in a moment."
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
                }
            }
            if (saved.isSuccess) {
                Toast.makeText(context, "Backup saved", Toast.LENGTH_SHORT).show()
            } else {
                error = "Couldn't save the backup there. Try another place."
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)!!.use { input ->
                        // Read at most one byte past the limit, so a huge file is refused, not loaded.
                        val bytes = input.buffered().let { buffered ->
                            val out = java.io.ByteArrayOutputStream()
                            val chunk = ByteArray(64 * 1024)
                            while (out.size() <= MAX_BACKUP_BYTES) {
                                val n = buffered.read(chunk)
                                if (n < 0) break
                                out.write(chunk, 0, n)
                            }
                            out.toByteArray()
                        }
                        check(bytes.size <= MAX_BACKUP_BYTES) { "too big" }
                        String(bytes)
                    }
                }
            }
            val preview = text.mapCatching { previewImport(it).getOrThrow() }
            preview
                .onSuccess { pending = it }
                .onFailure { e ->
                    // Our own messages are written for the user; anything else (I/O) gets a plain one.
                    error = when {
                        e is BackupException -> e.message
                        e.message?.startsWith("Still") == true -> e.message
                        else -> null
                    } ?: "This file couldn't be read."
                }
        }
    }

    Card(
        modifier = modifier.widthIn(max = 480.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("Backup", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Text(
                "Save all loans and people to a file, for example in Drive or Downloads, or bring them " +
                    "back from one. Importing replaces loans and people with the same name, adds the " +
                    "rest, and keeps everything else.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { exportLauncher.launch("emi-tracker-backup-$today.json") }) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export data")
                }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import data")
                }
            }
        }
    }

    pending?.let { (backup, result) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            icon = { Icon(Icons.Default.Refresh, contentDescription = null) },
            title = { Text("Import this backup?") },
            text = { Text(importSummary(backup, result)) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    applyImport(backup) { done ->
                        Toast.makeText(context, "Imported: ${changes(done)}", Toast.LENGTH_LONG).show()
                    }
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
        )
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            icon = { Icon(Icons.Default.Warning, contentDescription = null) },
            title = { Text("Backup") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
}

private fun importSummary(backup: Backup, result: ImportResult): String = buildString {
    val made = backup.exportedAt.takeIf { it > 0 }?.let {
        Dates.day(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate())
    }
    append("This file")
    if (made != null) append(" from $made")
    append(" has ${plural(backup.loans.size, "loan")} and ${people(backup.people.size)}.")
    append("\n\n${changes(result)}.")
    if (result.loansReplaced + result.peopleReplaced > 0) {
        append("\n\nReplaced ones are matched by name (or ID) and take the backup's details, ")
        append("including paid EMIs and other dues.")
    }
    append(" Everything else in the app stays as it is.")
}

/** "2 loans replaced, 1 added · 1 person added". */
private fun changes(result: ImportResult): String {
    fun part(count: (Int) -> String, replaced: Int, added: Int) = buildList {
        if (replaced > 0) add("${count(replaced)} replaced")
        if (added > 0) add(if (replaced > 0) "$added added" else "${count(added)} added")
    }.joinToString(", ")
    return listOf(
        part({ plural(it, "loan") }, result.loansReplaced, result.loansAdded),
        part(::people, result.peopleReplaced, result.peopleAdded),
    ).filter { it.isNotEmpty() }.joinToString(" · ").ifEmpty { "Nothing to import" }
}

private fun people(count: Int) = if (count == 1) "1 person" else "$count people"
