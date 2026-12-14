package com.marcofabbrini.teslachargecost.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.marcofabbrini.teslachargecost.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Disegna i widget come immagini, nello stile di marcofabbrini.com: fondo blu notte, batteria a segmenti
 * (rosso -> verde) con fulmine in ricarica, richiami azzurri luminosi con le pressioni accanto alle ruote.
 */
object WidgetRenderer {
    internal val BG1 = Color.rgb(13, 20, 34)
    internal val BG2 = Color.rgb(5, 8, 14)
    internal val TEXT = Color.rgb(238, 243, 248)
    internal val DIM = Color.rgb(143, 161, 179)
    internal val ICE = Color.rgb(201, 232, 249)
    internal val RING = Color.rgb(223, 241, 255)
    internal val GLOW = Color.rgb(120, 200, 255)
    internal val DANGER = Color.rgb(255, 131, 142)
    internal val TEAL = Color.rgb(92, 196, 181)
    internal val ACCENT = Color.rgb(231, 167, 101)

    private var car: Bitmap? = null
    private fun carBitmap(ctx: Context): Bitmap? {
        if (car == null) car = runCatching { BitmapFactory.decodeResource(ctx.resources, R.drawable.widget_car) }.getOrNull()
        return car
    }
    private fun tesla(ctx: Context): Typeface = runCatching { ctx.resources.getFont(R.font.tesla_title) }.getOrNull() ?: font(ctx, true)
    internal fun font(ctx: Context, bold: Boolean): Typeface =
        runCatching { ctx.resources.getFont(if (bold) R.font.encode_sans_expanded_semibold else R.font.encode_sans_expanded_regular) }.getOrNull()
            ?: Typeface.create("sans-serif-condensed", if (bold) Typeface.BOLD else Typeface.NORMAL)

    /** Conversione HSL -> colore (h in gradi, s e l da 0 a 1) */
    fun hsl(h: Float, s: Float, l: Float): Int {
        val c = (1 - kotlin.math.abs(2 * l - 1)) * s
        val hp = (h % 360) / 60f
        val x = c * (1 - kotlin.math.abs(hp % 2 - 1))
        val (r1, g1, b1) = when {
            hp < 1 -> Triple(c, x, 0f); hp < 2 -> Triple(x, c, 0f); hp < 3 -> Triple(0f, c, x)
            hp < 4 -> Triple(0f, x, c); hp < 5 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
        }
        val m = l - c / 2
        return Color.rgb(((r1 + m) * 255).roundToInt(), ((g1 + m) * 255).roundToInt(), ((b1 + m) * 255).roundToInt())
    }

    /**
     * Colori della carica per fascia, come MF.batteriaSvg del sito (sezione Auto): rosso fino al 20%, arancione fino al 50%,
     * giallo fino all'80%, verde oltre. Restituisce [scuro, chiaro, tinta].
     */
    fun batColori(soc: Int?): IntArray {
        val p = (soc ?: 0).coerceIn(0, 100)
        val h = when { p <= 20 -> 356f; p <= 50 -> 28f; p <= 80 -> 50f; else -> 112f }
        val s = when { p <= 20 -> .82f; p <= 80 -> .95f; else -> .70f }
        return intArrayOf(hsl(h, s, .42f), hsl(h, s, .58f), hsl(h, s, .56f))
    }
    /** Colore della percentuale (con il suo alone), lo stesso della batteria */
    fun socColor(soc: Int?): Int = batColori(soc)[2]

