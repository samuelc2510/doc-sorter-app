package sk.docsorter.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import sk.docsorter.data.DocEntry

@Composable
fun FilesScreen(vm: MainViewModel, hasRoot: Boolean, onSetup: () -> Unit, modifier: Modifier = Modifier) {
    val files by vm.files.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var text by remember { mutableStateOf(files.query) }
    LaunchedEffect(files.query) { if (files.query.isEmpty()) text = "" }

    BackHandler(enabled = files.query.isNotEmpty() || files.crumbs.size > 1) { vm.back() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { FilesHeader() }

        if (!hasRoot) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FolderIllustration(Modifier.size(width = 240.dp, height = 150.dp))
                    Text("Najprv vyber cieľový priečinok", fontWeight = FontWeight.Bold)
                    Button(onClick = onSetup) { Text("Vybrať priečinok") }
                }
            }
            return@LazyColumn
        }

        item {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; vm.setQuery(it) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("Názov, IČO, číslo zmluvy, kategória…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (text.isNotEmpty()) {
                    {
                        IconButton(onClick = { text = ""; vm.clearSearch() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Zrušiť hľadanie")
                        }
                    }
                } else null,
            )
        }

        files.error?.let { err ->
            item { Text(err, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp)) }
        }

        if (files.query.isBlank()) {
            item { Breadcrumbs(files, vm::goToCrumb, vm::loadFiles) }
            if (files.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) }
            if (!files.loading && files.entries.isEmpty() && files.error == null) {
                item { Hint("📭", "Tento priečinok je prázdny") }
            }
            items(files.entries, key = { it.documentId }) { e ->
                EntryRow(
                    e, note = null, showPath = false,
                    onOpen = { if (e.isDirectory) vm.openFolder(e) else openFile(context, e) },
                    onShare = { shareFile(context, e) },
                )
            }
        } else {
            item {
                val where = files.crumbs.lastOrNull()?.name ?: ""
                Text(
                    "Hľadám v: $where",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            if (files.searching) item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) }
            if (!files.searching && files.results.isEmpty() && files.error == null) {
                item { Hint("🔍", "Nič som nenašiel") }
            }
            items(files.results, key = { it.entry.documentId }) { hit ->
                EntryRow(
                    hit.entry, note = hit.note, showPath = true,
                    onOpen = { if (hit.entry.isDirectory) vm.openFolder(hit.entry, fromSearch = true) else openFile(context, hit.entry) },
                    onShare = { shareFile(context, hit.entry) },
                )
            }
            files.searchNote?.let { note ->
                item { Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp)) }
            }
        }
    }
}

@Composable
private fun FilesHeader() {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1565C0), Color(0xFF00897B))))
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AppLogo(Modifier.size(48.dp))
            Column {
                Text("Moje súbory", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Prehliadaj priečinky a hľadaj dokumenty",
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun Breadcrumbs(files: FilesState, onCrumb: (Int) -> Unit, onRefresh: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            files.crumbs.forEachIndexed { i, c ->
                val last = i == files.crumbs.lastIndex
                Text(
                    (if (i == 0) "🏠 " else "") + c.name,
                    modifier = Modifier.clickable(enabled = !last) { onCrumb(i) }.padding(vertical = 8.dp),
                    color = if (last) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    fontWeight = if (last) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                )
                if (!last) Text("  ›  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Obnoviť") }
    }
}

@Composable
private fun Hint(emoji: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 40.sp)
        Spacer(Modifier.size(8.dp))
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EntryRow(e: DocEntry, note: String?, showPath: Boolean, onOpen: () -> Unit, onShare: () -> Unit) {
    val (emoji, color) = when {
        e.isDirectory -> "📁" to Color(0xFF1E88E5)
        e.mime == "application/pdf" -> "📕" to Color(0xFFD32F2F)
        e.mime.startsWith("image/") -> "🖼️" to Color(0xFF00897B)
        else -> "📎" to Color(0xFF607D8B)
    }
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(1.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) { Text(emoji, fontSize = 20.sp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(e.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val sub = if (e.isDirectory) "Priečinok" else listOfNotNull(
                    formatSize(e.size).ifEmpty { null },
                    if (e.modified > 0) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(e.modified)) else null,
                ).joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (showPath && e.parentPath.isNotEmpty()) {
                    Text("📁 ${e.parentPath}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                note?.let {
                    Text("🔎 $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (e.isDirectory) {
                Text("›", fontSize = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                IconButton(onClick = onShare) { Icon(Icons.Filled.Share, contentDescription = "Zdieľať") }
            }
        }
    }
}

private fun formatSize(b: Long): String = when {
    b <= 0 -> ""
    b < 1024 -> "$b B"
    b < 1024 * 1024 -> "${b / 1024} kB"
    else -> String.format(Locale.getDefault(), "%.1f MB", b / 1048576.0)
}

private fun openFile(context: Context, e: DocEntry) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(e.uri, e.mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(intent)
    } catch (ex: ActivityNotFoundException) {
        Toast.makeText(context, "Nemám aplikáciu na otvorenie tohto súboru", Toast.LENGTH_LONG).show()
    }
}

private fun shareFile(context: Context, e: DocEntry) {
    val send = Intent(Intent.ACTION_SEND)
        .setType(e.mime)
        .putExtra(Intent.EXTRA_STREAM, e.uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(send, "Zdieľať dokument"))
    } catch (ex: Exception) {
        Toast.makeText(context, "Súbor sa nepodarilo zdieľať", Toast.LENGTH_LONG).show()
    }
}
