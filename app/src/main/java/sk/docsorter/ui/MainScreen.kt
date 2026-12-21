package sk.docsorter.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.docsorter.data.RulesOrigin
import sk.docsorter.data.UpdateInfo
import sk.docsorter.data.Updater
import sk.docsorter.domain.ClassificationStatus
import sk.docsorter.domain.Person
import sk.docsorter.domain.PersonPlacement

private val Mono = FontFamily.Monospace
private val Corner = RoundedCornerShape(10.dp)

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
    var showPeople by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var focusSearch by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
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
        topBar = { AppBar(state, tab, onTab = { tab = it }) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        when (tab) {
            1 -> FilesScreen(
                vm = vm,
                hasRoot = state.rootName != null,
                onSetup = { tab = 0 },
                focusSearch = focusSearch,
                onFocusHandled = { focusSearch = false },
                modifier = Modifier.padding(pad),
            )
            2 -> SettingsTab(
                state = state,
                vm = vm,
                onPickFolder = pickFolder,
                onPeople = { showPeople = true },
                onOpenGithub = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.REPO_URL))) }
                },
                modifier = Modifier.padding(pad),
            )
            else -> InboxTab(
                state = state,
                vm = vm,
                onPickFolder = pickFolder,
                onPickDocs = pickDocs,
                onSearch = { tab = 1; focusSearch = true },
                onEdit = { editing = it },
                modifier = Modifier.padding(pad),
            )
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

    if (showPeople) {
        PeopleDialog(
            initialPeople = state.people,
            initialPlacement = state.personPlacement,
            onDismiss = { showPeople = false },
            onSave = { list, placement ->
                vm.setPeople(list)
                vm.setPersonPlacement(placement)
                showPeople = false
            },
        )
    }
}

// ---------- Horná lišta ----------

@Composable
private fun AppBar(state: UiState, tab: Int, onTab: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(scheme.background).statusBarsPadding()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp)) {
            Text("Triedič dokumentov", style = MaterialTheme.typography.titleLarge)
            Text(
                text = state.rootName ?: "Cieľový priečinok nie je vybraný",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = Mono),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TabRow(
            selectedTabIndex = tab,
            containerColor = scheme.background,
            contentColor = scheme.onBackground,
            divider = { HorizontalDivider(color = scheme.outlineVariant) },
        ) {
            val waiting = state.proposals.size
            Tab(
                selected = tab == 0, onClick = { onTab(0) },
                text = { Text(if (waiting > 0) "Dokumenty ($waiting)" else "Dokumenty") },
            )
            Tab(selected = tab == 1, onClick = { onTab(1) }, text = { Text("Súbory") })
            Tab(selected = tab == 2, onClick = { onTab(2) }, text = { Text("Nastavenia") })
        }
    }
}

// ---------- Záložka Dokumenty ----------

