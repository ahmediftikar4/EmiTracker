package com.emitracker.ui.brand

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import com.emitracker.ui.Brand
import com.emitracker.ui.components.SpaceGrotesk
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The ifSite logo film, rebuilt natively from its Motion source ("Code compile": lines of code race
 * past, then squeeze down into the finished badge). Like the original, every frame is a pure function
 * of time t, laid out on the film's 1920x1080 stage and scaled to the view.
 *
 *   0.0 - 3.5 s  Code rush: `npm run build` types out, columns of code race up a terminal panel.
 *   3.5 - 6.5 s  Compile: the panel squeezes into the lime pill while a build bar fills.
 *   6.5 - 10  s  The badge: brackets snap in, "ifSite" drops in letter by letter, "Consulting" and
 *                "ifsite.in" slide in, and the badge breathes.
 */

/** What to play: the whole film, or just the badge reveal (for the launch screen). */
enum class FilmCut(val start: Float, val end: Float) {
    Full(0f, 10f),
    Badge(BADGE_START, BADGE_START + 2.0f),
}

private const val RUSH_END = 3.5f
private const val COMPILE_END = 6.5f
private const val BADGE_START = COMPILE_END

/** Colours of the stage. The film's own are [Light]; [onDark] keeps the badge but sits on the app's dark background. */
data class FilmPalette(val ground: Color, val main: Color, val second: Color, val accent: Color, val url: Color, val dot: Color) {
    companion object {
        val Light = FilmPalette(
            ground = Color(0xFFF5F7F2),
            main = Brand.Slate,
            second = Color(0xFF1E2830),
            accent = Brand.Lime,
            url = Brand.Slate,
            dot = Brand.Slate.copy(alpha = 0.16f),
        )

        fun onDark(background: Color, text: Color) = Light.copy(
            ground = background,
            url = text,
            dot = text.copy(alpha = 0.07f),
        )
    }
}

/**
 * Plays the film once each time [playKey] changes, then holds on its last frame. [viewport] is the
 * part of the 1920x1080 stage to show (the badge cut zooms in on the pill).
 */
@Composable
fun IfSiteLogoFilm(
    modifier: Modifier = Modifier,
    cut: FilmCut = FilmCut.Full,
    palette: FilmPalette = FilmPalette.Light,
    viewport: Rect = Rect(0f, 0f, 1920f, 1080f),
    drawGround: Boolean = true,
    playKey: Any = Unit,
    onFinished: () -> Unit = {},
) {
    val context = LocalContext.current
    val time = remember { mutableFloatStateOf(cut.start) }
    LaunchedEffect(playKey, cut) {
        // "Remove animations" in Android settings: show the finished logo straight away.
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (scale == 0f) {
            time.floatValue = cut.end
        } else {
            time.floatValue = cut.start
            val startNanos = withFrameNanos { it }
            while (time.floatValue < cut.end) {
                withFrameNanos { now -> time.floatValue = min(cut.end, cut.start + (now - startNanos) / 1e9f) }
            }
        }
        onFinished()
    }
    val measurer = rememberTextMeasurer(cacheSize = 64)
    Canvas(modifier.semantics { contentDescription = "${Brand.COMPANY_FULL} logo animation" }) {
        drawFilm(time, measurer, palette, viewport, drawGround)
    }
}

// ---------------------------------------------------------------------------------------------
// Timing helpers, as in the film's kit.

private fun clamp01(x: Float) = x.coerceIn(0f, 1f)
private fun seg(t: Float, a: Float, b: Float) = clamp01((t - a) / (b - a))
private fun lerpF(a: Float, b: Float, p: Float) = a + (b - a) * p
private fun eo(x: Float) = 1 - (1 - x).pow(3)
private fun ei(x: Float) = x * x * x
private fun eio(x: Float) = if (x < 0.5f) 4 * x * x * x else 1 - (-2 * x + 2).pow(3) / 2

