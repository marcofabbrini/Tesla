package com.marcofabbrini.teslachargecost.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Widget «Tesla · Costo ricarica»: costo dell'ultima ricarica (o di quella in corso, «finora»), energia divisa tra rete
 * (prezzo della bolletta) e sole/batteria di casa (valore dell'energia immessa), e il totale del mese.
 * Stessa grafica degli altri widget: fondo nero, cornice ambra, Encode Sans Expanded.
 */
object RicaricaRenderer {
    private val RETE = Color.rgb(255, 150, 110)
    private val SOLE = Color.rgb(255, 214, 102)
    private val EUR = Locale.ITALIAN

    fun euro(v: Double?): String = if (v == null) "—" else String.format(EUR, "€ %.2f", v)
    private fun kwh(v: Double?): String = if (v == null) "—" else String.format(EUR, "%.1f kWh", v)
    private fun cent(v: Double?): String = if (v == null) "" else String.format(EUR, "%.3f €/kWh", v)
    private fun durata(min: Int): String = if (min < 60) "$min min" else String.format(EUR, "%d h %02d min", min / 60, min % 60)
    fun quando(ts: Long?): String {
        if (ts == null) return ""
        val g = SimpleDateFormat("yyyyMMdd", EUR)
        val oggi = g.format(Date())
        val ieri = g.format(Date(System.currentTimeMillis() - 86_400_000L))
        val d = g.format(Date(ts))
        val ora = SimpleDateFormat("HH:mm", EUR).format(Date(ts))
        return when (d) { oggi -> "oggi $ora"; ieri -> "ieri $ora"; else -> SimpleDateFormat("d MMM HH:mm", EUR).format(Date(ts)) }
    }
    private fun meseNome(): String = SimpleDateFormat("LLLL", EUR).format(Date()).replaceFirstChar { it.uppercase() }

    fun disegna(ctx: Context, s: TeslaStato?, esito: String, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat(); val hf = h.toFloat()
        val rad = min(wf, hf) * .12f
        WidgetRenderer.fondo(c, wf, hf, rad)
        WidgetRenderer.cornice(c, wf, hf, rad)
        val bold = WidgetRenderer.font(ctx, true); val reg = WidgetRenderer.font(ctx, false)
        // la ricarica di casa più recente (quelle fuori casa non hanno la divisione rete/sole)
        val r = s?.ricarica?.takeIf { it.casa || it.inCorso } ?: s?.ricariche?.firstOrNull { it.casa } ?: s?.ricarica
        if (r == null) {
            val msg = if (s == null) esito.ifEmpty { "Nessun dato dal sito" } else "Ancora nessuna ricarica registrata"
            WidgetRenderer.testo(c, "COSTO RICARICA", wf * .07f, hf * .38f, min(hf * .13f, wf * .05f), WidgetRenderer.ACCENT, bold, spacing = .12f)
            WidgetRenderer.testo(c, msg, wf * .07f, hf * .62f, min(hf * .11f, wf * .042f), WidgetRenderer.DIM, reg, maxW = wf * .86f)
            return bmp
        }
        val compatto = hf < wf * .36f
        val pad = wf * .065f
        val titolo = (if (r.inCorso) "IN CARICA · FINORA" else "ULTIMA RICARICA") + (if (!r.casa) " · FUORI CASA" else "")
        val sotto = listOfNotNull(quando(r.inizio).ifEmpty { null }, durata(r.minuti),
            if (r.socInizio != null && r.socFine != null) "${r.socInizio}% → ${r.socFine}%" else null).joinToString(" · ")

        if (compatto) {
            // una riga: titolo e data a sinistra, costo grande a destra
            val t = min(hf * .2f, wf * .035f)
            WidgetRenderer.testo(c, titolo, pad, hf * .36f, t, WidgetRenderer.ACCENT, bold, spacing = .1f, maxW = wf * .5f)
            WidgetRenderer.testo(c, sotto, pad, hf * .58f, t * .95f, WidgetRenderer.DIM, reg, maxW = wf * .5f)
            WidgetRenderer.testo(c, kwh(r.kwhPresa ?: r.kwh) + rigaDivisa(r), pad, hf * .8f, t * .9f, WidgetRenderer.ORA, reg, maxW = wf * .5f)
            WidgetRenderer.testo(c, euro(r.costo), wf - pad, hf * .68f, min(hf * .42f, wf * .09f), Color.WHITE, bold, android.graphics.Paint.Align.RIGHT,
                glow = WidgetRenderer.ACCENT, maxW = wf * .4f)
            return bmp
        }

        val t = min(hf * .075f, wf * .036f)
        WidgetRenderer.testo(c, titolo, pad, pad + t, t, WidgetRenderer.ACCENT, bold, spacing = .12f, maxW = wf * .6f)
        WidgetRenderer.testo(c, sotto, wf - pad, pad + t, t * .92f, WidgetRenderer.DIM, reg, Paint.Align.RIGHT, maxW = wf * .4f)
        // costo grande
        val big = min(hf * .26f, wf * .13f)
        val yCosto = pad + t * 1.6f + big
        WidgetRenderer.testo(c, euro(r.costo), pad, yCosto, big, Color.WHITE, bold, glow = WidgetRenderer.ACCENT, maxW = wf * .55f)
        WidgetRenderer.testo(c, kwh(r.kwhPresa ?: r.kwh) + " alla presa", wf - pad, yCosto - big * .45f, t, WidgetRenderer.TEXT, bold, Paint.Align.RIGHT, maxW = wf * .38f)
        val fonteQuota = when (r.quotaFonte) { "ha" -> "misura minuto per minuto"; "zcs" -> "stima dai dati ZCS"; "manuale" -> "costo inserito a mano"; "tutta" -> "tutta dalla rete (mancano i dati)"; else -> "" }
        if (fonteQuota.isNotEmpty()) WidgetRenderer.testo(c, fonteQuota, wf - pad, yCosto, t * .85f, WidgetRenderer.DIM, reg, Paint.Align.RIGHT, maxW = wf * .38f)

        // barra rete | sole
        val yBar = yCosto + big * .35f
        val bh = max(hf * .045f, 6f)
        val bar = RectF(pad, yBar, wf - pad, yBar + bh)
        val pr = Paint(Paint.ANTI_ALIAS_FLAG)
        pr.color = Color.argb(30, 255, 255, 255); c.drawRoundRect(bar, bh / 2, bh / 2, pr)
        val tot = (r.kwhRete ?: 0.0) + (r.kwhSole ?: 0.0)
        if (tot > 0.01 && r.kwhRete != null) {
            val fr = (r.kwhRete / tot).toFloat().coerceIn(0f, 1f)
            c.save(); c.clipRect(bar.left, bar.top, bar.left + bar.width() * fr, bar.bottom)
            pr.shader = LinearGradient(bar.left, 0f, bar.right, 0f, RETE, Color.rgb(255, 110, 90), Shader.TileMode.CLAMP)
            c.drawRoundRect(bar, bh / 2, bh / 2, pr); c.restore()
            c.save(); c.clipRect(bar.left + bar.width() * fr, bar.top, bar.right, bar.bottom)
            pr.shader = LinearGradient(bar.left, 0f, bar.right, 0f, SOLE, Color.rgb(255, 190, 70), Shader.TileMode.CLAMP)
            c.drawRoundRect(bar, bh / 2, bh / 2, pr); c.restore()
        }
        // dettaglio delle due quote
        val yL = yBar + bh + t * 1.7f
        val pt = Paint(Paint.ANTI_ALIAS_FLAG)
        fun quota(x: Float, col: Int, nome: String, k: Double?, prezzo: Double?, align: Paint.Align) {
            val dot = t * .32f
            val cx = if (align == Paint.Align.LEFT) x + dot else x - dot
            pt.color = col; c.drawCircle(cx, yL - t * .33f, dot, pt)
            val tx = if (align == Paint.Align.LEFT) x + dot * 3 else x - dot * 3
            WidgetRenderer.testo(c, "$nome ${kwh(k)}", tx, yL, t, WidgetRenderer.TEXT, bold, align, maxW = wf * .4f)
            WidgetRenderer.testo(c, cent(prezzo), tx, yL + t * 1.3f, t * .85f, WidgetRenderer.DIM, reg, align, maxW = wf * .4f)
        }
        if (r.casa) {
            quota(pad, RETE, "Rete", r.kwhRete, r.tariffa, Paint.Align.LEFT)
            quota(wf - pad, SOLE, "Sole", r.kwhSole, r.prezzoSole, Paint.Align.RIGHT)
        } else {
            WidgetRenderer.testo(c, "Ricarica fuori casa: il costo si inserisce sul sito", pad, yL, t * .9f, WidgetRenderer.DIM, reg, maxW = wf - 2 * pad)
        }
        // fondo: mese e fonte della tariffa
        val yF = hf - pad * .9f
        s?.mese?.let { m ->
            WidgetRenderer.testo(c, "${meseNome()}: ${euro(m.costo)} · ${m.n} ricariche · ${String.format(EUR, "%.0f", m.kwh)} kWh",
                pad, yF, t * .88f, WidgetRenderer.ORA, reg, maxW = wf * .62f)
        }
        val fonte = r.tariffaFonte.replace("bolletta ", "")
        if (fonte.isNotEmpty() && r.casa) WidgetRenderer.testo(c, fonte, wf - pad, yF, t * .78f, WidgetRenderer.DIM, reg, Paint.Align.RIGHT, maxW = wf * .34f)
        return bmp
    }

    private fun rigaDivisa(r: Ricarica): String =
        if (r.casa && r.kwhRete != null && r.kwhSole != null) String.format(EUR, " · rete %.1f · sole %.1f", r.kwhRete, r.kwhSole) else ""
}
