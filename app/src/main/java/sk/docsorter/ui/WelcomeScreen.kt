package sk.docsorter.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Uvítacia obrazovka: na prvý pohľad vysvetlí, na čo aplikácia slúži. */
@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    Box(
        Modifier
            .fillMaxSize()
            .background(BrandGradient)
            .drawBehind {
                drawCircle(Color.White.copy(alpha = 0.10f), radius = size.width * 0.7f, center = Offset(size.width, 0f))
                drawCircle(Color.White.copy(alpha = 0.06f), radius = size.width * 0.5f, center = Offset(0f, size.height * 0.75f))
            },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            AppLogo(Modifier.size(96.dp).floating(6.dp, 2400))
            Text("Triedič dokumentov", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                "Vlož fotku alebo PDF faktúry, zmluvy či listu z úradu. Aplikácia ho prečíta, pomenuje a uloží do správneho priečinka.",
                color = Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center,
            )
            AnimatedVisibility(
                visible = shown,
                enter = fadeIn(tween(700)) + slideInVertically(tween(700)) { it / 5 },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(6.dp),
            ) {
                Column(
                    Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    FolderIllustration(Modifier.size(width = 260.dp, height = 150.dp).floating(4.dp, 3000))
                    Step("📁", "Vyber priečinok", "Kam sa majú tvoje dokumenty ukladať.")
                    Step("📄", "Pridaj dokument", "PDF alebo fotku. Aplikácia nič nehľadá sama.")
                    Step("✅", "Skontroluj a ulož", "Navrhnem kategóriu, názov a súvisiace dokumenty.")
                    Text(
                        "🔒 Dokumenty ostávajú len v tvojom telefóne. Internet sa používa iba na stiahnutie pravidiel triedenia.",
                        color = Color(0xFF5D4A3A),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandOrange),
            ) { Text("Začať", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun Step(emoji: String, title: String, text: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(Color(0xFFFFE0B2)),
            contentAlignment = Alignment.Center,
        ) { Text(emoji, fontSize = 22.sp) }
        Column {
            Text(title, color = Color(0xFF2A1B10), fontWeight = FontWeight.Bold)
            Text(text, color = Color(0xFF5D4A3A), fontSize = 13.sp)
        }
    }
}
