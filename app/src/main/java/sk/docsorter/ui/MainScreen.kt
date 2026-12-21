package sk.docsorter.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
    AnimatedContent(
        targetState = state.showWelcome,
        transitionSpec = {
            fadeIn(tween(260, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(tween(200, easing = FastOutSlowInEasing))
        },
        label = "welcome_transition",
    ) { showWelcome ->
        if (showWelcome) WelcomeScreen(onStart = vm::finishWelcome) else MainContent(vm, state)
    }
}

@Composable
private fun MainContent(vm: MainViewModel, state: UiState) {
    val context = androidx.compose.ui.platform.LocalContext.current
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

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cs = MaterialTheme.colorScheme

    Scaffold(
        containerColor = cs.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .padding(bottom = navInset.coerceAtLeast(0.dp) * 0.15f),
                shape = RoundedCornerShape(26.dp),
                color = cs.surfaceContainerHigh.copy(alpha = 0.96f),
                tonalElevation = 4.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DockTab(
                        label = "Dokumenty",
                        badge = state.proposals.size.takeIf { it > 0 },
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        modifier = Modifier.weight(1f),
                    )
                    DockTab(
                        label = "Súbory",
                        badge = null,
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = tab,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            transitionSpec = {
                fadeIn(tween(210, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(150, easing = FastOutSlowInEasing))
            },
            label = "tab_transition",
        ) { currentTab ->
            if (currentTab == 0) {
                InboxTab(
                    state = state,
                    onPickDocs = pickDocs,
                    onPickFolder = pickFolder,
                    onConfirm = vm::confirm,
                    onConfirmAll = vm::confirmAllClassified,
                    onSkip = vm::skip,
                    onEdit = { editing = it },
                    onToggleDelete = vm::setDeleteOriginal,
                    onSyncRules = vm::syncRules,
                    onOpenPeople = { showPeopleDialog = true },
                    onCheckUpdate = { vm.checkUpdate(silent = false) },
                    onInstallUpdate = vm::installUpdate,
                    onOpenWelcome = vm::openWelcome,
                    onOpenSearch = { focusSearch = true; tab = 1 },
                )
            } else {
                FilesScreen(
                    vm = vm,
                    hasRoot = state.rootName != null,
                    onSetup = pickFolder,
                    focusSearch = focusSearch,
                    onFocusHandled = { focusSearch = false },
                )
            }
        }
    }

    editing?.let { p ->
        EditDialog(
            proposal = p,
            onDismiss = { editing = null },
            onSave = { folder, name -> vm.edit(p.id, folder, name); editing = null },
        )
    }

    if (showPeopleDialog) {
        PeopleDialog(
            currentPeople = state.people,
            currentPlacement = state.personPlacement,
            onDismiss = { showPeopleDialog = false },
            onSave = { people, placement ->
                vm.setPeople(people)
                vm.setPersonPlacement(placement)
                showPeopleDialog = false
            },
        )
    }
}

@Composable
private fun DockTab(
    label: String,
    badge: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        targetValue = if (selected) cs.primary else Color.Transparent,
        animationSpec = tween(200),
        label = "dock_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) cs.onPrimary else cs.onSurfaceVariant,
        animationSpec = tween(200),
        label = "dock_fg",
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) cs.onPrimary.copy(alpha = 0.2f) else cs.primaryContainer)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        badge.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) cs.onPrimary else cs.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxTab(
    state: UiState,
    onPickDocs: () -> Unit,
    onPickFolder: () -> Unit,
    onConfirm: (String) -> Unit,
    onConfirmAll: () -> Unit,
    onSkip: (String) -> Unit,
    onEdit: (Proposal) -> Unit,
    onToggleDelete: (Boolean) -> Unit,
    onSyncRules: () -> Unit,
    onOpenPeople: () -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenWelcome: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val readyCount = state.proposals.count { it.status == ClassificationStatus.CLASSIFIED }
    val reviewCount = state.proposals.size - readyCount
    var showSettings by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "hero") {
            HeroHeader(
                rootName = state.rootName,
                readyCount = readyCount,
                reviewCount = reviewCount,
                processing = state.processing > 0,
                onPickDocs = onPickDocs,
                onPickFolder = onPickFolder,
                onOpenSearch = onOpenSearch,
            )
        }

        item(key = "processing") {
            AnimatedVisibility(
                visible = state.processing > 0,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.primaryContainer.copy(alpha = 0.7f),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "Spracúvam dokumenty (${state.processing})…",
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onPrimaryContainer,
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = cs.primary,
                            trackColor = cs.primary.copy(alpha = 0.2f),
                        )
                    }
                }
            }
        }

        item(key = "update") {
            state.update?.let { upd ->
                UpdateBanner(update = upd, onInstall = onInstallUpdate)
            }
        }

        if (state.proposals.isNotEmpty()) {
            item(key = "batch_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Návrhy na zaradenie", style = MaterialTheme.typography.titleLarge, color = cs.onBackground)
                        Text(
                            "$readyCount pripravených · $reviewCount na kontrolu",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    if (readyCount > 0) {
                        Button(
                            onClick = onConfirmAll,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Uložiť ($readyCount)")
                        }
                    }
                }
            }

            items(state.proposals, key = { it.id }) { proposal ->
                ProposalCard(
                    proposal = proposal,
                    onConfirm = { onConfirm(proposal.id) },
                    onEdit = { onEdit(proposal) },
                    onSkip = { onSkip(proposal.id) },
                )
            }
        } else if (state.processing == 0) {
            item(key = "empty_state") {
                EmptyInboxCard(hasRoot = state.rootName != null, onPickDocs = onPickDocs, onPickFolder = onPickFolder)
            }
        }

        item(key = "settings_toggle") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showSettings = !showSettings },
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Nastavenia, osoby a pravidlá", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                        Text(
                            "Osoby: ${state.people.size} · Pravidlá: ${state.rules?.count ?: 0}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Text(
                        if (showSettings) "Skryť" else "Otvoriť",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary,
                    )
                }
            }
        }

        item(key = "settings_panel") {
            AnimatedVisibility(
                visible = showSettings,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                SettingsCard(
                    state = state,
                    onToggleDelete = onToggleDelete,
                    onSyncRules = onSyncRules,
                    onOpenPeople = onOpenPeople,
                    onPickFolder = onPickFolder,
                    onCheckUpdate = onCheckUpdate,
                    onOpenWelcome = onOpenWelcome,
                )
            }
        }
    }
}

