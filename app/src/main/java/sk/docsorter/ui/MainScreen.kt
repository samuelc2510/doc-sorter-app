package sk.docsorter.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.docsorter.data.RulesOrigin
import sk.docsorter.domain.ClassificationStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<Proposal?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            vm.setRoot(uri)
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); vm.dismissMessage() }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Triedič dokumentov") }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Koreňový priečinok", style = MaterialTheme.typography.titleMedium)
                        Text(state.rootName ?: "Nevybraný")
                        Text(
                            "V ňom sa použije podpriečinok „Inbox“. Dokumenty ostávajú v tvojom zariadení.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(onClick = { picker.launch(null) }) { Text("Vybrať priečinok") }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Pravidlá z GitHubu", style = MaterialTheme.typography.titleMedium)
                        val r = state.rules
                        Text(
                            when {
                                state.rulesLoading -> "Sťahujem…"
                                r == null -> "Nenačítané"
                                else -> "Verzia ${r.version} · ${r.count} pravidiel · zdroj: ${originLabel(r.origin)}"
                            },
                        )
                        r?.warning?.let {
                            Text("GitHub nedostupný: $it", color = MaterialTheme.colorScheme.error)
                        }
                        OutlinedButton(onClick = vm::syncRules, enabled = !state.rulesLoading) {
                            Text("Synchronizovať")
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = vm::scan, enabled = !state.scanning) {
                        Text(if (state.scanning) "Spracúvam…" else "Skenovať Inbox")
                    }
                    if (state.proposals.any { it.status == ClassificationStatus.CLASSIFIED }) {
                        OutlinedButton(onClick = vm::confirmAllClassified) { Text("Potvrdiť zaradené") }
                    }
                }
            }
            items(state.proposals, key = { it.id }) { p ->
                ProposalCard(p, onConfirm = { vm.confirm(p.id) }, onSkip = { vm.skip(p.id) }, onEdit = { editing = p })
            }
        }
    }

    editing?.let { p ->
        var folder by remember(p.id) { mutableStateOf(p.folder) }
        var name by remember(p.id) { mutableStateOf(p.newName) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Upraviť zaradenie") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(folder, { folder = it }, label = { Text("Priečinok") }, singleLine = true)
                    OutlinedTextField(name, { name = it }, label = { Text("Názov súboru") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.edit(p.id, folder, name); editing = null }) { Text("Uložiť") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Zrušiť") } },
        )
    }
}

@Composable
private fun ProposalCard(p: Proposal, onConfirm: () -> Unit, onSkip: () -> Unit, onEdit: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(p.name, style = MaterialTheme.typography.titleSmall)
            if (p.status == ClassificationStatus.NEEDS_REVIEW) {
                Text("Na kontrolu: ${p.reason ?: ""}", color = MaterialTheme.colorScheme.error)
            }
            p.category?.let { Text("Kategória: $it") }
            Text("Návrh: ${p.folder}/${p.newName}", style = MaterialTheme.typography.bodySmall)
            if (p.keys.isNotEmpty()) {
                Text(
                    "Väzby: " + p.keys.joinToString { "${it.type.key} ${it.value}" },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (p.related.isNotEmpty()) {
                Text("Súvisí s: " + p.related.joinToString(), style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onSkip) { Text("Preskočiť") }
                TextButton(onClick = onEdit) { Text("Upraviť") }
                Button(onClick = onConfirm) { Text("Potvrdiť") }
            }
        }
    }
}

private fun originLabel(o: RulesOrigin) = when (o) {
    RulesOrigin.NETWORK -> "GitHub (nové)"
    RulesOrigin.CACHE_NOT_MODIFIED -> "GitHub (bez zmeny)"
    RulesOrigin.CACHE -> "lokálna cache"
    RulesOrigin.ASSETS -> "vstavané (offline)"
}
