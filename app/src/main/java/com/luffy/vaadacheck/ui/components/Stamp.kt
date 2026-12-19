package com.luffy.vaadacheck.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luffy.vaadacheck.core.Lang
import com.luffy.vaadacheck.core.Language
import com.luffy.vaadacheck.core.Status
import com.luffy.vaadacheck.core.word
import com.luffy.vaadacheck.ui.theme.Contradicted
import com.luffy.vaadacheck.ui.theme.LocalAnekFonts
import com.luffy.vaadacheck.ui.theme.NotFound
import com.luffy.vaadacheck.ui.theme.StampBlue
import com.luffy.vaadacheck.ui.theme.VaadaCheckTheme
import com.luffy.vaadacheck.ui.theme.Written

enum class StampIcon { CHECK, QUESTION, CROSS }

/** Word + icon + colour for each status: never colour alone (spec section 8). */
private fun Status.look(): Pair<StampIcon, Color> = when (this) {
    Status.WRITTEN -> StampIcon.CHECK to Written
    Status.NOT_FOUND -> StampIcon.QUESTION to NotFound
    Status.CONTRADICTED -> StampIcon.CROSS to Contradicted
}

/** True when the user turned on "Remove animations" (it sets the animator scale to 0). */
@Composable
fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

@Composable
fun StatusStamp(status: Status, modifier: Modifier = Modifier, tilt: Float = -4f, onLanded: () -> Unit = {}) {
    val (icon, color) = status.look()
    Stamp(status.word().uppercase(), color, modifier, icon, tilt, status.word(), onLanded)
}

/**
 * The rubber stamp: double border, tilted 3-6 degrees, heavy condensed letters.
 * It lands once with a 250 ms press. [onLanded] fires on impact (vibration hooks in here),
 * or at once when animations are removed.
 */
@Composable
fun Stamp(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: StampIcon? = null,
    tilt: Float = -4f,
    spokenLabel: String = text,
    onLanded: () -> Unit = {},
) {
    val reduceMotion = rememberReduceMotion()
    val press = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val landed by rememberUpdatedState(onLanded)
    LaunchedEffect(Unit) {
        if (!reduceMotion) press.animateTo(1f, tween(250, easing = FastOutLinearInEasing))
        landed()
    }

    // The stamp is a graphic: let it grow with system text, but not so far that a long word is cut off.
    val density = LocalDensity.current
    val fontSize = (30f * minOf(density.fontScale, 1.2f) / density.fontScale).sp
    val style = TextStyle(
        fontFamily = LocalAnekFonts.current.heavyCondensed,
        fontSize = fontSize,
        // Indian scripts have signs above and below the letters, and a top line that must not be pulled apart.
        lineHeight = fontSize * if (Language.current == Lang.EN) 1.05f else 1.3f,
        letterSpacing = if (Language.current == Lang.EN) 1.5.sp else 0.sp,
        fontSynthesis = FontSynthesis.None,
        color = color,
        textAlign = TextAlign.Center,
    )

    Box(
        modifier
            .wrapContentSize()
            .clearAndSetSemantics { contentDescription = spokenLabel }
            .graphicsLayer {
                rotationZ = tilt
                val p = press.value
                scaleX = 1.8f - 0.8f * p
                scaleY = 1.8f - 0.8f * p
                alpha = (p * 3f).coerceAtMost(1f)
            }
            .drawBehind { doubleBorder(color) }
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                StampGlyph(icon, color, Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(text, style = style)
        }
    }
}

private fun DrawScope.doubleBorder(color: Color) {
    val outer = 3.5.dp.toPx()
    val inner = 1.5.dp.toPx()
    val gap = 4.dp.toPx()
    val r = 6.dp.toPx()
    drawRoundRect(
        color, topLeft = Offset(outer / 2, outer / 2),
        size = Size(size.width - outer, size.height - outer),
        cornerRadius = CornerRadius(r), style = Stroke(outer),
    )
    val inset = outer + gap + inner / 2
    drawRoundRect(
        color, topLeft = Offset(inset, inset),
        size = Size(size.width - 2 * inset, size.height - 2 * inset),
        cornerRadius = CornerRadius(r / 2), style = Stroke(inner),
    )
}

@Composable
private fun StampGlyph(icon: StampIcon, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val stroke = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (icon) {
            StampIcon.CHECK -> drawPath(Path().apply {
                moveTo(w * 0.15f, w * 0.52f); lineTo(w * 0.40f, w * 0.77f); lineTo(w * 0.87f, w * 0.25f)
            }, color, style = stroke)
            StampIcon.CROSS -> {
                drawLine(color, Offset(w * 0.2f, w * 0.2f), Offset(w * 0.8f, w * 0.8f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.8f, w * 0.2f), Offset(w * 0.2f, w * 0.8f), stroke.width, StrokeCap.Round)
            }
            StampIcon.QUESTION -> {
                val r = w * 0.22f
                drawPath(Path().apply {
                    arcTo(Rect(Offset(w / 2, w * 0.33f), r), 180f, 270f, forceMoveTo = true)
                    lineTo(w / 2, w * 0.66f)
                }, color, style = stroke)
                drawCircle(color, radius = stroke.width * 0.6f, center = Offset(w / 2, w * 0.88f))
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 392)
@Composable
private fun StampsPreview() {
    VaadaCheckTheme {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            StatusStamp(Status.CONTRADICTED, tilt = -4f)
            StatusStamp(Status.NOT_FOUND, tilt = 3f)
            StatusStamp(Status.WRITTEN, tilt = -5f)
            Stamp("CHECK BEFORE\nYOU SIGN", StampBlue, tilt = -5f)
        }
    }
}
