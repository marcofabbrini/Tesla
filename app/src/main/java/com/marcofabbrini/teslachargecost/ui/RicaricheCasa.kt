package com.marcofabbrini.teslachargecost.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marcofabbrini.teslachargecost.widget.Ricarica
import com.marcofabbrini.teslachargecost.widget.RicaricaRenderer
import com.marcofabbrini.teslachargecost.widget.TeslaApi
import com.marcofabbrini.teslachargecost.widget.TeslaStato
import com.marcofabbrini.teslachargecost.widget.WidgetPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Ricariche registrate da marcofabbrini.com (misurate da Home Assistant): costo, divisione rete/sole e prezzi.
 * Mostra subito quelle in cache, poi le aggiorna dal sito. Serve la chiave dei widget (Impostazioni › Widget).
 */
@Composable
fun RicaricheCasaCard() {
    val ctx = LocalContext.current.applicationContext
    val stato by produceState<TeslaStato?>(initialValue = TeslaApi.parse(WidgetPrefs.cache(ctx)), ctx) {
        value = withContext(Dispatchers.IO) { runCatching { TeslaApi.aggiorna(ctx) }.getOrNull() } ?: value
    }
    val lista = stato?.ricariche.orEmpty()
    GlassCard(glow = Color(0xFFE7A765)) {
        NeonLabel("Ricariche dell'auto")
        if (lista.isEmpty()) {
            Text(
                if (WidgetPrefs.chiave(ctx).isEmpty()) "Incolla la chiave del sito in Impostazioni › Widget per vedere le ricariche."
                else "Ancora nessuna ricarica registrata dal sito.",
                modifier = Modifier.padding(top = 8.dp), color = Neon.TextDim, fontSize = 14.sp,
            )
            return@GlassCard
        }
        stato?.mese?.let { m ->
            Riga("Questo mese", "${RicaricaRenderer.euro(m.costo)} · ${m.n} ricariche")
            Riga("Energia del mese", String.format(Locale.ITALIAN, "%.1f kWh (rete %.1f · sole %.1f)", m.kwh, m.kwhRete, m.kwhSole))
        }
        lista.take(30).forEach { RicaricaRiga(it) }
    }
}

@Composable
private fun RicaricaRiga(r: Ricarica) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                RicaricaRenderer.quando(r.inizio) + "  ·  " + (if (r.inCorso) "IN CORSO" else if (r.rapida) "RAPIDA" else if (r.casa) "CASA" else "FUORI CASA"),
                color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            )
            Text(RicaricaRenderer.euro(r.costo), color = Color(0xFFE7A765), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        val e = String.format(Locale.ITALIAN, "%.1f kWh", r.kwhPresa ?: r.kwh) +
            (if (r.socInizio != null && r.socFine != null) " · ${r.socInizio}% → ${r.socFine}%" else "")
        Text(e, color = Neon.TextDim, fontSize = 13.sp)
        if (r.casa && r.kwhRete != null && r.kwhSole != null) {
            Text(
                String.format(Locale.ITALIAN, "rete %.1f kWh a %.3f €/kWh · sole %.1f kWh a %.3f €/kWh", r.kwhRete, r.tariffa ?: 0.0, r.kwhSole, r.prezzoSole ?: 0.0),
                color = Neon.TextDim, fontSize = 12.sp,
            )
        }
        if (r.casa && r.tariffaFonte.isNotEmpty()) Text("prezzo rete: ${r.tariffaFonte}", color = Neon.Accent2, fontSize = 11.sp)
    }
}

@Composable
private fun Riga(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Neon.TextDim, fontSize = 14.sp)
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
