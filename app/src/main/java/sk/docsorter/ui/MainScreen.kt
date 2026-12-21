package sk.docsorter.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.docsorter.data.RulesOrigin
import sk.docsorter.data.UpdateInfo
import sk.docsorter.data.Updater
import sk.docsorter.domain.ClassificationStatus
import sk.docsorter.domain.Person
import sk.docsorter.domain.PersonPlacement

@Composable
fun MainScreen(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (state.showWelcome) WelcomeScreen(onStart = vm::finishWelcome) else MainContent(vm, state)
}

@Composable
private fun MainContent(vm: MainViewModel, state: UiState) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<Proposal?>(null) }
    var showPeopleDialog by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var focusSearch by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            vm.setRoot(uri)
        }
    }
    val docPicker = rememberLauncherForActivityResult(PickDocuments()) { uris -> vm.addDocuments(uris) }
    val pickDocs: () -> Unit = { docPicker.launch(arrayOf("application/pdf", "image/*")) }
    val pickFolder: () -> Unit = { folderPicker.launch(null) }

    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); vm.dismissMessage() }
    }

    LaunchedEffect(tab, state.rootName) { if (tab == 1) vm.loadFiles() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Text("📥", fontSize = 22.sp) }, label = { Text("Dokumenty") },
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Text("🗂️", fontSize = 22.sp) }, label = { Text("Súbory") },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
    ) { pad ->
        if (tab == 1) {
            FilesScreen(
                vm,
                hasRoot = state.rootName != null,
                onSetup = { tab = 0 },
                focusSearch = focusSearch,
                onFocusHandled = { focusSearch = false },
                modifier = Modifier.padding(pad),
            )
        } else LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { Header(state, onSyncRules = vm::syncRules, onPickFolder = pickFolder) }
            state.update?.let { info ->
                item {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        UpdateBanner(info, state.updateMessage, onInstall = vm::installUpdate)
                    }
                }
            }
            if (state.rootName != null) {
                item {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        SearchEntry(onClick = { tab = 1; focusSearch = true })
                    }
                }
            }
            item {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    if (state.rootName == null) SetupCard(pickFolder) else AddCard(state.processing, pickDocs)
                }
            }
            if (state.rootName != null && state.proposals.isEmpty() && state.processing == 0) {
                item { EmptyState() }
            }
            if (state.proposals.count { it.status == ClassificationStatus.CLASSIFIED } >= 2) {
                item {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        OutlinedButton(onClick = vm::confirmAllClassified, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Uložiť všetky pripravené")
                        }
                    }
                }
            }
            items(state.proposals, key = { it.id }) { p ->
                Box(Modifier.padding(horizontal = 16.dp)) {
                    ProposalCard(p, onConfirm = { vm.confirm(p.id) }, onSkip = { vm.skip(p.id) }, onEdit = { editing = p })
                }
            }
            item {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    SettingsCard(
                        state, vm::setDeleteOriginal, vm::syncRules, pickFolder, vm::openWelcome,
                        onCheckUpdate = { vm.checkUpdate() },
                        onOpenGithub = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.REPO_URL))) }
                        },
                        onInstallUpdate = vm::installUpdate,
                    )
                }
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
private fun Header(state: UiState, onSyncRules: () -> Unit, onPickFolder: () -> Unit) {
    Box(
        Modifier
            .brandHeader()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AppLogo(Modifier.size(56.dp))
                Column {
                    Text("Triedič dokumentov", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Súbory ostávajú len v tvojom telefóne",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeaderChip("📁 " + (state.rootName ?: "Vybrať priečinok"), onPickFolder, Modifier.weight(1f, fill = false))
                val rules = state.rules
                val label = when {
                    state.rulesLoading -> "Sťahujem pravidlá…"
                    rules == null -> "Pravidlá: nenačítané"
                    else -> "Pravidlá ${rules.version}"
                }
                HeaderChip(label, onSyncRules, showRefresh = true)
            }
        }
    }
}

@Composable
private fun HeaderChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, showRefresh: Boolean = false) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.18f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (showRefresh) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.Refresh, contentDescription = "Synchronizovať", tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun cardColors() = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)

