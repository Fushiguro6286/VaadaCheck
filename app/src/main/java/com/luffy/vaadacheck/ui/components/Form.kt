package com.luffy.vaadacheck.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.ui.FormShape
import com.luffy.vaadacheck.ui.theme.FormBlue
import com.luffy.vaadacheck.ui.theme.LocalAnekFonts
import com.luffy.vaadacheck.ui.theme.Paper
import com.luffy.vaadacheck.ui.theme.RuleLine
import com.luffy.vaadacheck.ui.theme.StampBlue

/**
 * Written words sit on bank stationery: pale blue, thin border, punched holes down the left edge.
 * Only text from a paper gets this look, so "written" is never mistaken for "said" (spec section 8).
 */
fun Modifier.formPaper(): Modifier = this
    .background(FormBlue, FormShape)
    .border(1.dp, RuleLine, FormShape)
    .drawBehind {
        val step = 20.dp.toPx()
        val holes = (size.height / step).toInt()
        val first = (size.height - (holes - 1) * step) / 2
        repeat(holes) {
            val c = Offset(14.dp.toPx(), first + it * step)
            drawCircle(Paper, 4.dp.toPx(), c)
            drawCircle(RuleLine, 4.dp.toPx(), c, style = Stroke(1.dp.toPx()))
        }
    }
    .padding(start = 30.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)

/** The name at the top of every screen, next to a small version of the stamp in the app icon. */
@Composable
fun AppName() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Canvas(Modifier.size(28.dp)) {
        rotate(-6f) {
            val line = 2.2.dp.toPx()
            drawRoundRect(StampBlue, Offset(line, line), Size(size.width - 2 * line, size.height - 2 * line), CornerRadius(5.dp.toPx()), Stroke(line))
            val tick = Path().apply {
                moveTo(size.width * 0.28f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.68f)
                lineTo(size.width * 0.73f, size.height * 0.34f)
            }
            drawPath(tick, StampBlue, style = Stroke(2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
    Text(
        "VaadaCheck",
        style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalAnekFonts.current.heavyCondensed),
        color = StampBlue,
    )
}
