package app.naseem.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws whole widgets as bitmaps, ported from the original Naseem widgets (WidgetArt): a flat graphite card, a frosted panel behind
 * the time, and small art (arc, wave, route, quote mark). RemoteViews cannot draw these, so the card and its text are painted here and
 * shown as one image. The launcher previews are the original images of the same design.
 */
internal class Ink(val light: Boolean) {
    val base = if (light) 0xFFF2F2EE.toInt() else 0xFF111314.toInt()
    val fg = if (light) 0xFF0E1110.toInt() else 0xFFFFFFFF.toInt()
    val muted = if (light) 0xFF3A403E.toInt() else 0xFFD9DDDB.toInt()
    val bright = if (light) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
    fun a(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)
    val tint get() = if (light) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
}

internal enum class Art { NONE, ARC, WAVE, ROUTE, QUOTE }

internal class Sheet(val cv: Canvas, val w: Float, val h: Float, val u: Float, val ink: Ink) {
    private fun paint(size: Float, color: Int, bold: Boolean, align: Paint.Align) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size; this.color = color; textAlign = align
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    /** Draws one line, shrinking the text if it is wider than [maxWidth]. */
    fun text(s: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = true, align: Paint.Align = Paint.Align.LEFT, maxWidth: Float = w) {
        val p = paint(size, color, bold, align)
        val tw = p.measureText(s)
        if (tw > maxWidth && tw > 0f) p.textSize = size * maxWidth / tw
        cv.drawText(s, x, y, p)
    }

    /** Word-wrapped text, up to [maxLines] lines; returns the y of the line after the last one. */
    fun wrap(s: String, x: Float, y: Float, size: Float, color: Int, maxWidth: Float, maxLines: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT): Float {
        val p = paint(size, color, bold, align)
        val words = s.split(' ')
        var line = ""
        var yy = y
        var n = 0
        val lines = ArrayList<String>()
        for (wd in words) {
            val t = if (line.isEmpty()) wd else "$line $wd"
            if (p.measureText(t) <= maxWidth || line.isEmpty()) line = t else { lines += line; line = wd }
        }
        if (line.isNotEmpty()) lines += line
        val shown = lines.take(maxLines).toMutableList()
        if (lines.size > maxLines) shown[maxLines - 1] = shown[maxLines - 1].trimEnd() + "…"
        for (l in shown) { cv.drawText(l, x, yy, p); yy += size * 1.28f; n++ }
        return yy
    }

    fun stroke(width: Float, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; strokeWidth = width; this.color = color
    }

    fun handle(x: Float, y: Float, r: Float) {
        val g = Paint(Paint.ANTI_ALIAS_FLAG)
        g.shader = RadialGradient(x, y, r * 3.2f, ink.a(ink.bright, 0x40), ink.a(ink.bright, 0), Shader.TileMode.CLAMP)
        cv.drawCircle(x, y, r * 3.2f, g)
        cv.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
    }

    /** A half-ellipse track with the lit part up to [progress] and a handle: the day's path from Fajr to Isha. */
    fun arc(left: Float, right: Float, bottom: Float, height: Float, progress: Float) {
        val oval = RectF(left, bottom - height, right, bottom + height)
        cv.drawArc(oval, 180f, 180f, false, stroke(4f * u, ink.a(ink.tint, 0x2E)))
        val pr = progress.coerceIn(0f, 1f)
        if (pr > 0.004f) {
            cv.drawArc(oval, 180f, 180f * pr, false, stroke(8f * u, ink.a(ink.bright, 0x30)))
            cv.drawArc(oval, 180f, 180f * pr, false, stroke(4f * u, ink.bright))
        }
        val a = Math.toRadians(180.0 + 180.0 * pr)
        handle((left + right) / 2f + cos(a).toFloat() * (right - left) / 2f, bottom + sin(a).toFloat() * height, 5.5f * u)
    }

