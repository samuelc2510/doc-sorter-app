package sk.docsorter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import sk.docsorter.domain.TextNormalizer

/** Logo aplikácie: dokument s fajkou (rovnaký motív ako ikona aplikácie). */
@Composable
fun AppLogo(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        drawRoundRect(Color.White.copy(alpha = 0.18f), cornerRadius = CornerRadius(w * 0.28f))
        val doc = Path().apply {
            moveTo(w * 0.30f, w * 0.18f); lineTo(w * 0.58f, w * 0.18f); lineTo(w * 0.72f, w * 0.32f)
            lineTo(w * 0.72f, w * 0.82f); lineTo(w * 0.30f, w * 0.82f); close()
        }
        drawPath(doc, Color.White)
        val fold = Path().apply {
            moveTo(w * 0.58f, w * 0.18f); lineTo(w * 0.58f, w * 0.32f); lineTo(w * 0.72f, w * 0.32f); close()
        }
        drawPath(fold, Color(0xFFCFD8DC))
        listOf(0.42f, 0.52f, 0.62f).forEachIndexed { i, y ->
            drawRoundRect(
                Color(0xFF90A4AE),
                topLeft = Offset(w * 0.36f, w * y),
                size = Size(w * (if (i == 2) 0.18f else 0.28f), w * 0.04f),
                cornerRadius = CornerRadius(w * 0.02f),
            )
        }
        drawCircle(Color(0xFF43A047), radius = w * 0.17f, center = Offset(w * 0.68f, w * 0.74f))
        val check = Path().apply {
            moveTo(w * 0.61f, w * 0.74f); lineTo(w * 0.66f, w * 0.79f); lineTo(w * 0.75f, w * 0.69f)
        }
        drawPath(check, Color.White, style = Stroke(width = w * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Ilustrácia: dokumenty padajú do priečinka. */
@Composable
fun FolderIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawCircle(Color(0xFF1E88E5).copy(alpha = 0.08f), radius = h * 0.48f, center = Offset(w / 2f, h * 0.52f))
        // zadná strana priečinka + záložka
        drawRoundRect(Color(0xFF1565C0), Offset(w * 0.20f, h * 0.42f), Size(w * 0.60f, h * 0.46f), CornerRadius(h * 0.08f))
        drawRoundRect(Color(0xFF1565C0), Offset(w * 0.20f, h * 0.33f), Size(w * 0.24f, h * 0.16f), CornerRadius(h * 0.05f))
        // dokumenty
        rotate(-8f, pivot = Offset(w * 0.42f, h * 0.5f)) {
            drawRoundRect(Color.White, Offset(w * 0.30f, h * 0.18f), Size(w * 0.20f, h * 0.42f), CornerRadius(h * 0.03f))
            listOf(0.28f, 0.36f, 0.44f).forEach { y ->
                drawRoundRect(Color(0xFFB0BEC5), Offset(w * 0.33f, h * y), Size(w * 0.14f, h * 0.03f), CornerRadius(h * 0.015f))
            }
        }
        rotate(7f, pivot = Offset(w * 0.58f, h * 0.5f)) {
            drawRoundRect(Color(0xFFF5F7FA), Offset(w * 0.49f, h * 0.14f), Size(w * 0.20f, h * 0.44f), CornerRadius(h * 0.03f))
            listOf(0.24f, 0.32f, 0.40f).forEach { y ->
                drawRoundRect(Color(0xFFB0BEC5), Offset(w * 0.52f, h * y), Size(w * 0.14f, h * 0.03f), CornerRadius(h * 0.015f))
            }
        }
        // predná strana priečinka
        drawRoundRect(Color(0xFF42A5F5), Offset(w * 0.20f, h * 0.52f), Size(w * 0.60f, h * 0.36f), CornerRadius(h * 0.08f))
        // fajka
        drawCircle(Color(0xFF43A047), radius = h * 0.12f, center = Offset(w * 0.74f, h * 0.80f))
        val check = Path().apply {
            moveTo(w * 0.70f, h * 0.80f); lineTo(w * 0.73f, h * 0.84f); lineTo(w * 0.78f, h * 0.76f)
        }
        drawPath(check, Color.White, style = Stroke(width = h * 0.035f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // šípka
        drawLine(
            Color(0xFF1E88E5), Offset(w * 0.10f, h * 0.10f), Offset(w * 0.22f, h * 0.36f),
            strokeWidth = h * 0.025f, cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f)),
        )
        val head = Path().apply {
            moveTo(w * 0.17f, h * 0.33f); lineTo(w * 0.23f, h * 0.40f); lineTo(w * 0.26f, h * 0.31f)
        }
        drawPath(head, Color(0xFF1E88E5), style = Stroke(width = h * 0.025f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

data class CategoryStyle(val color: Color, val emoji: String)

fun categoryStyle(category: String?): CategoryStyle {
    val c = TextNormalizer.normalize(category ?: "")
    return when {
        c.startsWith("financ") -> CategoryStyle(Color(0xFF2E7D32), "💶")
        c.startsWith("dane") -> CategoryStyle(Color(0xFFEF6C00), "🏛️")
        c.startsWith("urad") || c.startsWith("stat") -> CategoryStyle(Color(0xFF3949AB), "🏢")
        c.startsWith("osobn") -> CategoryStyle(Color(0xFF8E24AA), "🆔")
        c.startsWith("prac") -> CategoryStyle(Color(0xFF6D4C41), "💼")
        c.startsWith("byvan") -> CategoryStyle(Color(0xFF00897B), "🏠")
        c.startsWith("poist") -> CategoryStyle(Color(0xFF1E88E5), "🛡️")
        c.startsWith("zdrav") -> CategoryStyle(Color(0xFFD32F2F), "❤️")
        c.startsWith("vzdel") || c.startsWith("skol") -> CategoryStyle(Color(0xFF5E35B1), "🎓")
        c.startsWith("vozid") || c.startsWith("auto") -> CategoryStyle(Color(0xFF455A64), "🚗")
        c.startsWith("zmluv") -> CategoryStyle(Color(0xFF00838F), "📝")
        c.startsWith("nakup") || c.startsWith("zaruk") -> CategoryStyle(Color(0xFFC2185B), "🛒")
        else -> CategoryStyle(Color(0xFF607D8B), "📄")
    }
}