@Composable
private fun InboxTab(
    state: UiState,
    vm: MainViewModel,
    onPickFolder: () -> Unit,
    onPickDocs: () -> Unit,
    onSearch: () -> Unit,
    onEdit: (Proposal) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = state.proposals.count { it.status == ClassificationStatus.CLASSIFIED }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        state.update?.let { info ->
            item(key = "update") { UpdateNotice(info, state.updateMessage, onInstall = vm::installUpdate) }
        }
        item(key = "add") {
            if (state.rootName == null) SetupBlock(onPickFolder) else AddBlock(state.processing, onPickDocs, onSearch)
        }
        if (state.proposals.isNotEmpty()) {
            item(key = "queue") { QueueHeader(state.proposals.size, ready, onSaveAll = vm::confirmAllClassified) }
        } else if (state.rootName != null && state.processing == 0) {
            item(key = "empty") {
                Text(
                    "Nič na spracovanie. Pridané dokumenty sa objavia tu a pred uložením ich môžeš skontrolovať.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
        items(state.proposals, key = { it.id }) { p ->
            ProposalItem(p, onConfirm = { vm.confirm(p.id) }, onSkip = { vm.skip(p.id) }, onEdit = { onEdit(p) })
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun SetupBlock(onPickFolder: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().border(1.dp, scheme.outlineVariant, Corner).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Kam ukladať dokumenty", style = MaterialTheme.typography.titleMedium)
        Text(
            "Vyber priečinok, napríklad Dokumenty/Doklady. Podpriečinky podľa kategórií sa vytvoria samy.",
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Button(onClick = onPickFolder, modifier = Modifier.fillMaxWidth().height(48.dp), shape = Corner) {
            Text("Vybrať priečinok")
        }
    }
}

@Composable
private fun AddBlock(processing: Int, onPick: () -> Unit, onSearch: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = onPick, modifier = Modifier.fillMaxWidth().height(52.dp), shape = Corner) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Pridať dokumenty")
        }
        Text(
            "PDF alebo fotky. Dokument môžeš zdieľať aj z inej aplikácie priamo do Triediča.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
        if (processing > 0) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Spracúvam: $processing", style = MaterialTheme.typography.bodySmall)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(Corner)
                .border(1.dp, scheme.outlineVariant, Corner)
                .clickable(onClick = onSearch)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Text(
                "Hľadať v uložených dokumentoch",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QueueHeader(total: Int, ready: Int, onSaveAll: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionLabel("Na spracovanie · $total", Modifier.weight(1f))
        if (ready >= 2) TextButton(onClick = onSaveAll) { Text("Uložiť pripravené ($ready)") }
    }
}

@Composable
private fun UpdateNotice(info: UpdateInfo, status: String?, onInstall: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(Corner).background(scheme.primaryContainer).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Dostupná verzia ${info.version}", style = MaterialTheme.typography.titleSmall, color = scheme.onPrimaryContainer)
        if (info.notes.isNotEmpty()) {
            Text(info.notes, style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer)
        }
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer) }
        Button(onClick = onInstall, shape = RoundedCornerShape(8.dp)) { Text("Stiahnuť a nainštalovať") }
    }
}

@Composable
private fun ProposalItem(p: Proposal, onConfirm: () -> Unit, onSkip: () -> Unit, onEdit: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ready = p.status == ClassificationStatus.CLASSIFIED
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Corner)
            .background(scheme.surface)
            .border(1.dp, scheme.outlineVariant, Corner)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(8.dp).background(categoryColor(p.category), RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(8.dp))
            Text(
                p.category ?: "Nezaradené",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (ready) "Pripravené" else "Skontrolovať",
                style = MaterialTheme.typography.labelMedium,
                color = if (ready) scheme.primary else scheme.tertiary,
            )
        }
        Text(
            p.name,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = Mono),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!ready && p.reason != null) {
            Text(p.reason, style = MaterialTheme.typography.bodySmall, color = scheme.tertiary)
        }
        HorizontalDivider(color = scheme.outlineVariant)
        Field("Priečinok", p.folder, mono = true)
        Field("Názov", p.newName, mono = true, strong = true)
        p.person?.let { Field("Osoba", it) }
        if (p.keys.isNotEmpty()) Field("Väzby", p.keys.joinToString("  ·  ") { "${it.type.key} ${it.value}" })
        if (p.related.isNotEmpty()) Field("Súvisí s", p.related.joinToString("\n"), mono = true)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onSkip) { Text("Zahodiť") }
            TextButton(onClick = onEdit) { Text("Upraviť") }
            Spacer(Modifier.weight(1f))
            Button(onClick = onConfirm, shape = RoundedCornerShape(8.dp)) { Text("Uložiť") }
        }
    }
}

@Composable
private fun Field(label: String, value: String, mono: Boolean = false, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (mono) Mono else FontFamily.Default,
                fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal,
            ),
            modifier = Modifier.weight(1f),
        )
    }
}

// ---------- Záložka Nastavenia ----------