@Composable
private fun SetupCard(onPickFolder: () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = cardColors(),
        elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FolderIllustration(Modifier.size(width = 240.dp, height = 150.dp))
            Text("Kam majú dokumenty ukladať?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Vyber priečinok (napr. Dokumenty/Doklady). Podpriečinky podľa kategórií vytvorím sám.",
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onPickFolder, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                Text("Vybrať cieľový priečinok", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AddCard(processing: Int, onPick: () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = cardColors(),
        elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .shadow(6.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(BrandGradient)
                    .clickable(onClick = onPick)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(10.dp))
                Text("Pridať dokument", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                "Vyber PDF alebo fotku dokumentu. Dokument môžeš aj zdieľať z inej aplikácie priamo do Triediča.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (processing > 0) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Čítam text z dokumentov ($processing)…", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FolderIllustration(Modifier.size(width = 240.dp, height = 150.dp))
        Text("Zatiaľ tu nič nečaká", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Pridaj dokument a ja navrhnem, kam patrí, ako ho pomenovať a s čím súvisí.",
            textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusPill(status: ClassificationStatus) {
    val ok = status == ClassificationStatus.CLASSIFIED
    val color = if (ok) Color(0xFF2E7D32) else Color(0xFFB45309)
    Box(Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(if (ok) "Pripravené" else "Skontrolovať", color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProposalCard(p: Proposal, onConfirm: () -> Unit, onSkip: () -> Unit, onEdit: () -> Unit) {
    val style = categoryStyle(p.category)
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = cardColors(),
        elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(style.color.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) { Text(style.emoji, fontSize = 22.sp) }
                Column(Modifier.weight(1f)) {
                    Text(p.category ?: "Nezaradené", style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(p.name, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(p.status)
            }
            if (p.status == ClassificationStatus.NEEDS_REVIEW && p.reason != null) {
                Text("⚠️ ${p.reason}", color = Color(0xFFB45309), style = MaterialTheme.typography.bodySmall)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("Uložím do", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("📁 ${p.folder}", style = MaterialTheme.typography.bodyMedium)
                Text("📄 ${p.newName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            if (p.keys.isNotEmpty()) {
                Text("🔗 " + p.keys.joinToString(" · ") { "${it.type.key} ${it.value}" },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (p.related.isNotEmpty()) {
                Text("🗂️ Súvisí s: " + p.related.joinToString(),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onSkip) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp)); Text("Zahodiť")
                }
                TextButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp)); Text("Upraviť")
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = onConfirm, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp)); Text("Uložiť")
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    state: UiState,
    onDeleteOriginal: (Boolean) -> Unit,
    onSync: () -> Unit,
    onPickFolder: () -> Unit,
    onHelp: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenGithub: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = cardColors(),
        elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Nastavenia a pravidlá", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Po uložení zmazať originál", Modifier.weight(1f))
                Switch(checked = state.deleteOriginal, onCheckedChange = onDeleteOriginal)
            }
            val r = state.rules
            Text(
                when {
                    state.rulesLoading -> "Pravidlá: sťahujem z GitHubu…"
                    r == null -> "Pravidlá: nenačítané"
                    else -> "Pravidlá: verzia ${r.version} · ${r.count} pravidiel · ${originLabel(r.origin)}"
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            r?.warning?.let { Text("GitHub nedostupný: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSync, enabled = !state.rulesLoading) { Text("Synchronizovať") }
                OutlinedButton(onClick = onPickFolder) { Text("Zmeniť priečinok") }
            }
            TextButton(onClick = onHelp) { Text("❓ Ako aplikácia funguje") }

            Text("Aktualizácia aplikácie", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                "Nainštalovaná verzia: ${state.appVersion}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.updateMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCheckUpdate, enabled = !state.checkingUpdate) {
                    Text(if (state.checkingUpdate) "Kontrolujem…" else "Skontrolovať")
                }
                OutlinedButton(onClick = onOpenGithub) { Text("GitHub") }
            }
            if (state.update != null) {
                Button(onClick = onInstallUpdate, modifier = Modifier.fillMaxWidth()) {
                    Text("Aktualizovať na ${state.update.version}")
                }
            }
        }
    }
}

private fun originLabel(o: RulesOrigin) = when (o) {
    RulesOrigin.NETWORK -> "z GitHubu (nové)"
    RulesOrigin.CACHE_NOT_MODIFIED -> "z GitHubu (bez zmeny)"
    RulesOrigin.CACHE -> "lokálna cache"
    RulesOrigin.ASSETS -> "vstavané (offline)"
}

@Composable
private fun SearchEntry(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("🔍", fontSize = 20.sp)
        Text(
            "Hľadať v uložených dokumentoch…",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun UpdateBanner(info: UpdateInfo, status: String?, onInstall: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🚀 Dostupná nová verzia ${info.version}", fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            if (info.notes.isNotEmpty()) {
                Text(info.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer) }
            Button(onClick = onInstall, shape = RoundedCornerShape(14.dp)) { Text("Stiahnuť a nainštalovať") }
        }
    }
}