    internal fun fondo(c: Canvas, w: Float, h: Float, r: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w * .4f, h, Color.rgb(8, 10, 14), Color.BLACK, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(0f, 0f, w, h), r, r, p)
        p.shader = RadialGradient(w * .85f, h * 1.1f, w * .7f, Color.argb(26, 140, 190, 230), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(0f, 0f, w, h), r, r, p)
        val b = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = max(1.5f, w / 400f); color = Color.argb(40, 201, 232, 249) }
        c.drawRoundRect(RectF(1f, 1f, w - 1f, h - 1f), r, r, b)
    }

    /**
     * Batteria come sul sito (MF.batteriaSvg): involucro bianco arrotondato (rosso fino al 20%), polo attaccato,
     * dieci tacche dritte da 10% ritagliate sulla forma dell'involucro, colore per fascia con alone, fulmine acceso in ricarica.
     * Geometria su 200 x 100, come il viewBox del sito; il limite di carica si scrive sotto, nella didascalia.
     */
    @Suppress("UNUSED_PARAMETER")
    fun batteria(c: Canvas, x: Float, y: Float, w: Float, soc: Int?, limite: Int?, inCarica: Boolean) {
        val s = w / 200f
        fun r(l: Float, t: Float, rr: Float, b: Float) = RectF(x + l * s, y + t * s, x + rr * s, y + b * s)
        val pct = (soc ?: 0).coerceIn(0, 100)
        val col = batColori(soc)
        // involucro
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.FILL; p.color = Color.argb(184, 5, 8, 14)
        c.drawRoundRect(r(8f, 16f, 164f, 84f), 20 * s, 20 * s, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 5 * s; p.color = if (pct <= 20) DANGER else Color.rgb(233, 238, 243)
        p.setShadowLayer(6 * s, 0f, 0f, Color.argb(64, 233, 238, 243))
        c.drawRoundRect(r(8f, 16f, 164f, 84f), 20 * s, 20 * s, p)
        // polo positivo attaccato all'involucro, stondato solo sul lato esterno
        val cap = Path().apply {
            moveTo(x + 166 * s, y + 37 * s); lineTo(x + 174 * s, y + 37 * s)
            quadTo(x + 178 * s, y + 37 * s, x + 178 * s, y + 41 * s); lineTo(x + 178 * s, y + 59 * s)
            quadTo(x + 178 * s, y + 63 * s, x + 174 * s, y + 63 * s); lineTo(x + 166 * s, y + 63 * s); close()
        }
        c.drawPath(cap, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(215, 221, 228) })
        // dieci tacche (10% ciascuna): piena se la carica arriva almeno a metà della tacca, la prima accesa se c'è carica
        val x0 = 14f; val y0 = 22f; val hh = 56f; val g = 3f; val ww = (144f - 9 * g) / 10f
        c.save()
        c.clipPath(Path().apply { addRoundRect(r(x0, y0, x0 + 144f, y0 + hh), 14 * s, 14 * s, Path.Direction.CW) })
        val slot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(9, 255, 255, 255) }
        val slotB = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2 * s; strokeJoin = Paint.Join.ROUND; color = Color.argb(18, 255, 255, 255) }
        val seg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, y + (y0 + hh) * s, 0f, y + y0 * s, col[0], col[1], Shader.TileMode.CLAMP)
            setShadowLayer(2.4f * s, 0f, 0f, col[1])
        }
        val segB = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1 * s; strokeJoin = Paint.Join.ROUND; color = col[1] }
        for (i in 0 until 10) {
            val sx = x0 + i * (ww + g)
            val rr = r(sx, y0, sx + ww, y0 + hh)
            c.drawRoundRect(rr, 1.5f * s, 1.5f * s, slot); c.drawRoundRect(rr, 1.5f * s, 1.5f * s, slotB)
            if (pct >= i * 10 + 5 || (i == 0 && pct > 0)) { c.drawRoundRect(rr, 1.5f * s, 1.5f * s, seg); c.drawRoundRect(rr, 1.5f * s, 1.5f * s, segB) }
        }
        c.restore()
        // fulmine
        val bolt = Path().apply {
            moveTo(x + 150 * s, y + 29 * s); lineTo(x + 134 * s, y + 52 * s); lineTo(x + 144 * s, y + 52 * s)
            lineTo(x + 139 * s, y + 72 * s); lineTo(x + 156 * s, y + 47 * s); lineTo(x + 146 * s, y + 47 * s); close()
        }
        val bp = Paint(Paint.ANTI_ALIAS_FLAG)
        if (inCarica) { bp.color = col[1]; bp.setShadowLayer(2.4f * s, 0f, 0f, col[1]) } else bp.color = Color.argb(18, 255, 255, 255)
        c.drawPath(bolt, bp)
    }

    /** Didascalia sotto la percentuale, come sul sito: "in carica · limite 80%", "limite 80%" o "batteria" */
    fun didascalia(inCarica: Boolean, limite: Int?): String =
        ((if (inCarica) "in carica · " else "") + (if (limite != null) "limite $limite%" else "batteria")).uppercase()

    /**
     * Blocco batteria come nella sezione Auto del sito: batteria, sotto la percentuale grande e luminosa centrata
     * e la didascalia piccola in maiuscolo. (cx = centro, y = alto della batteria, w = larghezza). Restituisce la y del fondo.
     */
    fun bloccoBatteria(ctx: Context, c: Canvas, cx: Float, y: Float, w: Float, soc: Int?, limite: Int?, inCarica: Boolean, nota: String): Float {
        batteria(c, cx - w * .465f, y, w, soc, limite, inCarica)
        val col = socColor(soc)
        val big = w * .25f
        val yp = y + w * .43f + big * .92f
        testo(c, (soc?.toString() ?: "—") + "%", cx, yp, big, col, font(ctx, true), Paint.Align.CENTER, glow = col)
        val sm = w * .068f
        testo(c, nota, cx, yp + sm * 1.8f, sm, DIM, font(ctx, false), Paint.Align.CENTER, spacing = .1f)
        return yp + sm * 2.1f
    }

    /** Scrive un testo; con maxW > 0 lo rimpicciolisce quanto basta per stare in quella larghezza */
    internal fun testo(c: Canvas, t: String, x: Float, y: Float, size: Float, color: Int, tf: Typeface, align: Paint.Align = Paint.Align.LEFT, glow: Int? = null, spacing: Float = 0f, maxW: Float = 0f) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = tf; textAlign = align; letterSpacing = spacing }
        if (maxW > 0f) { val m = p.measureText(t); if (m > maxW) p.textSize = size * maxW / m }
        if (glow != null) p.setShadowLayer(size * .35f, 0f, 0f, glow)
        c.drawText(t, x, y, p)
    }

    internal fun f1(v: Double?) = if (v == null) "—" else String.format(Locale.ITALIAN, "%.1f", v)
    private fun stato(s: TeslaStato): String = when {
        s.inCarica -> "In carica" + (s.potenzaKw?.let { " · " + f1(it) + " kW" } ?: "")
        s.carica == "Complete" -> "Carica completata"
        s.carica == "Stopped" -> "Ricarica in pausa"
        s.carica == "Disconnected" || s.carica.isEmpty() -> if (s.casa) "A casa · scollegata" else "Scollegata"
        else -> s.carica
    }
    internal fun ora(ts: Long?): String {
        if (ts == null) return ""
        val oggi = SimpleDateFormat("yyyyMMdd", Locale.ITALIAN)
        val stesso = oggi.format(Date(ts)) == oggi.format(Date())
        return "Aggiornato " + SimpleDateFormat(if (stesso) "'alle' HH:mm" else "dd/MM 'alle' HH:mm", Locale.ITALIAN).format(Date(ts))
    }
    internal val ORA = Color.argb(225, 214, 226, 238)

    /** Cornice ambra sottile con angoli più spessi e luminosi (come le staffe agli angoli) */
    fun cornice(c: Canvas, w: Float, h: Float, rad: Float) {
        val m = min(w, h) * .02f
        val r = RectF(m, m, w - m, h - m)
        val rr = rad * .85f
        val sottile = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = max(1f, min(w, h) * .0035f); color = Color.argb(90, 231, 167, 101) }
        c.drawRoundRect(r, rr, rr, sottile)
        val spesso = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(2f, min(w, h) * .008f); strokeCap = Paint.Cap.ROUND; color = Color.argb(200, 236, 178, 104)
            setShadowLayer(min(w, h) * .01f, 0f, 0f, Color.argb(90, 231, 167, 101))
        }
        val l = rr + min(w, h) * .05f
        // un tratto per angolo: lato, curva, lato
        fun ang(x0: Float, y0: Float, sx: Float, sy: Float) {
            val p = Path()
            p.moveTo(x0 + sx * l, y0)
            p.lineTo(x0 + sx * rr, y0)
            p.quadTo(x0, y0, x0, y0 + sy * rr)
            p.lineTo(x0, y0 + sy * l)
            c.drawPath(p, spesso)
        }
        ang(r.left, r.top, 1f, 1f); ang(r.right, r.top, -1f, 1f); ang(r.left, r.bottom, 1f, -1f); ang(r.right, r.bottom, -1f, -1f)
    }

    private fun messaggio(ctx: Context, w: Int, h: Int, msg: String): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
        fondo(c, w.toFloat(), h.toFloat(), min(w, h) * .12f)
        val tf = font(ctx, false)
        batteria(c, w * .06f, h * .5f - w * .14f, w * .28f, null, null, false)
        val words = msg.split(" "); var line = ""; var yy = h * .38f; val size = min(h * .13f, w * .055f)
        val p = Paint().apply { textSize = size; typeface = tf }
        for (wd in words) {
            val t = if (line.isEmpty()) wd else "$line $wd"
            if (p.measureText(t) > w * .58f) { testo(c, line, w * .38f, yy, size, DIM, tf); yy += size * 1.25f; line = wd } else line = t
        }
        if (line.isNotEmpty()) testo(c, line, w * .38f, yy, size, DIM, tf)
        return bmp
    }

    /** Lucchetto chiuso (azzurro) o aperto (rosso); null = stato non noto */
    fun lucchetto(c: Canvas, cx: Float, cy: Float, size: Float, chiusa: Boolean?) {
        val col = when (chiusa) { true -> Color.rgb(127, 214, 255); false -> DANGER; else -> DIM }
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, size * .9f, Color.argb(if (chiusa == null) 0 else 60, Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        c.drawCircle(cx, cy, size * .9f, halo)
        icona(c, if (chiusa == false) "aperta" else "chiusa", cx, cy, size, col, chiusa != null)
    }

    /** Widget piccolo: batteria, percentuale, autonomia, stato, lucchetto */
    fun piccolo(ctx: Context, s: TeslaStato?, esito: String, wPx: Int, hPx: Int): Bitmap {
        val w = wPx.coerceIn(200, 900); val h = (hPx * w / wPx.toFloat()).roundToInt().coerceIn(100, 900)
        if (s == null) return messaggio(ctx, w, h, if (esito.isBlank()) "Apri l'app Tesla Charge Cost > Impostazioni e collega il widget." else esito)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
        fondo(c, w.toFloat(), h.toFloat(), min(w, h) * .14f)
        val bold = font(ctx, true); val reg = font(ctx, false)
        val pad = min(w, h) * .09f
        // a sinistra la batteria come nella sezione Auto del sito (percentuale centrata sotto e didascalia)
        val bw = min(w * .34f, h * .92f)
        val bcx = pad * .7f + bw * .465f
        bloccoBatteria(ctx, c, bcx, (h - bw * .86f) / 2f, bw, s.soc, s.limite, s.inCarica, didascalia(s.inCarica, s.limite))
        // a destra: stato, autonomia, lucchetto e ora
        val tx = pad * .7f + bw + w * .06f
        val lk = min(h * .30f, w * .10f)
        val tw = w - tx - lk - pad * 1.6f
        testo(c, stato(s).uppercase(), tx, h * .36f, h * .075f, if (s.inCarica) TEAL else DIM, reg, spacing = .08f, maxW = tw)
        testo(c, s.autonomiaKm?.let { "$it km" } ?: "—", tx, h * .60f, h * .19f, TEXT, bold, maxW = tw)
        lucchetto(c, w - pad - lk * .5f, h * .45f, lk, s.bloccata)
        testo(c, ora(s.ts), w - pad * .8f, h - h * .09f, min(h * .075f, w * .032f), ORA, reg, Paint.Align.RIGHT)
        cornice(c, w.toFloat(), h.toFloat(), min(w, h) * .14f)
        return bmp
    }

    /** Widget grande (4 x 4): batteria a sinistra, Tesla, chiusura e temperature a destra, auto al centro, pressioni in fondo */
    fun grande(ctx: Context, s: TeslaStato?, esito: String, wPx: Int, hPx: Int): Bitmap {
        val w = wPx.coerceIn(300, 1000); val h = (hPx * w / wPx.toFloat()).roundToInt().coerceIn(200, 1200)
        if (s == null) return messaggio(ctx, w, h, if (esito.isBlank()) "Apri l'app Tesla Charge Cost > Impostazioni e collega il widget." else esito)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
        val wf = w.toFloat(); val hf = h.toFloat(); val mn = min(wf, hf)
        val rad = mn * .09f
        c.drawRoundRect(RectF(0f, 0f, wf, hf), rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK })
        val bold = font(ctx, true); val reg = font(ctx, false)
        val pad = mn * .095f
        val sz = mn * .048f
        var hubA: Pair<Float, Float>? = null; var hubP: Pair<Float, Float>? = null

        // auto (foto 1672 x 941 su fondo nero) tra le scritte in alto e le pressioni in fondo, bordi sfumati nel nero
        val img = carBitmap(ctx)
        if (img != null) {
            var iw = wf - pad * 1.2f; var ih = iw * img.height / img.width
            if (ih > hf * .44f) { ih = hf * .44f; iw = ih * img.width / img.height }
            val ix = (wf - iw) / 2f; val iy = hf * .78f - ih * .81f
            hubA = Pair(ix + 710f * iw / 1672f, iy + 605f * ih / 941f)
            hubP = Pair(ix + 1475f * iw / 1672f, iy + 542f * ih / 941f)
            c.save(); c.clipRect(RectF(1f, 1f, wf - 1f, hf - 1f))
            c.drawBitmap(img, null, RectF(ix, iy, ix + iw, iy + ih), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            val f = Paint()
            f.shader = LinearGradient(0f, iy, 0f, iy + ih * .25f, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP); c.drawRect(ix - 1f, iy - 1f, ix + iw + 1f, iy + ih * .25f, f)
            f.shader = LinearGradient(0f, iy + ih, 0f, iy + ih * .82f, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP); c.drawRect(ix - 1f, iy + ih * .82f, ix + iw + 1f, iy + ih + 1f, f)
            f.shader = LinearGradient(ix, 0f, ix + iw * .08f, 0f, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP); c.drawRect(ix - 1f, iy, ix + iw * .08f, iy + ih, f)
            f.shader = LinearGradient(ix + iw, 0f, ix + iw * .92f, 0f, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP); c.drawRect(ix + iw * .92f, iy, ix + iw + 1f, iy + ih, f)
            c.restore()
        }

        val top = pad * .75f
        // a sinistra, allineate al bordo: batteria, percentuale, autonomia, stato
        // come nella sezione Auto del sito: batteria, percentuale centrata sotto e didascalia, poi autonomia e stato
        val bw = mn * .30f
        val bcx = pad + bw * .465f
        val yb = bloccoBatteria(ctx, c, bcx, top, bw, s.soc, s.limite, s.inCarica, didascalia(s.inCarica, s.limite))
        testo(c, s.autonomiaKm?.let { "$it km" } ?: "", bcx, yb + sz * 1.25f, sz * 1.1f, TEXT, bold, Paint.Align.CENTER)
        if (!s.inCarica) testo(c, stato(s).uppercase(), bcx, yb + sz * 2.2f, sz * .58f, DIM, reg, Paint.Align.CENTER, spacing = .08f)
        else s.potenzaKw?.let { testo(c, f1(it) + " kW", bcx, yb + sz * 2.25f, sz * .75f, TEAL, reg, Paint.Align.CENTER, spacing = .06f) }

        // a destra, allineate al bordo: Tesla, lucchetto, chiusura, temperature, ora
        val rx = wf - pad
        val red = Color.rgb(232, 33, 39)
        testo(c, "TESLA", rx, top + sz * 1.05f, sz * 1.15f, red, tesla(ctx), Paint.Align.RIGHT, glow = Color.argb(200, 232, 33, 39), spacing = .3f)
        val lk = mn * .11f
        val ly = top + sz * 1.75f + lk * .5f
        lucchetto(c, rx - lk * .45f, ly, lk, s.bloccata)
        val yy = ly + lk * .5f + sz * 1.2f
        testo(c, when (s.bloccata) { true -> "CHIUSA"; false -> "APERTA"; else -> "" }, rx, yy, sz * 1.15f,
            when (s.bloccata) { false -> DANGER; else -> ICE }, bold, Paint.Align.RIGHT, spacing = .12f)
        val tt = listOfNotNull(s.tempInt?.let { "Int. " + f1(it) + "°" }, s.tempEst?.let { "Est. " + f1(it) + "°" }).joinToString("  ")
        if (tt.isNotEmpty()) {
            testo(c, tt, rx, yy + sz * 1.25f, sz * .82f, TEXT, reg, Paint.Align.RIGHT)
            val tw = Paint().apply { textSize = sz * .82f; typeface = reg }.measureText(tt)
            termometro(c, rx - tw - sz * .55f, yy + sz * 1.25f - sz * .38f, sz * 1.05f)
        }
        testo(c, ora(s.ts), rx, yy + sz * 2.3f, sz * .7f, ORA, reg, Paint.Align.RIGHT)

        // in fondo, staccate dall'immagine: pressioni delle gomme
        val by = hf - pad * .9f
        val g = s.gomme
        fun warn(a: Double?, b: Double?) = (a != null && a < 2.6) || (b != null && b < 2.6)
        fun valTxt(a: Double?, b: Double?) = if (a == null && b == null) "non disponibili" else f1(a) + " · " + f1(b) + " bar"
        fun gomme(x: Float, al: Paint.Align, titolo: String, a: Double?, b: Double?) {
            testo(c, titolo, x, by - sz * 1.45f, sz * .56f, Color.argb(200, 201, 232, 249), reg, al, spacing = .1f)
            // stanghetta dal pneumatico all'etichetta
            val hub = if (al == Paint.Align.LEFT) hubA else hubP
            if (hub != null) {
                val tw = Paint().apply { textSize = sz * .56f; typeface = reg; letterSpacing = .1f }.measureText(titolo)
                // dalla ruota in diagonale fino alla riga sopra l'etichetta, poi in orizzontale lungo tutto il titolo
                val ky = by - sz * 2.3f
                val pts = if (al == Paint.Align.LEFT) {
                    val dx = (ky - hub.second) * .45f
                    listOf(hub, Pair(max(x + tw * .6f, hub.first - dx), ky), Pair(x, ky))
                } else {
                    listOf(hub, Pair(x, ky), Pair(x - tw, ky))
                }
                stanghetta(c, pts, sz, warn(a, b))
            }
            val nd = a == null && b == null
            testo(c, valTxt(a, b), x, by, if (nd) sz * .75f else sz * 1.05f, if (nd) DIM else if (warn(a, b)) Color.rgb(255, 154, 163) else Color.WHITE, if (nd) reg else bold, al)
        }
        // pressioni di una lettura precedente (auto ferma): la data accanto al titolo
        val gd = s.gommeTs?.let { " · " + SimpleDateFormat("dd/MM", Locale.ITALIAN).format(Date(it)) } ?: ""
        gomme(pad, Paint.Align.LEFT, "GOMME ANTERIORI$gd", g.getOrNull(0), g.getOrNull(1))
        gomme(rx, Paint.Align.RIGHT, "GOMME POSTERIORI$gd", g.getOrNull(2), g.getOrNull(3))

        cornice(c, wf, hf, rad)
        return bmp
    }

    /** Termometro piccolo (bulbo e colonnina), centrato in (cx, cy) */
    private fun termometro(c: Canvas, cx: Float, cy: Float, s: Float) {
        val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = max(1.5f, s * .09f); color = ICE }
        val fi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ACCENT; setShadowLayer(s * .15f, 0f, 0f, ACCENT) }
        val tw = s * .16f
        c.drawRoundRect(RectF(cx - tw, cy - s * .5f, cx + tw, cy + s * .2f), tw, tw, st)
        c.drawCircle(cx, cy + s * .3f, s * .2f, st)
        c.drawCircle(cx, cy + s * .3f, s * .12f, fi)
        c.drawRect(cx - tw * .35f, cy - s * .15f, cx + tw * .35f, cy + s * .25f, fi)
    }

    /** Percorso a angoli aperti: diagonale a 45° fino alla quota ym, tratto orizzontale, diagonale fino all'arrivo */
    private fun percorso(p0: Pair<Float, Float>, p3: Pair<Float, Float>, ym: Float): List<Pair<Float, Float>> {
        val sg = if (p3.first >= p0.first) 1f else -1f
        val p1 = Pair(p0.first + sg * kotlin.math.abs(p0.second - ym), ym)
        val p2 = Pair(p3.first - sg * kotlin.math.abs(p3.second - ym), ym)
        return if ((p2.first - p1.first) * sg < 0) listOf(p0, p3) else listOf(p0, p1, p2, p3)
    }

    /** Linea sottile luminosa con un pallino piccolo a ciascuna estremità */
    private fun stanghetta(c: Canvas, pts: List<Pair<Float, Float>>, sz: Float, warn: Boolean = false) {
        val ln = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(1f, sz * .045f); strokeJoin = Paint.Join.ROUND
            color = Color.argb(225, 238, 243, 248); setShadowLayer(sz * .18f, 0f, 0f, if (warn) DANGER else GLOW)
        }
        val path = Path().apply { moveTo(pts[0].first, pts[0].second); for (p in pts.drop(1)) lineTo(p.first, p.second) }
        c.drawPath(path, ln)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (warn) Color.rgb(255, 179, 186) else Color.WHITE; setShadowLayer(sz * .3f, 0f, 0f, if (warn) DANGER else GLOW) }
        for (p in listOf(pts.first(), pts.last())) c.drawCircle(p.first, p.second, max(2f, sz * .11f), dot)
    }

    /** Ruota -> etichetta in basso: stanghetta verticale e poi orizzontale, titolo piccolo e valore */
    private fun richiamo(c: Canvas, dot: Pair<Float, Float>, end: Pair<Float, Float>, titolo: String, valore: String, warn: Boolean, sz: Float, reg: Typeface, bold: Typeface, align: Paint.Align) {
        val kx = end.first; val ky = end.second - sz * 2.6f
        stanghetta(c, percorso(dot, Pair(kx, ky), ky), sz, warn)
        testo(c, titolo, kx, ky + sz * 1.25f, sz * .82f, Color.argb(200, 201, 232, 249), reg, align, spacing = .14f)
        testo(c, valore, kx, ky + sz * 2.55f, sz * 1.25f, if (warn) Color.rgb(255, 154, 163) else Color.WHITE, bold, align)
    }

    fun nomeComando(c: String) = when (c) {
        "blocca" -> "Chiusura"; "sblocca" -> "Apertura"; "fari" -> "Fari"; "clima_on" -> "Clima acceso"; "clima_off" -> "Clima spento"
        "sportello" -> "Sportello"; "sentinella_on" -> "Sentinella attiva"; "sentinella_off" -> "Sentinella spenta"; else -> c
    }

    /** Pulsante dei comandi: vetro scuro, icona e scritta. stato: 0 normale, 1 attivo (azzurro), 2 in corso (ambra), 3 da confermare (rosso) */
    fun pulsante(ctx: Context, tipo: String, etichetta: String, stato: Int, wPx: Int, hPx: Int): Bitmap {
        val w = wPx.coerceIn(60, 400); val h = hPx.coerceIn(50, 300)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
        val col = when (stato) { 1 -> Color.rgb(127, 214, 255); 2 -> ACCENT; 3 -> DANGER; else -> ICE }
        val m = min(w, h) * .06f
        val box = RectF(m, m, w - m, h - m)
        val r = min(w, h) * .26f
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.rgb(20, 29, 46), Color.rgb(8, 12, 20), Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(box, r, r, bg)
        val br = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(1.5f, min(w, h) * .025f)
            color = if (stato == 0) Color.argb(60, 201, 232, 249) else col
            if (stato != 0) setShadowLayer(min(w, h) * .08f, 0f, 0f, col)
        }
        c.drawRoundRect(box, r, r, br)
        val labH = h * .24f
        val isz = min(w * .42f, (h - labH) * .52f)
        icona(c, tipo, w / 2f, m + (h - 2 * m - labH) * .55f, isz, if (stato == 0) Color.rgb(233, 238, 243) else col, stato != 0)
        testo(c, etichetta.uppercase(), w / 2f, h - m - labH * .38f, min(labH * .62f, w * .13f), if (stato == 0) DIM else col, font(ctx, false), Paint.Align.CENTER, spacing = .06f, maxW = w - m * 4)
        return bmp
    }

    /** Icone semplici su griglia 24 x 24 centrata in (cx, cy), lato s */
    private fun icona(c: Canvas, tipo: String, cx: Float, cy: Float, s: Float, col: Int, glow: Boolean) {
        val k = s / 24f
        fun X(v: Float) = cx + (v - 12f) * k
        fun Y(v: Float) = cy + (v - 12f) * k
        val st = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f * k; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = col
            if (glow) setShadowLayer(3f * k, 0f, 0f, col)
        }
        val fi = Paint(st).apply { style = Paint.Style.FILL }
        when (tipo) {
            "chiusa", "aperta" -> {
                c.drawRoundRect(RectF(X(5f), Y(11f), X(19f), Y(21f)), 2.5f * k, 2.5f * k, st)
                c.drawCircle(X(12f), Y(15.5f), 1.4f * k, fi)
                val a = Path()
                if (tipo == "chiusa") { a.moveTo(X(8f), Y(11f)); a.lineTo(X(8f), Y(7.5f)); a.cubicTo(X(8f), Y(2.5f), X(16f), Y(2.5f), X(16f), Y(7.5f)); a.lineTo(X(16f), Y(11f)) }
                else { a.moveTo(X(8f), Y(11f)); a.lineTo(X(8f), Y(7.5f)); a.cubicTo(X(8f), Y(2.5f), X(16f), Y(2.5f), X(16f), Y(6.5f)) }
                c.drawPath(a, st)
            }
            "fari" -> {
                val p = Path().apply { moveTo(X(11f), Y(5f)); cubicTo(X(4f), Y(5f), X(4f), Y(19f), X(11f), Y(19f)); close() }
                c.drawPath(p, st)
                for (yy in floatArrayOf(7f, 10.3f, 13.7f, 17f)) c.drawLine(X(14f), Y(yy), X(21f), Y(yy + 1.2f), st)
            }
            "clima" -> {
                c.drawCircle(X(12f), Y(12f), 1.8f * k, fi)
                for (i in 0 until 3) {
                    c.save(); c.rotate(i * 120f, X(12f), Y(12f))
                    val p = Path().apply { moveTo(X(12f), Y(10f)); cubicTo(X(9f), Y(7f), X(9f), Y(3f), X(12.5f), Y(3f)); cubicTo(X(16f), Y(3f), X(15.5f), Y(7f), X(13.6f), Y(10.6f)) }
                    c.drawPath(p, st); c.restore()
                }
            }
            "sportello" -> {
                c.drawRoundRect(RectF(X(4f), Y(4f), X(20f), Y(20f)), 4f * k, 4f * k, st)
                val b = Path().apply { moveTo(X(13.5f), Y(6.5f)); lineTo(X(8.5f), Y(13f)); lineTo(X(12f), Y(13f)); lineTo(X(10.5f), Y(17.5f)); lineTo(X(15.5f), Y(11f)); lineTo(X(12f), Y(11f)); close() }
                c.drawPath(b, fi)
            }
            "sentinella" -> {
                val p = Path().apply { moveTo(X(2.5f), Y(12f)); cubicTo(X(6f), Y(5.5f), X(18f), Y(5.5f), X(21.5f), Y(12f)); cubicTo(X(18f), Y(18.5f), X(6f), Y(18.5f), X(2.5f), Y(12f)); close() }
                c.drawPath(p, st)
                c.drawCircle(X(12f), Y(12f), 3.2f * k, st)
                c.drawCircle(X(12f), Y(12f), 1.2f * k, fi)
            }
        }
    }
}