@Composable
private fun SettingsTab(
    state: UiState,
    vm: MainViewModel,
    onPickFolder: () -> Unit,
    onPeople: () -> Unit,
    onOpenGithub: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rules = state.rules
    val rulesSummary = when {
        state.rulesLoading -> "Sťahujem z GitHubu…"
        rules == null -> "Nenačítané"
        else -> "Verzia ${rules.version} · ${rules.count} pravidiel · ${originLabel(rules.origin)}" +
            (rules.warning?.let { "\nGitHub nedostupný: $it" } ?: "")
    }
    val peopleSummary = if (state.people.isEmpty()) {
        "Dokumenty sa nedelia podľa osôb"
    } else {
        state.people.joinToString(", ") { it.display } + " · " + placementLabel(state.personPlacement)
    }
    val appSummary = "Nainštalovaná verzia ${state.appVersion}" + (state.updateMessage?.let { "\n$it" } ?: "")

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
        SettingRow("Cieľový priečinok", state.rootName ?: "Nie je vybraný") {
            TextButton(onClick = onPickFolder) { Text(if (state.rootName == null) "Vybrať" else "Zmeniť") }
        }
        SettingDivider()
        SettingRow("Po uložení zmazať originál", "Ak ho zdroj nedovolí zmazať, originál ostane na mieste.") {
            Switch(checked = state.deleteOriginal, onCheckedChange = vm::setDeleteOriginal)
        }
        SettingDivider()
        SettingRow("Osoby", peopleSummary) {
            TextButton(onClick = onPeople) { Text("Upraviť") }
        }
        SettingDivider()
        SettingRow("Pravidlá triedenia", rulesSummary) {
            TextButton(onClick = vm::syncRules, enabled = !state.rulesLoading) { Text("Synchronizovať") }
        }
        SettingDivider()
        SettingRow("Aplikácia", appSummary) {
            TextButton(onClick = { vm.checkUpdate() }, enabled = !state.checkingUpdate) {
                Text(if (state.checkingUpdate) "Kontrolujem…" else "Skontrolovať")
            }
        }
        if (state.update != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                Button(onClick = vm::installUpdate, shape = RoundedCornerShape(8.dp)) {
                    Text("Aktualizovať na ${state.update.version}")
                }
            }
        }
        SettingDivider()
        SettingRow("Ako aplikácia funguje", null) {
            TextButton(onClick = vm::openWelcome) { Text("Zobraziť") }
        }
        SettingDivider()
        SettingRow("Zdrojový kód", Updater.REPO_URL.removePrefix("https://")) {
            TextButton(onClick = onOpenGithub) { Text("Otvoriť") }
        }
    }
}

@Composable
private fun SettingRow(title: String, summary: String?, trailing: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (summary != null) {
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

private fun originLabel(o: RulesOrigin) = when (o) {
    RulesOrigin.NETWORK -> "z GitHubu (nové)"
    RulesOrigin.CACHE_NOT_MODIFIED -> "z GitHubu (bez zmeny)"
    RulesOrigin.CACHE -> "lokálna cache"
    RulesOrigin.ASSETS -> "vstavané (offline)"
}

private fun placementLabel(p: PersonPlacement) = when (p) {
    PersonPlacement.OFF -> "bez delenia"
    PersonPlacement.END -> "osoba na konci cesty"
    PersonPlacement.TOP -> "osoba na začiatku cesty"
}

// ---------- Dialóg Osoby ----------

@Composable
private fun PeopleDialog(
    initialPeople: List<Person>,
    initialPlacement: PersonPlacement,
    onDismiss: () -> Unit,
    onSave: (List<Person>, PersonPlacement) -> Unit,
) {
    var list by remember { mutableStateOf(initialPeople) }
    var placement by remember { mutableStateOf(initialPlacement) }
    var first by remember { mutableStateOf("") }
    var last by remember { mutableStateOf("") }
    val canAdd = first.isNotBlank() && last.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Osoby") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Ak sa v dokumente nájde niektorá z týchto osôb, dokument sa uloží aj do jej priečinka.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SectionLabel("Umiestnenie priečinka osoby")
                PlacementOption("Nedeliť podľa osôb", placement == PersonPlacement.OFF) { placement = PersonPlacement.OFF }
                PlacementOption("Na konci cesty: Faktúry / 2024 / Ján Novák", placement == PersonPlacement.END) {
                    placement = PersonPlacement.END
                }
                PlacementOption("Na začiatku cesty: Ján Novák / Faktúry / 2024", placement == PersonPlacement.TOP) {
                    placement = PersonPlacement.TOP
                }
                SectionLabel("Zoznam osôb")
                if (list.isEmpty()) {
                    Text("Zatiaľ nikto.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                list.forEach { person ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(person.display, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { list = list - person }) {
                            Icon(Icons.Filled.Close, contentDescription = "Odstrániť ${person.display}", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(first, { first = it }, Modifier.weight(1f), label = { Text("Meno") }, singleLine = true)
                    OutlinedTextField(last, { last = it }, Modifier.weight(1f), label = { Text("Priezvisko") }, singleLine = true)
                }
                TextButton(
                    onClick = {
                        val candidate = Person(first.trim(), last.trim())
                        if (list.none { it.display.equals(candidate.display, ignoreCase = true) }) list = list + candidate
                        first = ""
                        last = ""
                    },
                    enabled = canAdd,
                ) { Text("Pridať osobu") }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val pending = Person(first.trim(), last.trim())
                    val finalList = if (canAdd && list.none { it.display.equals(pending.display, ignoreCase = true) }) list + pending else list
                    onSave(finalList, placement)
                },
            ) { Text("Uložiť") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušiť") } },
    )
}

@Composable
private fun PlacementOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
    }
}
