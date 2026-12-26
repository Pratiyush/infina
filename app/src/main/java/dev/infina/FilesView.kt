package dev.infina

import android.net.Uri
import android.provider.OpenableColumns
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Only the home folder. Import and export go through Android's own file picker, one file at a time. */
@Composable
internal fun FilesView(activity: MainActivity, app: InfinaApp, ask: (Confirm) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var folder by rememberSaveable { mutableStateOf("") }
    var hidden by rememberSaveable { mutableStateOf(false) }
    var selected by remember(folder) { mutableStateOf<Entry?>(null) }
    var message by remember(folder) { mutableStateOf("") }
    var version by remember { mutableIntStateOf(0) }
    var entries by remember { mutableStateOf<List<Entry>>(emptyList()) }
    val path = { name: String -> if (folder.isEmpty()) name else "$folder/$name" }
    /** Runs file work off the main thread, then refreshes and shows the result or the reason it failed. */
    val work = { job: () -> String ->
        scope.launch {
            message = withContext(Dispatchers.IO) { try { job() } catch (e: IOException) { e.message ?: e.javaClass.simpleName } catch (e: SecurityException) { e.message ?: "Not allowed" } }
            selected = null
            version++
        }
        Unit
    }
    LaunchedEffect(folder, hidden, version) {
        entries = withContext(Dispatchers.IO) { try { app.files.list(folder, hidden) } catch (e: IOException) { message = e.message.orEmpty(); emptyList() } }
    }
    val imported = stringResource(R.string.done_import)
    val exported = stringResource(R.string.done_export)
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) work {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "file"
            val data = context.contentResolver.openInputStream(uri) ?: throw IOException("This file cannot be read")
            imported.format(data.use { app.files.import(folder, name, it) })
        }
    }
    var exporting by rememberSaveable { mutableStateOf("") }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) work {
            val out = context.contentResolver.openOutputStream(uri) ?: throw IOException("Cannot write there")
            out.use { o -> app.files.resolve(exporting).inputStream().use { it.copyTo(o) } }
            exported.format(exporting.substringAfterLast('/'))
        }
    }
    BackHandler(folder.isNotEmpty()) { folder = folder.substringBeforeLast('/', "") }

    Column(Modifier.fillMaxSize()) {
        Label(if (folder.isEmpty()) stringResource(R.string.home) else "~/$folder", Palette.accent, 15, Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp), lines = 2)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), Arrangement.spacedBy(8.dp)) {
            TextButton(stringResource(R.string.terminal_here)) {
                app.ui.panel = null
                app.sessions.open(listOf("/bin/bash", "-c", "cd -- \"\$1\" && exec bash -l", "infina", "/root/$folder"), folder.substringAfterLast('/').ifEmpty { "bash" })
            }
            TextButton(stringResource(R.string.import_file)) { importer.launch(arrayOf("*/*")) }
            TextButton(stringResource(if (hidden) R.string.hidden_hide else R.string.hidden_show), Palette.dim) { hidden = !hidden }
        }
        if (message.isNotEmpty()) Note(message, Palette.warning, 13, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), lines = 3)
        if (entries.isEmpty()) Label(stringResource(R.string.empty_folder), Palette.dim, modifier = Modifier.padding(16.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(entries, key = { it.name }) { e ->
                val title = stringResource(R.string.delete_title, e.name)
                val detail = stringResource(if (e.isFolder) R.string.delete_folder else R.string.delete_file)
                val delete = stringResource(R.string.delete)
                val askDelete = { ask(Confirm(title, detail, "", delete, true) { work { app.files.delete(path(e.name)); "" } }) }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { selected = if (selected?.name == e.name) null else e }.padding(horizontal = 20.dp, vertical = 4.dp),
                    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
                ) {
                    Glyph(if (e.isFolder) Icon.Folder else Icon.Files, if (e.isFolder) Palette.accent else Palette.dim)
                    Label(e.name, Palette.text, 15, Modifier.weight(1f))
                    Label(if (e.isLink) stringResource(R.string.link) else if (e.isFolder) "" else Formatter.formatShortFileSize(context, e.bytes), Palette.dim, 12)
                }
                if (selected?.name == e.name) Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 20.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
                    if (e.isFolder) TextButton(stringResource(R.string.open)) { folder = path(e.name) }
                    else if (!e.isLink) {
                        TextButton(stringResource(R.string.open)) {
                            app.ui.panel = null
                            app.sessions.open(listOf("/bin/bash", "-lc", "f=\$1; e=\${EDITOR:-\$(command -v nvim || command -v less || echo more)}; exec \$e -- \"\$f\"", "infina", "/root/${path(e.name)}"), e.name.take(20))
                        }
                        TextButton(stringResource(R.string.export)) { exporting = path(e.name); exporter.launch(e.name) }
                    }
                    TextButton(delete, Palette.danger, askDelete)
                }
            }
        }
    }
}
