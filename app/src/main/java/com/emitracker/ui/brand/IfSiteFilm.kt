package com.emitracker.ui.brand

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.emitracker.R
import com.emitracker.ui.Brand
import kotlin.math.min
import kotlin.math.pow

/*
 * "Fig. 02": the ifSite signature, in the editorial style of ifsite.in (paper ground, ink, a rust
 * pigment, Instrument Serif and Azeret Mono, square corners, hairlines). Every frame is a pure
 * function of time t on a 1600x900 stage, scaled to the view.
 *
 *   0.0 - 0.9 s  The plate: a hairline frame draws itself; mono captions type in.
 *   0.5 - 2.6 s  A loan's balance falls over 12 months; each month's tick fills as it is passed.
 *   2.4 - 3.4 s  "ifSite" rises in; the curve fades back into a texture.
 *   3.1 - 4.0 s  The last EMI, the rust dot at the end of the curve, arcs up and lands as the
 *                full stop of "ifSite." (as in the logo).
 *   3.8 - 5.0 s  "built to be used." is revealed in rust italic; "IFSITE.IN" types out.
 */

/** Instrument Serif, the display face of ifsite.in (SIL OFL; assets/licenses/InstrumentSerif-OFL.txt). */
val InstrumentSerif = FontFamily(
    Font(R.font.instrument_serif_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic),
)

/** Azeret Mono, the text face of ifsite.in (SIL OFL; assets/licenses/AzeretMono-OFL.txt). */
val AzeretMono = FontFamily(
    Font(R.font.azeret_mono, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
)

/** The ifsite.in palette. */
private object Ink {
    val Ground = Color(0xFFE7E3DA)
    val Ink = Color(0xFF1A1917)
    val Ink2 = Color(0xFF4A4741)
    val Pigment = Color(0xFF9B3418)
    val Hairline = Color(0x291A1917)
    val HairlineStrong = Color(0x521A1917)
}

private const val STAGE_W = 1600f
private const val STAGE_H = 900f
private const val END = 5.2f

/**
 * Plays the signature once each time [playKey] changes, then holds on its last frame. With Android's
 * "Remove animations" setting on, it shows the last frame straight away.
 */
@Composable
fun IfSiteLogoFilm(modifier: Modifier = Modifier, playKey: Any = Unit) {
    val context = LocalContext.current
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playKey) {
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (scale == 0f) {
            time.floatValue = END
        } else {
            time.floatValue = 0f
            val start = withFrameNanos { it }
            while (time.floatValue < END) {
                withFrameNanos { now -> time.floatValue = min(END, (now - start) / 1e9f) }
            }
        }
    }
    val measurer = rememberTextMeasurer(cacheSize = 32)
    Canvas(modifier.semantics { contentDescription = "${Brand.COMPANY_FULL}: built to be used. ${Brand.DISPLAY_URL}" }) {
        drawSignature(time, measurer)
    }
}

// ---------------------------------------------------------------------------------------------
// Timing