@Composable
private fun HeroHeader(
    rootName: String?,
    readyCount: Int,
    reviewCount: Int,
    processing: Boolean,
    onPickDocs: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shimmer by rememberInfiniteTransition(label = "hero_glow").animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow",
    )

    Box(
        modifier = Modifier
            .statusBarsPadding()
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        cs.primary.copy(alpha = 0.96f * shimmer),
                        Color(0xFF154E46),
                        cs.secondary.copy(alpha = 0.92f),
                    ),
                ),
            )
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppMark(size = 40.dp)
                    Column {
                        Text(
                            "Triedič dokumentov",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        Text(
                            rootName?.let { "Archív: $it" } ?: "Archív nie je vybraný",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                TextButton(onClick = onOpenSearch) {
                    Text("Hľadať", color = Color.White)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricPill("Pripravené", readyCount.toString(), Modifier.weight(1f))
                MetricPill("Kontrola", reviewCount.toString(), Modifier.weight(1f))
                MetricPill("Stav", if (processing) "OCR" else "OK", Modifier.weight(1f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onPickDocs,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0A2B26),
                    ),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pridať doklad")
                }
                OutlinedButton(
                    onClick = onPickFolder,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(if (rootName == null) "Vybrať priečinok" else "Zmeniť", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Column {
            Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProposalCard(
    proposal: Proposal,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onSkip: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isReady = proposal.status == ClassificationStatus.CLASSIFIED
    val accent = if (isReady) cs.primary else cs.tertiary
    val badgeBg = if (isReady) cs.primaryContainer else cs.tertiaryContainer
    val badgeFg = if (isReady) cs.onPrimaryContainer else cs.onTertiaryContainer

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        proposal.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "→ ${proposal.newName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = accent,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(badgeBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        if (isReady) "Zaradené" else "Kontrola",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                    )
                }
            }

            Text(
                "Priečinok: ${proposal.folder}",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )

            val metaParts = listOfNotNull(
                proposal.category?.let { "Kategória: $it" },
                proposal.issuer?.let { "Vystavovateľ: $it" },
                proposal.person?.let { "Osoba: $it" },
                proposal.subject?.let { "Predmet: $it" },
            )
            if (metaParts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    metaParts.forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(cs.surfaceContainer)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            proposal.reason?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.tertiary)
            }

            if (proposal.related.isNotEmpty()) {
                Text(
                    "Súvisiace: ${proposal.related.take(2).joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Uložiť")
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Upraviť")
                }
                TextButton(onClick = onSkip) {
                    Icon(Icons.Default.Close, contentDescription = "Preskočiť", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun EmptyInboxCard(hasRoot: Boolean, onPickDocs: () -> Unit, onPickFolder: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Žiadne čakajúce doklady", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
            Text(
                if (hasRoot) "Vyber PDF alebo fotku dokladu, prípadne ho sem rovno zdieľaj z inej aplikácie."
                else "Najprv vyber cieľový priečinok pre archív a potom pridaj prvé doklady.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!hasRoot) {
                    OutlinedButton(onClick = onPickFolder, shape = RoundedCornerShape(12.dp)) {
                        Text("Vybrať priečinok")
                    }
                }
                Button(onClick = onPickDocs, shape = RoundedCornerShape(12.dp)) {
                    Text("Načítať doklad")
                }
            }
        }
    }
}

@Composable
private fun UpdateBanner(update: UpdateInfo, onInstall: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = cs.tertiaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Nová verzia ${update.version}", style = MaterialTheme.typography.titleMedium, color = cs.onTertiaryContainer)
                if (update.notes.isNotBlank()) {
                    Text(update.notes, style = MaterialTheme.typography.bodyMedium, color = cs.onTertiaryContainer, maxLines = 2)
                }
            }
            Button(onClick = onInstall, shape = RoundedCornerShape(12.dp)) { Text("Aktualizovať") }
        }
    }
}

