package sk.docsorter.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import kotlinx.coroutines.delay
import sk.docsorter.data.DocEntry
import sk.docsorter.domain.FolderNames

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
    updateBadge: Boolean,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val files by vm.files.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var text by remember { mutableStateOf(files.query) }
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val rows = remember(files.children, files.expanded, files.loadingIds, files.rootId) { flattenTree(files) }
    var scrolledFor by remember { mutableStateOf<String?>(null) }
    val seen = remember { mutableSetOf<Any>() }

    LaunchedEffect(files.query) { if (files.query.isEmpty()) text = "" }
    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            delay(150)
            runCatching { focusRequester.requestFocus() }
            onFocusHandled()
        }
    }
    // po "Zobraziť v strome" doskroluj na vybranú položku
    val headerItems = 2 + (if (files.error != null) 1 else 0)
    LaunchedEffect(files.revealId, rows) {
        val id = files.revealId
        if (id != null && scrolledFor != id) {
            val idx = rows.indexOfFirst { it.key == id }
            if (idx >= 0) {
                scrolledFor = id
                listState.animateScrollToItem(idx + headerItems)
                vm.consumeReveal()
            }
        }
    }

    BackHandler(enabled = files.query.isNotEmpty()) { vm.clearSearch() }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { FilesHeader(updateBadge, onSettings) }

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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focusRequester),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("Hľadať v dokumentoch: názov, IČO, číslo zmluvy…") },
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
            item {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🌳 Strom priečinkov", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::collapseAll) { Text("Zbaliť všetko") }
                    IconButton(onClick = vm::loadFiles) { Icon(Icons.Filled.Refresh, contentDescription = "Obnoviť") }
                }
            }
            items(rows, key = { it.key }) { row ->
                AppearAnimated(row.key, seen) {
                val e = row.entry
                if (e == null) {
                    Text(
                        if (row.loading) "Načítavam…" else "Prázdny priečinok",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = (36 + row.depth * 16).dp, top = 2.dp, bottom = 2.dp),
                    )
                } else {
                    EntryCard(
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
            }
        } else {
            item {
                Text(
                    "Výsledky hľadania vo všetkých dokumentoch",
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
                val e = hit.entry
                EntryCard(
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
                item { Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp)) }
            }
        }
    }
}

@Composable
private fun FilesHeader(updateBadge: Boolean, onSettings: () -> Unit) {
    BrandHeaderBox {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AppLogo(Modifier.size(48.dp).floating(3.dp, 2600))
            Column(Modifier.weight(1f)) {
                Text("Moje dokumenty", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Rozbaľuj priečinky, otváraj a hľadaj dokumenty",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            SettingsButton(badge = updateBadge, onClick = onSettings)
        }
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

/** Karta priečinka/súboru. [expanded] != null znamená priečinok so šípkou ▸/▾. */
@Composable
private fun EntryCard(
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
    val (emoji, color) = when {
        e.isDirectory -> (if (expanded == true) "📂" else "📁") to Color(0xFFEF6C00)
        e.mime == "application/pdf" -> "📕" to Color(0xFFD32F2F)
        e.mime.startsWith("image/") -> "🖼️" to Color(0xFF00897B)
        else -> "📎" to Color(0xFF8D6E63)
    }
    val container = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    Card(
        Modifier
            .fillMaxWidth()
            .padding(start = (16 + depth * 16).dp, end = 16.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(1.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (expanded != null) {
                val angle by animateFloatAsState(if (expanded) 90f else 0f, label = "arrow")
                Text("▸", fontSize = 18.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(14.dp).rotate(angle))
            }
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) { Text(emoji, fontSize = 20.sp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (e.isDirectory) FolderNames.clean(e.name) else e.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = if (e.isDirectory) {
                    childCount?.let { "$it položiek" } ?: "Priečinok"
                } else {
                    listOfNotNull(
                        formatSize(e.size).ifEmpty { null },
                        if (e.modified > 0) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(e.modified)) else null,
                    ).joinToString(" · ")
                }
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (showPath && e.parentPath.isNotEmpty()) {
                    val shown = e.parentPath.split('/').joinToString(" › ") { FolderNames.clean(it) }
                    Text(
                        "📁 $shown  ·  zobraziť v strome",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (onPathClick != null) Modifier.clickable(onClick = onPathClick) else Modifier,
                    )
                }
                note?.let {
                    Text("🔎 $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!e.isDirectory) {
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
