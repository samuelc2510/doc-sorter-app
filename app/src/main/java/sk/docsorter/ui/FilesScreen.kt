package sk.docsorter.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import sk.docsorter.data.DocEntry
import sk.docsorter.domain.FolderNames

private const val INDENT_DP = 18

/** Jeden riadok stromu: priečinok/súbor, alebo zástupný riadok ("Načítavam…", "Prázdny priečinok"). */
private data class TreeRow(val key: String, val entry: DocEntry?, val depth: Int, val loading: Boolean = false)

private fun flattenTree(f: FilesState): List<TreeRow> {
    val root = f.rootId ?: return emptyList()
    val out = mutableListOf<TreeRow>()
    fun walk(parentId: String, depth: Int) {
        val kids = f.children[parentId]
        if (kids == null) {
            if (parentId in f.loadingIds) out += TreeRow("load-$parentId", null, depth, loading = true)
            return
        }
        if (kids.isEmpty()) {
            out += TreeRow("empty-$parentId", null, depth)
            return
        }
        for (e in kids) {
            out += TreeRow(e.documentId, e, depth)
            if (e.isDirectory && e.documentId in f.expanded) walk(e.documentId, depth + 1)
        }
    }
    walk(root, 0)
    return out
}

@Composable
fun FilesScreen(
    vm: MainViewModel,
    hasRoot: Boolean,
    onSetup: () -> Unit,
    focusSearch: Boolean,
    onFocusHandled: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val files by vm.files.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var text by remember { mutableStateOf(files.query) }
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val rows = remember(files.children, files.expanded, files.loadingIds, files.rootId) { flattenTree(files) }
    var scrolledFor by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(files.query) { if (files.query.isEmpty()) text = "" }
    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            delay(150)
            runCatching { focusRequester.requestFocus() }
            onFocusHandled()
        }
    }
    // Položky pred riadkami stromu: pole hľadania, prípadná chyba a nadpis stromu.
    val itemsBeforeRows = 2 + (if (files.error != null) 1 else 0)
    LaunchedEffect(files.revealId, rows) {
        val id = files.revealId
        if (id != null && scrolledFor != id) {
            val idx = rows.indexOfFirst { it.key == id }
            if (idx >= 0) {
                scrolledFor = id
                listState.animateScrollToItem(idx + itemsBeforeRows)
                vm.consumeReveal()
            }
        }
    }

    BackHandler(enabled = files.query.isNotEmpty()) { vm.clearSearch() }

    if (!hasRoot) {
        Column(
            modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Najprv vyber cieľový priečinok", style = MaterialTheme.typography.titleMedium)
            Text(
                "V záložke Súbory uvidíš všetko, čo sa do neho uložilo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onSetup, shape = RoundedCornerShape(10.dp)) { Text("Vybrať priečinok") }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
    ) {
        item(key = "search") {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; vm.setQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                    .focusRequester(focusRequester),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                placeholder = { Text("Názov, IČO, číslo zmluvy…") },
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
            item(key = "error") {
                Text(
                    err,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }

        if (files.query.isBlank()) {
            item(key = "tree-head") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "STROM PRIEČINKOV",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = vm::collapseAll) { Text("Zbaliť všetko") }
                    IconButton(onClick = vm::loadFiles) { Icon(Icons.Filled.Refresh, contentDescription = "Obnoviť") }
                }
            }
            items(rows, key = { it.key }) { row ->
                val e = row.entry
                if (e == null) {
                    Text(
                        if (row.loading) "Načítavam…" else "Prázdny priečinok",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = (48 + row.depth * INDENT_DP).dp, top = 6.dp, bottom = 6.dp),
                    )
                } else {
                    EntryRow(
                        e = e,
                        depth = row.depth,
                        expanded = if (e.isDirectory) e.documentId in files.expanded else null,
                        childCount = files.children[e.documentId]?.size,
                        note = null,
                        showPath = false,
                        highlighted = e.documentId == files.highlightId,
                        onClick = { if (e.isDirectory) vm.toggleFolder(e) else openFile(context, e) },
                        onShare = { shareFile(context, e) },
                        onPathClick = null,
                    )
                }
            }
        } else {
            item(key = "results-head") {
                Text(
                    "VÝSLEDKY V CELOM ÚLOŽISKU",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (files.searching) {
                item(key = "searching") { LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) }
            }
            if (!files.searching && files.results.isEmpty() && files.error == null) {
                item(key = "nothing") {
                    Text(
                        "Nič som nenašiel.",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                }
            }
            items(files.results, key = { it.entry.documentId }) { hit ->
                val e = hit.entry
                EntryRow(
                    e = e,
                    depth = 0,
                    expanded = null,
                    childCount = null,
                    note = hit.note,
                    showPath = true,
                    highlighted = false,
                    onClick = { if (e.isDirectory) vm.reveal(e) else openFile(context, e) },
                    onShare = { shareFile(context, e) },
                    onPathClick = { vm.reveal(e) },
                )
            }
            files.searchNote?.let { note ->
                item(key = "search-note") {
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** Riadok priečinka/súboru. [expanded] != null znamená priečinok so šípkou rozbalenia. */
@Composable
private fun EntryRow(
    e: DocEntry,
    depth: Int,
    expanded: Boolean?,
    childCount: Int?,
    note: String?,
    showPath: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onPathClick: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val startPad = (16 + depth * INDENT_DP).dp
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (highlighted) scheme.primaryContainer else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(start = startPad, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (expanded != null) ChevronGlyph(expanded, scheme.onSurfaceVariant) else Spacer(Modifier.width(16.dp))
            if (e.isDirectory) FolderGlyph(scheme.primary, open = expanded == true) else PageGlyph(scheme.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (e.isDirectory) FolderNames.clean(e.name) else e.name,
                    style = if (e.isDirectory) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = if (e.isDirectory) {
                    childCount?.let { "$it ${itemsWord(it)}" } ?: ""
                } else {
                    listOfNotNull(
                        kindLabel(e.mime),
                        formatSize(e.size).ifEmpty { null },
                        if (e.modified > 0) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(e.modified)) else null,
                    ).joinToString(" · ")
                }
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                if (showPath && e.parentPath.isNotEmpty()) {
                    val shown = e.parentPath.split('/').joinToString(" › ") { FolderNames.clean(it) }
                    Text(
                        shown,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (onPathClick != null) Modifier.clickable(onClick = onPathClick) else Modifier,
                    )
                }
                note?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            if (!e.isDirectory) {
                IconButton(onClick = onShare) { Icon(Icons.Filled.Share, contentDescription = "Zdieľať") }
            }
        }
        HorizontalDivider(Modifier.padding(start = startPad), color = scheme.outlineVariant.copy(alpha = 0.6f))
    }
}

private fun itemsWord(n: Int) = when {
    n == 1 -> "položka"
    n in 2..4 -> "položky"
    else -> "položiek"
}

private fun kindLabel(mime: String): String? = when {
    mime == "application/pdf" -> "PDF"
    mime.startsWith("image/") -> "Obrázok"
    else -> null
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