/** The site's own easing, cubic-bezier(.22, 1, .36, 1). */
private val Editorial = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private fun seg(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
private fun ed(t: Float, a: Float, b: Float) = Editorial.transform(seg(t, a, b))
private fun lerp(a: Float, b: Float, p: Float) = a + (b - a) * p

/** Characters of [text] typed by time t, starting at [a], [cps] characters a second. */
private fun typed(text: String, t: Float, a: Float, cps: Float) =
    text.take(((t - a) * cps).toInt().coerceIn(0, text.length))

// ---------------------------------------------------------------------------------------------
// Layout (stage units)

private const val FRAME = 40f
private const val CURVE_L = 150f
private const val CURVE_R = 1450f
private const val CURVE_TOP = 200f
private const val CURVE_BASE = 690f
private const val MONTHS = 12

/**
 * Balance left after [k] of [MONTHS] EMIs, as a share of the amount borrowed. The rate is steep (8% a
 * month) only so the curve reads as a curve at this size.
 */
private fun balance(k: Float): Float {
    val g = 1.08f
    return ((g.pow(MONTHS) - g.pow(k)) / (g.pow(MONTHS) - 1)).coerceIn(0f, 1f)
}

private fun curvePoint(k: Float) =
    Offset(lerp(CURVE_L, CURVE_R, k / MONTHS), lerp(CURVE_BASE, CURVE_TOP, balance(k)))

private val curvePath: Path by lazy {
    Path().apply {
        moveTo(curvePoint(0f).x, curvePoint(0f).y)
        var k = 0f
        while (k <= MONTHS) {
            val p = curvePoint(k)
            lineTo(p.x, p.y)
            k += 0.1f
        }
        val end = curvePoint(MONTHS.toFloat())
        lineTo(end.x, end.y)
    }
}

private val framePath: Path by lazy {
    Path().apply {
        moveTo(FRAME, FRAME)
        lineTo(STAGE_W - FRAME, FRAME)
        lineTo(STAGE_W - FRAME, STAGE_H - FRAME)
        lineTo(FRAME, STAGE_H - FRAME)
        close()
    }
}

/** Draws [fraction] of [path] from its start. */
private fun DrawScope.drawPartial(path: Path, fraction: Float, color: Color, width: Float) {
    if (fraction <= 0f) return
    val measure = PathMeasure().apply { setPath(path, false) }
    val part = Path()
    measure.getSegment(0f, measure.length * fraction.coerceAtMost(1f), part, true)
    drawPath(part, color, style = Stroke(width, cap = StrokeCap.Butt))
}

// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawSignature(time: State<Float>, measurer: TextMeasurer) {
    val t = time.value
    // Stage text sizes are in stage units; divide out density so the transform alone scales them.
    val unit = 1f / (density * fontScale)
    fun mono(size: Float, color: Color) = TextStyle(
        fontFamily = AzeretMono, fontWeight = FontWeight.Medium, fontSize = (size * unit).sp,
        letterSpacing = 0.16.em, color = color,
    )
    fun serif(size: Float, color: Color, italic: Boolean = false) = TextStyle(
        fontFamily = InstrumentSerif, fontSize = (size * unit).sp, letterSpacing = (-0.015).em, color = color,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    )

    val scale = min(size.width / STAGE_W, size.height / STAGE_H)
    val offset = Offset((size.width - STAGE_W * scale) / 2, (size.height - STAGE_H * scale) / 2)
    drawRect(Ink.Ground)
    withTransform({
        translate(offset.x, offset.y)
        scale(scale, scale, Offset.Zero)
    }) {
        // 1. The plate: frame and captions.
        drawPartial(framePath, ed(t, 0f, 0.9f), Ink.HairlineStrong, 2f)
        // Text is measured first and drawn from its layout: drawing a string straight onto the
        // scaled canvas would wrap it to the view's unscaled width.
        fun text(value: String, style: TextStyle, at: Offset, alpha: Float = 1f) {
            if (value.isNotEmpty()) drawText(measurer.measure(value, style, softWrap = false), topLeft = at, alpha = alpha)
        }
        text(typed("FIG. 02 — BASED IN ASSAM, INDIA", t, 0.25f, 40f), mono(24f, Ink.Ink2), Offset(FRAME + 44f, FRAME + 34f))
        val rightText = "EMI TRACKER"
        val rightW = measurer.measure(rightText, mono(24f, Ink.Ink2), softWrap = false).size.width
        text(typed(rightText, t, 0.45f, 24f), mono(24f, Ink.Ink2), Offset(STAGE_W - FRAME - 44f - rightW, FRAME + 34f))

        // 2. The balance curve and its 12 months. It fades back once the wordmark arrives.
        val draw = ed(t, 0.5f, 2.6f)
        val fade = lerp(1f, 0.1f, ed(t, 2.4f, 3.4f))
        drawLine(Ink.Hairline, Offset(CURVE_L, CURVE_BASE + 40f), Offset(CURVE_R, CURVE_BASE + 40f), 2f, alpha = seg(t, 0.4f, 0.8f))
        for (m in 1..MONTHS) {
            val x = lerp(CURVE_L, CURVE_R, m.toFloat() / MONTHS)
            val passed = draw * MONTHS >= m - 0.001f
            val y = CURVE_BASE + 40f
            if (passed) {
                drawRect(Ink.Ink.copy(alpha = fade), Offset(x - 5f, y - 5f), Size(10f, 10f))
            } else {
                drawLine(Ink.HairlineStrong, Offset(x, y - 8f), Offset(x, y + 8f), 2f, alpha = seg(t, 0.4f, 0.8f))
            }
        }
        drawPartial(curvePath, draw, Ink.Ink.copy(alpha = fade), 3f)

        // 3. The wordmark, rising out of a mask.
        val word = measurer.measure("ifSite", serif(280f, Ink.Ink), softWrap = false)
        val wordW = word.size.width.toFloat()
        val dotR = 17f
        val wordLeft = (STAGE_W - (wordW + dotR * 3)) / 2
        val wordTop = 250f
        val rise = ed(t, 2.4f, 3.4f)
        clipRect(0f, 0f, STAGE_W, wordTop + word.size.height - 40f) {
            drawText(word, topLeft = Offset(wordLeft, wordTop + lerp(110f, 0f, rise)), alpha = rise)
        }

        // 4. The last EMI: the rust dot leaves the end of the curve and lands as the full stop.
        val baseline = wordTop + word.firstBaseline
        val landing = Offset(wordLeft + wordW + dotR * 1.6f, baseline - dotR)
        val start = curvePoint(MONTHS.toFloat())
        val fly = ed(t, 3.1f, 4.0f)
        val dotAlpha = seg(t, 2.45f, 2.65f)
        if (dotAlpha > 0f) {
            val control = Offset((start.x + landing.x) / 2 + 120f, min(start.y, landing.y) - 280f)
            val u = 1 - fly
            val pos = Offset(
                u * u * start.x + 2 * u * fly * control.x + fly * fly * landing.x,
                u * u * start.y + 2 * u * fly * control.y + fly * fly * landing.y,
            )
            // A small squash as it lands.
            val squash = 1f + 0.35f * seg(t, 3.95f, 4.05f) * (1 - seg(t, 4.05f, 4.35f))
            withTransform({ scale(squash, 1f / squash, pos) }) {
                drawCircle(Ink.Pigment, dotR, pos, alpha = dotAlpha)
            }
        }

        // 5. The line, and the address typing out with a cursor.
        val line = measurer.measure("built to be used.", serif(84f, Ink.Pigment, italic = true), softWrap = false)
        val lineLeft = (STAGE_W - line.size.width) / 2
        val lineTop = wordTop + word.size.height - 30f
        val reveal = ed(t, 3.8f, 4.7f)
        clipRect(lineLeft - 10f, lineTop, lineLeft + (line.size.width + 20f) * reveal, lineTop + line.size.height + 10f) {
            drawText(line, topLeft = Offset(lineLeft, lineTop))
        }
        val url = "IFSITE.IN"
        val urlStyle = mono(28f, Ink.Ink)
        val urlW = measurer.measure(url, urlStyle, softWrap = false).size.width
        val urlPos = Offset(STAGE_W - FRAME - 44f - urlW, STAGE_H - FRAME - 72f)
        val urlTyped = typed(url, t, 4.2f, 14f)
        text(urlTyped, urlStyle, urlPos)
        // The cursor blinks while typing and for a moment after, then the frame holds still.
        if (t in 4.1f..5.1f && ((t * 2.5f).toInt() % 2 == 0)) {
            val typedW = if (urlTyped.isEmpty()) 0 else measurer.measure(urlTyped, urlStyle, softWrap = false).size.width
            drawRect(Ink.Pigment, Offset(urlPos.x + typedW + 6f, urlPos.y + 6f), Size(16f, 30f))
        }
    }
}
