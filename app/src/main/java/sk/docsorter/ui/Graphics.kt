package sk.docsorter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import sk.docsorter.domain.TextNormalizer

/** Tlmené farby kategórií. Slúžia len ako malý označovač pri názve kategórie. */
fun categoryColor(category: String?): Color {
    val c = TextNormalizer.normalize(category ?: "")
    return when {
        c.startsWith("financ") -> Color(0xFF3F7D58)
        c.startsWith("dane") -> Color(0xFFB0662A)
        c.startsWith("urad") || c.startsWith("stat") -> Color(0xFF4A5FA0)
        c.startsWith("osobn") -> Color(0xFF7E5A9B)
        c.startsWith("prac") -> Color(0xFF7A5C45)
        c.startsWith("byvan") -> Color(0xFF2F7F85)
        c.startsWith("poist") -> Color(0xFF3F78B5)
        c.startsWith("zdrav") -> Color(0xFFB04A4A)
        c.startsWith("vzdel") || c.startsWith("skol") -> Color(0xFF5E5AA6)
        c.startsWith("vozid") || c.startsWith("auto") -> Color(0xFF55646E)
        c.startsWith("zmluv") -> Color(0xFF2E7C7C)
        c.startsWith("nakup") || c.startsWith("zaruk") -> Color(0xFF9C4C72)
        else -> Color(0xFF8A8880)
    }
}

/** Obrys priečinka; pri `open` je jemne vyplnený. */
@Composable
fun FolderGlyph(tint: Color, modifier: Modifier = Modifier, open: Boolean = false) {
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val body = Path().apply {
            moveTo(w * 0.08f, h * 0.24f)
            lineTo(w * 0.38f, h * 0.24f)
            lineTo(w * 0.47f, h * 0.35f)
            lineTo(w * 0.92f, h * 0.35f)
            lineTo(w * 0.92f, h * 0.80f)
            lineTo(w * 0.08f, h * 0.80f)
            close()
        }
        if (open) drawPath(body, tint.copy(alpha = 0.16f))
        drawPath(body, tint, style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Obrys listu s ohnutým rohom a dvoma riadkami textu. */
@Composable
fun PageGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val sheet = Path().apply {
            moveTo(w * 0.22f, h * 0.10f)
            lineTo(w * 0.60f, h * 0.10f)
            lineTo(w * 0.80f, h * 0.30f)
            lineTo(w * 0.80f, h * 0.90f)
            lineTo(w * 0.22f, h * 0.90f)
            close()
        }
        val fold = Path().apply {
            moveTo(w * 0.60f, h * 0.10f)
            lineTo(w * 0.60f, h * 0.30f)
            lineTo(w * 0.80f, h * 0.30f)
        }
        val lines = Path().apply {
            moveTo(w * 0.34f, h * 0.55f); lineTo(w * 0.68f, h * 0.55f)
            moveTo(w * 0.34f, h * 0.72f); lineTo(w * 0.58f, h * 0.72f)
        }
        drawPath(sheet, tint, style = stroke)
        drawPath(fold, tint, style = stroke)
        drawPath(lines, tint, style = stroke)
    }
}

/** Šípka rozbalenia stromu: vpravo = zbalené, nadol = rozbalené. */
@Composable
fun ChevronGlyph(expanded: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(16.dp)) {
        val w = size.width
        val arrow = Path().apply {
            moveTo(w * 0.36f, w * 0.22f)
            lineTo(w * 0.66f, w * 0.50f)
            lineTo(w * 0.36f, w * 0.78f)
        }
        rotate(if (expanded) 90f else 0f, pivot = center) {
            drawPath(arrow, tint, style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}


import androidx.compose.ui.graphics.SolidColor

/** Oranžový odznak aplikácie pre úvodnú obrazovku a hlavičku (ladí s launcher ikonou). */
@Composable
fun AppMark(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val r = w * 0.28f
        drawRoundRect(
            brush = SolidColor(Color(0xFFE86A17)),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
            size = this.size,
        )
        val folderBack = Path().apply {
            moveTo(w * 0.24f, h * 0.42f)
            lineTo(w * 0.24f, h * 0.35f)
            lineTo(w * 0.42f, h * 0.35f)
            lineTo(w * 0.47f, h * 0.41f)
            lineTo(w * 0.76f, h * 0.41f)
            lineTo(w * 0.76f, h * 0.74f)
            lineTo(w * 0.24f, h * 0.74f)
            close()
        }
        drawPath(folderBack, Color(0xFFFFD3B0))
        val doc = Path().apply {
            moveTo(w * 0.34f, h * 0.24f)
            lineTo(w * 0.57f, h * 0.24f)
            lineTo(w * 0.66f, h * 0.33f)
            lineTo(w * 0.66f, h * 0.58f)
            lineTo(w * 0.34f, h * 0.58f)
            close()
        }
        drawPath(doc, Color.White)
        val folderFront = Path().apply {
            moveTo(w * 0.24f, h * 0.48f)
            lineTo(w * 0.76f, h * 0.48f)
            lineTo(w * 0.76f, h * 0.74f)
            lineTo(w * 0.24f, h * 0.74f)
            close()
        }
        drawPath(folderFront, Color(0xFFFFF5EC))
        drawCircle(
            color = Color(0xFFFFB74D),
            radius = w * 0.11f,
            center = androidx.compose.ui.geometry.Offset(w * 0.68f, h * 0.66f),
        )
        val check = Path().apply {
            moveTo(w * 0.625f, h * 0.665f)
            lineTo(w * 0.665f, h * 0.705f)
            lineTo(w * 0.735f, h * 0.625f)
        }
        drawPath(check, Color(0xFFB84B06), style = Stroke(width = w * 0.035f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