@Composable
private fun SettingsCard(
    state: UiState,
    onToggleDelete: (Boolean) -> Unit,
    onSyncRules: () -> Unit,
    onOpenPeople: () -> Unit,
    onPickFolder: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenWelcome: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainerLowest,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Zmazať originál po uložení", style = MaterialTheme.typography.titleMedium)
                    Text("Ak to úložisko dovolí, presunie súbor čistejšie.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                Switch(checked = state.deleteOriginal, onCheckedChange = onToggleDelete)
            }

            state.rules?.let { r ->
                val originLabel = when (r.origin) {
                    RulesOrigin.NETWORK -> "GitHub"
                    RulesOrigin.CACHE_NOT_MODIFIED -> "Cache (aktuálne)"
                    RulesOrigin.CACHE -> "Cache"
                    RulesOrigin.ASSETS -> "Vstavané"
                }
                Text(
                    "Pravidlá v${r.version} · ${r.count} položiek · $originLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }
            state.updateMessage?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.primary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSyncRules, enabled = !state.rulesLoading, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (state.rulesLoading) "Načítavam…" else "Sync pravidiel")
                }
                OutlinedButton(onClick = onOpenPeople, shape = RoundedCornerShape(12.dp)) {
                    Text("Osoby (${state.people.size})")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onPickFolder) { Text("Cieľový priečinok") }
                TextButton(onClick = onCheckUpdate, enabled = !state.checkingUpdate) {
                    Text(if (state.checkingUpdate) "Kontrolujem…" else "Overiť APK (${state.appVersion})")
                }
                TextButton(onClick = onOpenWelcome) { Text("Úvod") }
            }
            Text(
                "Repozitár: ${Updater.REPO_URL}",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EditDialog(proposal: Proposal, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var folder by remember(proposal.id) { mutableStateOf(proposal.folder) }
    var name by remember(proposal.id) { mutableStateOf(proposal.newName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upraviť zaradenie") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Priečinok") }, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Názov súboru") }, singleLine = true)
            }
        },
        confirmButton = { Button(onClick = { onSave(folder, name) }) { Text("Uložiť") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušiť") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeopleDialog(
    currentPeople: List<Person>,
    currentPlacement: PersonPlacement,
    onDismiss: () -> Unit,
    onSave: (List<Person>, PersonPlacement) -> Unit,
) {
    var raw by remember(currentPeople) {
        mutableStateOf(currentPeople.joinToString("
") { "${it.first} ${it.last}" })
    }
    var placement by remember(currentPlacement) { mutableStateOf(currentPlacement) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Osoby a rozdeľovanie") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Jedna osoba na riadok (Meno Priezvisko):", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    minLines = 3,
                    maxLines = 6,
                )
                Text("Umiestnenie priečinka osoby:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PersonPlacement.entries.forEach { opt ->
                        val label = when (opt) {
                            PersonPlacement.OFF -> "Vypnuté"
                            PersonPlacement.END -> "Na konci"
                            PersonPlacement.TOP -> "Na začiatku"
                        }
                        FilterChip(
                            selected = placement == opt,
                            onClick = { placement = opt },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = raw.lines().mapNotNull { line ->
                        val parts = line.trim().split(Regex("\s+"), limit = 2)
                        if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                            Person(parts[0], parts[1])
                        } else null
                    }
                    onSave(parsed, placement)
                },
            ) { Text("Uložiť") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušiť") } },
    )
}
