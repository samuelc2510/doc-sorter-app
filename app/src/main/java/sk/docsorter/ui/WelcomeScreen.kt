package sk.docsorter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** Úvod pri prvom spustení: tri kroky a poznámka o súkromí. */
@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(56.dp))
            Text("Triedič dokumentov", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(10.dp))
            Text(
                "Prečíta PDF alebo fotku dokumentu, navrhne názov a priečinok a uloží ho tam, kam patrí.",
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(36.dp))
            Step("1", "Vyber priečinok", "Do neho sa budú dokumenty ukladať.")
            Spacer(Modifier.height(20.dp))
            Step("2", "Pridaj dokument", "PDF alebo fotku. Aplikácia nič nehľadá sama.")
            Spacer(Modifier.height(20.dp))
            Step("3", "Skontroluj návrh", "Kategóriu, priečinok a názov môžeš pred uložením upraviť.")
            Spacer(Modifier.height(32.dp))
            HorizontalDivider(color = scheme.outlineVariant)
            Spacer(Modifier.height(16.dp))
            Text(
                "Dokumenty ostávajú v tomto telefóne. Internet sa používa len na stiahnutie pravidiel triedenia a na kontrolu aktualizácií.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).height(52.dp),
            shape = RoundedCornerShape(10.dp),
        ) { Text("Začať") }
    }
}

@Composable
private fun Step(number: String, title: String, text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            Modifier.size(28.dp).border(1.dp, scheme.outline, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
    }
}