    fun wave(progress: Float) {
        val pr = progress.coerceIn(0f, 1f)
        val base = h * (0.90f - 0.20f * pr)
        val amp = h * 0.045f
        val fill = Path(); val edge = Path()
        var x = 0
        while (x <= w.toInt()) {
            val y = base + amp * sin(x / w * 6.2832f * 1.5f + 0.6f)
            if (x == 0) { fill.moveTo(0f, y); edge.moveTo(0f, y) } else { fill.lineTo(x.toFloat(), y); edge.lineTo(x.toFloat(), y) }
            x += 3
        }
        fill.lineTo(w, h); fill.lineTo(0f, h); fill.close()
        cv.drawPath(fill, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, base - amp, 0f, h, ink.a(ink.bright, 0x30), ink.a(ink.bright, 0x08), Shader.TileMode.CLAMP) })
        cv.drawPath(edge, stroke(2f * u, ink.a(ink.bright, 0xE0)))
        val mx = w * 0.5f
        val my = base + amp * sin(0.5f * 6.2832f * 1.5f + 0.6f)
        cv.drawLine(mx, my, mx, h, stroke(1.4f * u, ink.a(0xFFFFFFFF.toInt(), 0x70)))
        handle(mx, my, 4.5f * u)
    }

    fun route(progress: Float) {
        val pr = progress.coerceIn(0f, 1f)
        val x0 = w * 0.11f; val x1 = w * 0.89f; val y = h - 17f * u
        val hx = x0 + (x1 - x0) * pr
        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        var x = x0
        while (x <= x1) {
            dot.color = if (x <= hx) ink.a(ink.bright, 0xF0) else ink.a(0xFFFFFFFF.toInt(), 0x55)
            cv.drawCircle(x, y, 1.3f * u, dot)
            x += 7f * u
        }
        cv.drawCircle(x0, y, 3.2f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink.a(0xFFFFFFFF.toInt(), 0xCC) })
        cv.drawCircle(x1, y, 3.2f * u, stroke(1.4f * u, ink.a(0xFFFFFFFF.toInt(), 0xCC)))
        val cr = 8.5f * u
        val disc = Path().apply { addCircle(hx, y, cr, Path.Direction.CW) }
        val cut = Path().apply { addCircle(hx + cr * 0.45f, y - cr * 0.1f, cr * 0.85f, Path.Direction.CW) }
        cv.drawCircle(hx, y, cr * 2.6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(hx, y, cr * 2.6f, ink.a(ink.bright, 0x40), ink.a(ink.bright, 0), Shader.TileMode.CLAMP) })
        val moon = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        if (disc.op(cut, Path.Op.DIFFERENCE)) cv.drawPath(disc, moon) else cv.drawCircle(hx, y, cr * 0.7f, moon)
    }
}

internal object WidgetCanvas {
    private const val MAX_PIXELS = 300000f

    /** Paints the card (and optional frosted panel and art), then calls [content] to draw the text on top. */
    fun render(ctx: Context, wDp: Float, hDp: Float, light: Boolean, art: Art, progress: Float, panel: Boolean, content: (Sheet) -> Unit): Bitmap {
        val d = ctx.resources.displayMetrics.density
        val w = max(80f, wDp) * d
        val h = max(60f, hDp) * d
        val scale = min(1f, sqrt(MAX_PIXELS / (w * h)))
        val bw = max(1, Math.round(w * scale)); val bh = max(1, Math.round(h * scale))
        val u = d * scale
        val ink = Ink(light)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val r = min(bw, bh) * 0.22f
        val clip = Path().apply { addRoundRect(RectF(0f, 0f, bw.toFloat(), bh.toFloat()), r, r, Path.Direction.CW) }
        cv.save()
        cv.clipPath(clip)
        cv.drawRect(0f, 0f, bw.toFloat(), bh.toFloat(), Paint().apply { color = ink.base })
        val sheet = Sheet(cv, bw.toFloat(), bh.toFloat(), u, ink)
        if (panel) {
            val pr = RectF(bw - 168f * u, 12f * u, bw - 12f * u, 92f * u)
            cv.drawRoundRect(pr, 16f * u, 16f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink.a(ink.tint, if (light) 0x0C else 0x14) })
            cv.drawRoundRect(pr, 16f * u, 16f * u, sheet.stroke(max(1f, u), ink.a(ink.tint, 0x30)))
        }
        when (art) {
            Art.WAVE -> sheet.wave(progress)
            Art.ROUTE -> sheet.route(progress)
            Art.QUOTE -> {
                cv.drawRoundRect(RectF(14f * u, 26f * u, 18.5f * u, bh - 26f * u), 3f * u, 3f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink.bright })
                val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = min(bh * 1.1f, 120f * u); typeface = Typeface.SERIF; color = ink.a(ink.tint, if (light) 0x12 else 0x14) }
                cv.drawText("“", bw * 0.58f, bh * 0.72f, t)
            }
            else -> {}
        }
        content(sheet)
        cv.restore()
        val sw = max(1f, 1.2f * u)
        cv.drawRoundRect(RectF(sw / 2, sw / 2, bw - sw / 2, bh - sw / 2), r - sw / 2, r - sw / 2, sheet.stroke(sw, ink.a(ink.tint, if (light) 0x26 else 0x2A)))
        return bmp
    }
}