/** Ease-out with overshoot [s] ("back"). */
private fun eob(x: Float, s: Float): Float {
    val u = x - 1
    return 1 + (s + 1) * u * u * u + s * u * u
}

private fun breathe(t: Float, amp: Float, period: Float) = 1 + amp * sin(2 * PI.toFloat() * t / period)

// ---------------------------------------------------------------------------------------------

private val SNIPPETS = listOf(
    "const site = new IfSite({ city: 'Guwahati' });",
    "site.use(fullStack()).use(aiData());",
    "site.use(security({ audit: true }));",
    "export async function deploy(app) {",
    "  await app.build({ target: 'web' });",
    "  await app.test({ coverage: 0.95 });",
    "  return app.ship();",
    "}",
    "// clean code, shipped on time",
    "model.train(dataset, { epochs: 12 });",
    "firewall.allow('https').deny('*');",
    "const team = ['web', 'data', 'security'];",
    "app.route('/contact', sendBrief);",
    "if (idea) site.build(idea);",
    "for (const page of pages) render(page);",
    "android.release({ track: 'beta' });",
    "db.migrate().then(seed);",
    "logger.info('build ok');",
)
private const val LINES = 40
private const val LINE_H = 33f

/** Three columns of 40 snippet indices, fixed by a seeded generator like the film's. */
private val COLUMNS: List<List<Int>> = run {
    var seed = 11L
    fun next(): Float {
        seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
        return seed / 2147483648f
    }
    List(3) { List(LINES) { floor(next() * SNIPPETS.size).toInt() } }
}

private fun codeOffset(t: Float): Float {
    val x = max(0f, t)
    return 40 * x + 30 * x * x * x
}

private const val PROMPT = "~/ifsite $ npm run build"

// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawFilm(time: State<Float>, measurer: TextMeasurer, pal: FilmPalette, viewport: Rect, drawGround: Boolean) {
    val t = time.value
    val s = min(size.width / viewport.width, size.height / viewport.height)
    val dx = (size.width - viewport.width * s) / 2 - viewport.left * s
    val dy = (size.height - viewport.height * s) / 2 - viewport.top * s
    val stage = Stage(this, measurer, s, dx, dy, pal)
    if (drawGround) drawRect(pal.ground)
    when {
        t < RUSH_END -> stage.rush(t)
        t < COMPILE_END -> stage.compile(t - RUSH_END)
        else -> stage.badge(t - BADGE_START)
    }
}

