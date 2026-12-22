package sk.docsorter.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sk.docsorter.data.RulesOrigin
import sk.docsorter.data.Updater
import sk.docsorter.domain.PersonPlacement

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    state: UiState,
    onBack: () -> Unit,
    onPickFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var confirmClean by remember { mutableStateOf(false) }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = navBottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            BrandHeaderBox {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "←", color = Color.White, fontSize = 28.sp,
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(horizontal = 12.dp, vertical = 2.dp),
                    )
                    Column {
                        Text("Nastavenia", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Aktualizácie, osoby, ukladanie a pravidlá", color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Section("🚀 Aktualizácia aplikácie") {
                Muted("Nainštalovaná verzia: ${state.appVersion}")
                state.updateMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.checkUpdate() }, enabled = !state.checkingUpdate) {
                        Text(if (state.checkingUpdate) "Kontrolujem…" else "Skontrolovať")
                    }
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.REPO_URL))) }
                    }) { Text("GitHub") }
                }
                state.update?.let { info ->
                    Button(onClick = vm::installUpdate, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Text("Aktualizovať na ${info.version}")
                    }
                }
            }
        }

        item {
            var first by remember { mutableStateOf("") }
            var last by remember { mutableStateOf("") }
            Section("👥 Osoby a delenie priečinkov") {
                Muted("Dokumenty sa rozdelia do priečinkov podľa mena a priezviska, ktoré aplikácia nájde v texte dokumentu.")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlacementButton("Vypnuté", PersonPlacement.OFF, state.personPlacement, vm::setPlacement, Modifier.weight(1f))
                    PlacementButton("V priečinkoch", PersonPlacement.END, state.personPlacement, vm::setPlacement, Modifier.weight(1f))
                    PlacementButton("Hore", PersonPlacement.TOP, state.personPlacement, vm::setPlacement, Modifier.weight(1f))
                }
                Muted(
                    when (state.personPlacement) {
                        PersonPlacement.OFF -> "Priečinky sa nedelia podľa osôb."
                        PersonPlacement.END -> "Napr. Dokumenty/Financie/Faktury/2024/Ján Novák"
                        PersonPlacement.TOP -> "Napr. Dokumenty/Ján Novák/Financie/Faktury/2024"
                    },
                )
                if (state.people.isEmpty()) {
                    Muted("Zatiaľ nemáš pridanú žiadnu osobu.")
                }
                state.people.forEachIndexed { i, p ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("👤 ${p.display}", Modifier.weight(1f))
                        IconButton(onClick = { vm.removePerson(i) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Odstrániť osobu")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(first, { first = it }, Modifier.weight(1f), label = { Text("Meno") }, singleLine = true)
                    OutlinedTextField(last, { last = it }, Modifier.weight(1f), label = { Text("Priezvisko") }, singleLine = true)
                }
                Button(
                    onClick = { vm.addPerson(first, last); first = ""; last = "" },
                    enabled = first.isNotBlank() && last.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("Pridať osobu") }
                Muted("Skloňovanie sa zohľadňuje (Jána Nováka, Novákovej…). Priradenie môžeš na karte dokumentu vždy zmeniť.")
            }
        }

        item {
            Section("📁 Ukladanie") {
                Muted("Cieľový priečinok: ${state.rootName ?: "nevybraný"}")
                OutlinedButton(onClick = onPickFolder) { Text("Zmeniť priečinok") }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Po uložení zmazať originál", Modifier.weight(1f))
                    Switch(checked = state.deleteOriginal, onCheckedChange = vm::setDeleteOriginal)
                }
                if (state.rootName != null) {
                    OutlinedButton(onClick = { confirmClean = true }) { Text("🧹 Odstrániť prázdne priečinky") }
                    Muted("Zmaže len priečinky, v ktorých nie je nič (aj vnorené prázdne, napr. Inbox v Inboxe).")
                }
            }
        }

        item {
            Section("📋 Pravidlá triedenia") {
                val r = state.rules
                Muted(
                    when {
                        state.rulesLoading -> "Sťahujem z GitHubu…"
                        r == null -> "Nenačítané"
                        else -> "Verzia ${r.version} · ${r.count} pravidiel · ${originLabel(r.origin)}"
                    },
                )
                r?.warning?.let { Text("GitHub nedostupný: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                OutlinedButton(onClick = vm::syncRules, enabled = !state.rulesLoading) { Text("Synchronizovať") }
            }
        }

        item {
            Section("❓ Pomoc") {
                TextButton(onClick = vm::openWelcome) { Text("Ako aplikácia funguje") }
            }
        }
    }

    if (confirmClean) {
        AlertDialog(
            onDismissRequest = { confirmClean = false },
            title = { Text("Odstrániť prázdne priečinky?") },
            text = { Text("Zmažú sa len priečinky, v ktorých nie je žiadny súbor ani podpriečinok s obsahom. Súbory sa nedotknú.") },
            confirmButton = { TextButton(onClick = { confirmClean = false; vm.cleanEmptyFolders() }) { Text("Odstrániť") } },
            dismissButton = { TextButton(onClick = { confirmClean = false }) { Text("Zrušiť") } },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PlacementButton(
    label: String,
    value: PersonPlacement,
    selected: PersonPlacement,
    onSelect: (PersonPlacement) -> Unit,
    modifier: Modifier,
) {
    val pad = PaddingValues(horizontal = 6.dp)
    if (value == selected) {
        Button(onClick = { onSelect(value) }, modifier = modifier, contentPadding = pad, shape = RoundedCornerShape(12.dp)) {
            Text(label, fontSize = 13.sp, maxLines = 1)
        }
    } else {
        OutlinedButton(onClick = { onSelect(value) }, modifier = modifier, contentPadding = pad, shape = RoundedCornerShape(12.dp)) {
            Text(label, fontSize = 13.sp, maxLines = 1)
        }
    }
}

private fun originLabel(o: RulesOrigin) = when (o) {
    RulesOrigin.NETWORK -> "z GitHubu (nové)"
    RulesOrigin.CACHE_NOT_MODIFIED -> "z GitHubu (bez zmeny)"
    RulesOrigin.CACHE -> "lokálna cache"
    RulesOrigin.ASSETS -> "vstavané (offline)"
}
