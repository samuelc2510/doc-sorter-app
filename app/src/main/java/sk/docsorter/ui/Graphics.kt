package sk.docsorter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import sk.docsorter.domain.TextNormalizer

val BrandOrange = Color(0xFFE65100)
val BrandGradient: Brush = Brush.linearGradient(listOf(Color(0xFFFFA726), Color(0xFFE65100)))

/** Oranžová hlavička so zaoblenými spodnými rohmi a jemnými dekoratívnymi kruhmi. */
fun Modifier.brandHeader(): Modifier = this
    .fillMaxWidth()
    .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
    .background(BrandGradient)
    .drawBehind {
        drawCircle(
            Color.White.copy(alpha = 0.10f), radius = size.height * 0.9f,
            center = Offset(size.width * 0.95f, size.height * 0.05f),
        )
        drawCircle(
            Color.White.copy(alpha = 0.06f), radius = size.height * 0.6f,
            center = Offset(size.width * 0.02f, size.height),
        )
    }

/** Motív ikony (súradnice v priestore 108x108, rovnaké ako ic_launcher_foreground.xml). */
private fun DrawScope.drawIconArt(s: Float) {
    val back = Path().apply {
        moveTo(31 * s, 46 * s); lineTo(31 * s, 41 * s); quadraticBezierTo(31 * s, 38 * s, 34 * s, 38 * s)
        lineTo(43 * s, 38 * s); lineTo(47 * s, 43 * s); lineTo(74 * s, 43 * s)
        quadraticBezierTo(77 * s, 43 * s, 77 * s, 46 * s); lineTo(77 * s, 72 * s)
        quadraticBezierTo(77 * s, 75 * s, 74 * s, 75 * s); lineTo(34 * s, 75 * s)
        quadraticBezierTo(31 * s, 75 * s, 31 * s, 72 * s); close()
    }
    drawPath(back, Color(0xFFFFCC80))

    val doc = Path().apply {
        moveTo(40 * s, 30 * s); lineTo(58 * s, 30 * s); lineTo(65 * s, 37 * s)
        lineTo(65 * s, 60 * s); lineTo(40 * s, 60 * s); close()
    }
    drawPath(doc, Color.White)
    val fold = Path().apply { moveTo(58 * s, 30 * s); lineTo(58 * s, 37 * s); lineTo(65 * s, 37 * s); close() }
    drawPath(fold, Color(0xFFFFCC80))
    listOf(35f to 14f, 40f to 14f, 44.5f to 9f).forEach { (y, w) ->
        drawRoundRect(Color(0xFFFFB74D), Offset(44 * s, y * s), Size(w * s, 2.2f * s), CornerRadius(1.1f * s))
    }

    val front = Path().apply {
        moveTo(31 * s, 52 * s); quadraticBezierTo(31 * s, 49 * s, 34 * s, 49 * s); lineTo(74 * s, 49 * s)
        quadraticBezierTo(77 * s, 49 * s, 77 * s, 52 * s); lineTo(77 * s, 72 * s)
        quadraticBezierTo(77 * s, 75 * s, 74 * s, 75 * s); lineTo(34 * s, 75 * s)
        quadraticBezierTo(31 * s, 75 * s, 31 * s, 72 * s); close()
    }
    drawPath(front, Color(0xFFFFF3E0))

    drawCircle(Color.White, radius = 10 * s, center = Offset(68 * s, 68 * s))
    drawCircle(Color(0xFF2E9B4F), radius = 8.2f * s, center = Offset(68 * s, 68 * s))
    val check = Path().apply {
        moveTo(64 * s, 68.3f * s); lineTo(67 * s, 71.3f * s); lineTo(72.2f * s, 65 * s)
    }
    drawPath(check, Color.White, style = Stroke(width = 2.4f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Logo aplikácie: dokument padá do priečinka a je „vybavený“ (zelená fajka). */
@Composable
fun AppLogo(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        drawRoundRect(Color.White.copy(alpha = 0.22f), cornerRadius = CornerRadius(w * 0.28f))
        withTransform({ scale(1.5f, 1.5f, pivot = Offset(w / 2f, w / 2f)) }) { drawIconArt(w / 108f) }
    }
}

/** Ilustrácia (na svetlom pozadí): dokumenty sa ukladajú do priečinka. */
@Composable
fun FolderIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val paper = Color(0xFFFFF3E0)
        val edge = Color(0xFFFFCC80)
        val line = Color(0xFFFFB74D)
        drawCircle(Color(0xFFFB8C00).copy(alpha = 0.10f), radius = h * 0.48f, center = Offset(w / 2f, h * 0.52f))
        // zadná strana priečinka + záložka
        drawRoundRect(Color(0xFFEF6C00), Offset(w * 0.20f, h * 0.42f), Size(w * 0.60f, h * 0.46f), CornerRadius(h * 0.08f))
        drawRoundRect(Color(0xFFEF6C00), Offset(w * 0.20f, h * 0.33f), Size(w * 0.24f, h * 0.16f), CornerRadius(h * 0.05f))
        // dokumenty
        rotate(-8f, pivot = Offset(w * 0.42f, h * 0.5f)) {
            drawRoundRect(paper, Offset(w * 0.30f, h * 0.18f), Size(w * 0.20f, h * 0.42f), CornerRadius(h * 0.03f))
            drawRoundRect(edge, Offset(w * 0.30f, h * 0.18f), Size(w * 0.20f, h * 0.42f), CornerRadius(h * 0.03f), style = Stroke(width = 3f))
            listOf(0.28f, 0.36f, 0.44f).forEach { y ->
                drawRoundRect(line, Offset(w * 0.33f, h * y), Size(w * 0.14f, h * 0.03f), CornerRadius(h * 0.015f))
            }
        }
        rotate(7f, pivot = Offset(w * 0.58f, h * 0.5f)) {
            drawRoundRect(Color.White, Offset(w * 0.49f, h * 0.14f), Size(w * 0.20f, h * 0.44f), CornerRadius(h * 0.03f))
            drawRoundRect(edge, Offset(w * 0.49f, h * 0.14f), Size(w * 0.20f, h * 0.44f), CornerRadius(h * 0.03f), style = Stroke(width = 3f))
            listOf(0.24f, 0.32f, 0.40f).forEach { y ->
                drawRoundRect(line, Offset(w * 0.52f, h * y), Size(w * 0.14f, h * 0.03f), CornerRadius(h * 0.015f))
            }
        }
        // predná strana priečinka
        drawRoundRect(Color(0xFFFFA726), Offset(w * 0.20f, h * 0.52f), Size(w * 0.60f, h * 0.36f), CornerRadius(h * 0.08f))
        // fajka
        drawCircle(Color(0xFF2E9B4F), radius = h * 0.12f, center = Offset(w * 0.74f, h * 0.80f))
        val check = Path().apply {
            moveTo(w * 0.70f, h * 0.80f); lineTo(w * 0.73f, h * 0.84f); lineTo(w * 0.78f, h * 0.76f)
        }
        drawPath(check, Color.White, style = Stroke(width = h * 0.035f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // šípka
        drawLine(
            Color(0xFFFB8C00), Offset(w * 0.10f, h * 0.10f), Offset(w * 0.22f, h * 0.36f),
            strokeWidth = h * 0.025f, cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f)),
        )
        val head = Path().apply {
            moveTo(w * 0.17f, h * 0.33f); lineTo(w * 0.23f, h * 0.40f); lineTo(w * 0.26f, h * 0.31f)
        }
        drawPath(head, Color(0xFFFB8C00), style = Stroke(width = h * 0.025f, cap = StrokeCap.Round, join = StrokeJoin.Round))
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
        else -> CategoryStyle(Color(0xFF8D6E63), "📄")
    }
}