/** Draws in film coordinates (1920x1080), mapped to the view by scale [s] and offset ([ox], [oy]). */
private class Stage(
    val d: DrawScope,
    val measurer: TextMeasurer,
    val s: Float,
    val ox: Float,
    val oy: Float,
    val pal: FilmPalette,
) {
    fun x(v: Float) = ox + v * s
    fun y(v: Float) = oy + v * s
    fun len(v: Float) = v * s

    private val panelFill = lerp(pal.ground, pal.second, 0.06f)
    private val panelBorder = lerp(pal.ground, pal.main, 0.18f)
    private val codeColor = lerp(pal.ground, pal.main, 0.72f)
    private val trackColor = lerp(pal.ground, pal.main, 0.14f)

    /** A text style [px] film pixels tall, with CSS `line-height: 1` (glyphs centred in a box of that height). */
    fun style(px: Float, family: FontFamily, weight: FontWeight, color: Color, spacing: Float = 0f): TextStyle {
        val sp = with(d) { len(px).toSp() }
        return TextStyle(
            fontFamily = family,
            fontWeight = weight,
            fontSize = sp,
            letterSpacing = spacing.em,
            color = color,
            lineHeight = sp,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
    }

    fun text(value: String, st: TextStyle): TextLayoutResult =
        measurer.measure(value, st, overflow = TextOverflow.Visible, softWrap = false)

    // --- shared pieces ---------------------------------------------------------------------

    fun dots(shiftY: Float) {
        val pts = ArrayList<Offset>()
        val step = 48f
        val start = (shiftY % step) - step
        var yy = start + 24
        while (yy < 1080 + step) {
            var xx = 24f
            while (xx < 1920) {
                pts += Offset(x(xx), y(yy)); xx += step
            }
            yy += step
        }
        d.drawPoints(pts, PointMode.Points, pal.dot, strokeWidth = len(4f), cap = StrokeCap.Round)
    }

    fun shadow(rect: RoundRect) {
        // A soft lift, as the film's box-shadow: a few widening translucent layers.
        for (i in 1..4) {
            val grow = len(6f * i)
            val down = len(8f * i)
            val r = rect.topLeftCornerRadius.x + grow
            d.drawRoundRect(
                Color.Black.copy(alpha = 0.025f),
                Offset(rect.left - grow, rect.top - grow + down),
                Size(rect.width + 2 * grow, rect.height + 2 * grow),
                CornerRadius(r, r),
            )
        }
    }

    fun prompt(chars: Int, shiftY: Float, alpha: Float, caretAlpha: Float) {
        val st = style(34f, FontFamily.Monospace, FontWeight.Bold, pal.main)
        val shown = PROMPT.take(chars)
        val layout = text(shown, st)
        d.drawText(layout, topLeft = Offset(x(120f), y(72f + shiftY)), alpha = alpha)
        if (caretAlpha > 0f) {
            d.drawRect(
                pal.main.copy(alpha = caretAlpha * alpha),
                Offset(x(120f) + layout.size.width + len(6f), y(72f + shiftY + 4f)),
                Size(len(18f), len(40f)),
            )
        }
    }

    /** The terminal panel with its scrolling code, at [rect] (film coords), scaled by [sx]/[sy] about its centre. */
    fun panel(rect: Rect, radius: Float, border: Float, sx: Float, sy: Float, codeT: Float, codeAlpha: Float, limeAlpha: Float, lift: Boolean) {
        val r = Rect(x(rect.left), y(rect.top), x(rect.right), y(rect.bottom))
        val rr = RoundRect(r, CornerRadius(len(radius)))
        d.withTransform({ scale(sx, sy, r.center) }) {
            if (lift) shadow(rr)
            drawRoundRect(panelFill, r.topLeft, r.size, CornerRadius(len(radius)))
            val clip = Path().apply { addRoundRect(rr) }
            clipPath(clip) {
                if (codeAlpha > 0f) codeColumns(rect, codeT, codeAlpha)
                if (limeAlpha > 0f) drawRect(pal.accent.copy(alpha = limeAlpha), r.topLeft, r.size)
            }
            if (border > 0f) {
                drawRoundRect(
                    panelBorder,
                    Offset(r.left + len(border) / 2, r.top + len(border) / 2),
                    Size(r.width - len(border), r.height - len(border)),
                    CornerRadius(len(radius)),
                    style = Stroke(len(border)),
                )
            }
        }
    }

    private fun DrawScope.codeColumns(panel: Rect, t: Float, alpha: Float) {
        val st = style(22f, FontFamily.Monospace, FontWeight.Normal, codeColor)
        val hiSt = st.copy(color = pal.main)
        val speeds = floatArrayOf(1f, 1.3f, 0.8f)
        val loop = LINES * LINE_H
        for (c in 0 until 3) {
            val colLeft = panel.left + 48 + c * 560
            val scroll = (codeOffset(t) * speeds[c] + 24 + c * 420) % loop
            val colClip = Rect(x(colLeft), y(panel.top), x(colLeft + 500), y(panel.bottom))
            clipPath(Path().apply { addRect(colClip) }) {
                val first = floor(scroll / LINE_H).toInt()
                val visible = (panel.height / LINE_H).toInt() + 2
                for (k in 0 until visible) {
                    val i = first + k
                    val lineTop = panel.top + i * LINE_H - scroll
                    if (lineTop > panel.bottom) break
                    val snippet = SNIPPETS[COLUMNS[c][i % LINES]]
                    val hi = snippet.startsWith("if (")
                    val layout = text(snippet, if (hi) hiSt else st)
                    val top = y(lineTop + (LINE_H - 22f) / 2)
                    if (hi) {
                        drawRoundRect(
                            pal.accent.copy(alpha = alpha),
                            Offset(x(colLeft - 8), y(lineTop + 1)),
                            Size(layout.size.width + len(16f), len(LINE_H - 2)),
                            CornerRadius(len(6f)),
                        )
                    }
                    drawText(layout, topLeft = Offset(x(colLeft), top), alpha = alpha)
                }
            }
        }
    }

    // --- scenes ----------------------------------------------------------------------------

    fun rush(t: Float) {
        dots(-12 * t)
        val chars = 11 + floor(clamp01(seg(t, 0.15f, 0.75f)) * 13).toInt()
        val typing = t > 0.15f && t < 0.75f
        val caret = when {
            t > 0.95f -> 0f
            typing -> 1f
            floor(t / 0.53f).toInt() % 2 == 1 -> 0.2f
            else -> 1f
        }
        val codeT = t - 0.8f
        val speed = 40 + 90 * max(0f, codeT) * max(0f, codeT)
        val codeAlpha = lerpF(1f, 0.72f, clamp01((speed - 200) / 900))
        val grow = lerpF(1f, 1.015f, eio(seg(t, 0f, 3.5f)))
        panel(Rect(120f, 170f, 1800f, 1010f), 28f, 2f, grow, grow, codeT, codeAlpha, 0f, lift = true)
        prompt(chars, -6 * eo(seg(t, 0.8f, 1.1f)), 1f, caret)
    }

    fun compile(t: Float) {
        dots(-42 - 12 * t)
        prompt(PROMPT.length, -6f, 1 - eo(seg(t, 0.2f, 0.6f)), 0f)
        val codeAlpha = 0.72f * (1 - eo(seg(t, 0.5f, 1.2f)))
        val p = eio(seg(t, 0.45f, 1.5f))
        val left = lerpF(120f, 510f, p)
        val top = lerpF(170f, 380f, p)
        val w = lerpF(1680f, 900f, p)
        val h = lerpF(840f, 320f, p)
        val ant = sin(PI.toFloat() * seg(t, 0.15f, 0.55f)) * 0.022f
        val sq = seg(t, 1.5f, 2.1f)
        val dec = sin(PI.toFloat() * 2 * sq) * (1 - sq) * 0.06f
        val base = lerpF(1.015f, 1f, seg(t, 0.45f, 1.5f)) + ant
        panel(
            Rect(left, top, left + w, top + h),
            radius = lerpF(28f, 72f, p),
            border = lerpF(2f, 0f, seg(t, 0.8f, 1.4f)),
            sx = base * (1 + dec),
            sy = base * (1 - dec),
            codeT = 2.7f + t,
            codeAlpha = codeAlpha,
            limeAlpha = eio(seg(t, 0.7f, 1.45f)),
            lift = true,
        )
        val barAlpha = eo(seg(t, 0.25f, 0.6f)) * (1 - ei(seg(t, 2.4f, 2.9f)))
        if (barAlpha > 0f) {
            val fill = eio(seg(t, 0.3f, 1.9f))
            d.drawRoundRect(trackColor.copy(alpha = barAlpha), Offset(x(760f), y(776f)), Size(len(400f), len(12f)), CornerRadius(len(6f)))
            d.drawRoundRect(pal.main.copy(alpha = barAlpha), Offset(x(760f), y(776f)), Size(len(400f * fill), len(12f)), CornerRadius(len(6f)))
            val label = if (t < 1.9f) "building ${lerpF(12f, 100f, fill).roundToInt()}%" else "build ok"
            val layout = text(label, style(28f, FontFamily.Monospace, FontWeight.Normal, pal.main))
            d.drawText(
                layout,
                topLeft = Offset(x(960f) - layout.size.width / 2f, y(812f + 8 * ei(seg(t, 2.4f, 2.9f)))),
                alpha = barAlpha,
            )
        }
    }

    fun badge(t: Float) {
        dots(-78 - 12 * t)
        val b = 1 + (breathe(t, 0.008f, 3.2f) - 1) * eio(seg(t, 1.2f, 2.2f))
        d.withTransform({ scale(b, b, Offset(x(960f), y(540f))) }) {
            // The pill.
            val pill = RoundRect(Rect(x(510f), y(380f), x(1410f), y(700f)), CornerRadius(len(72f)))
            shadow(pill)
            drawRoundRect(pal.accent, pill.topLeft(), pill.size(), CornerRadius(len(72f)))

            // Brackets: snap in from the sides with overshoot, growing from their middle.
            val sy = eo(seg(t, 0f, 0.3f))
            val part = eob(seg(t, 0.15f, 0.65f), 1.7f)
            bracket(left = true, shift = lerpF(248f, 0f, part), sy = sy)
            bracket(left = false, shift = lerpF(-248f, 0f, part), sy = sy)

            // "ifSite", letter by letter.
            val wordStyle = style(118f, SpaceGrotesk, FontWeight.Bold, pal.main, -0.04f)
            val word = text(Brand.COMPANY, wordStyle)
            val wordLeft = x(960f) - word.size.width / 2f
            Brand.COMPANY.forEachIndexed { i, ch ->
                val a = 0.45f + i * 0.07f
                val alpha = eo(seg(t, a, a + 0.18f))
                if (alpha <= 0f) return@forEachIndexed
                val drop = lerpF(-70f, 0f, eob(seg(t, a, a + 0.42f), 1.6f))
                val letter = text(ch.toString(), wordStyle)
                val box = word.getBoundingBox(i)
                drawText(letter, topLeft = Offset(wordLeft + box.left, y(451f + drop)), alpha = alpha)
            }

            // "Consulting", right-aligned under the word, sliding in from the right.
            fadeFromRight("Consulting", style(46f, SpaceGrotesk, FontWeight.Medium, pal.main, -0.02f), t, 1.0f, 22f, rightEdge = 1105f, top = 563f)
        }
        // The web address under the badge.
        val urlStyle = style(44f, SpaceGrotesk, FontWeight.Medium, pal.url)
        val urlHalfWidth = text(Brand.DISPLAY_URL, urlStyle).size.width / (2 * s)
        fadeFromRight(Brand.DISPLAY_URL, urlStyle, t, 1.35f, 26f, rightEdge = 960f + urlHalfWidth, top = 770f)
    }

    private fun DrawScope.bracket(left: Boolean, shift: Float, sy: Float) {
        // Path from the film's SVG (viewBox placed at 360, 380), mirrored for the right bracket.
        val path = Path()
        val pts = if (left) {
            listOf(331f to 86f, 373f to 86f, 373f to 116f, 363f to 116f, 363f to 204f, 373f to 204f, 373f to 234f, 331f to 234f)
        } else {
            listOf(869f to 86f, 827f to 86f, 827f to 116f, 837f to 116f, 837f to 204f, 827f to 204f, 827f to 234f, 869f to 234f)
        }
        pts.forEachIndexed { i, (px, py) ->
            val fx = x(360f + px + shift)
            val fy = y(380f + 160f + (py - 160f) * sy)
            if (i == 0) path.moveTo(fx, fy) else path.lineTo(fx, fy)
        }
        path.close()
        drawPath(path, pal.main)
    }

    private fun fadeFromRight(value: String, st: TextStyle, t: Float, start: Float, dxPx: Float, rightEdge: Float, top: Float) {
        val p = eo(seg(t, start, start + 0.6f))
        if (p <= 0f) return
        val layout = text(value, st)
        val left = x(rightEdge) - layout.size.width + len(dxPx * (1 - p))
        d.drawText(layout, topLeft = Offset(left, y(top)), alpha = p)
    }

    private fun RoundRect.topLeft() = Offset(left, top)
    private fun RoundRect.size() = Size(width, height)
}
