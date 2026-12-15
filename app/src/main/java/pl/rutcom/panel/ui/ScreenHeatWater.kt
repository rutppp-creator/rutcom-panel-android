package pl.rutcom.panel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.rutcom.panel.E
import pl.rutcom.panel.PanelClient

@Composable
fun ScreenHeat(c: PanelClient) {
    val heatMode = c.text("select/" + E.HEAT_MODE)
    val (hTxt, hCol) = modeState(heatMode, c.bool(E.HEAT_RUN))
    Card(pad = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mdi(I.HOME_T, C.amber, 30.sp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Temperatura w kamperze", color = C.grey, fontSize = 13.sp)
                Text(fmt(c.num(E.T_IN), 1, "°C"), color = C.text, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) { Mdi(I.HEAT, C.amber, 20.sp); Text(" Ogrzewanie", color = C.label, fontSize = 15.sp) }
                Row(verticalAlignment = Alignment.CenterVertically) { Dot(hCol); Spacer(Modifier.width(6.dp)); Text(hTxt, color = hCol, fontSize = 14.sp) }
            }
        }
    }
    Card(pad = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        ModeButtons(c, E.HEAT_MODE)
        Thresholds(c, E.HEAT_ON, E.HEAT_OFF, decimals = 0)
    }

    // Webasto (nagrzewnica diesel na przewodzie danych)
    val wState = c.text(E.WEB_STATE)
    val wLink = c.bool(E.WEB_LINK) == true
    val running = wState == "załączone" || wState == "rozruch"
    val level = c.num("number/" + E.WEB_LEVEL)
    val mountain = c.bool("switch/" + E.WEB_MOUNTAIN) == true
    Card(pad = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mdi(I.FAN, C.fanOrange, 22.sp)
            Text("  Webasto ", color = C.label, fontSize = 16.sp)
            Mdi(if (wLink) I.LINK else I.LINK_OFF, if (wLink) C.green else C.red, 18.sp)
            Spacer(Modifier.weight(1f))
            Text("Moc ", color = C.grey, fontSize = 15.sp)
            PmBtn("−", wLink && level != null && level > 1) { level?.let { c.number(E.WEB_LEVEL, it - 1) } }
            Text(level?.toInt()?.toString() ?: "—", color = C.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
            PmBtn("+", wLink && level != null && level < 6) { level?.let { c.number(E.WEB_LEVEL, it + 1) } }
        }
        Row(Modifier.padding(top = 6.dp)) {
            Column(Modifier.weight(1f)) {
                val col = webastoColor(wState)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(col); Spacer(Modifier.width(6.dp))
                    Text(wState ?: "—", color = col, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Text("Etap: " + (c.text(E.WEB_STAGE) ?: "—"), color = C.grey, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row {
                    Mdi(I.FAN, if (c.bool(E.WEB_FAN) == true) C.blue else C.dim, 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Mdi(I.PUMP, if (c.bool(E.WEB_PUMP) == true) C.fanOrange else C.dim, 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Mdi(I.GLOW, if (c.bool(E.WEB_GLOW) == true) C.red else C.dim, 22.sp)
                }
            }
            Column(Modifier.weight(1f)) {
                KV("Komora", fmt(c.num(E.WEB_TEMP), 0, "°C"))
                KV("Napięcie", fmt(c.num(E.WEB_VOLT), 1, " V"))
                val err = c.text(E.WEB_ERR)
                KV("Błąd", err ?: "—", if (err == null || err == "brak") C.green else C.red)
            }
        }
        Spacer(Modifier.height(6.dp))
        Btn("Tryb górski", Modifier.fillMaxWidth(), enabled = wLink && running,
            icon = if (mountain) I.MOUNTAIN else I.MOUNTAIN_O, iconColor = if (mountain) C.blue else C.grey) {
            c.switch(E.WEB_MOUNTAIN, !mountain)
        }
    }
    Card(pad = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        ModeButtons(c, E.WEB_MODE, enabled = wLink)
        Thresholds(c, E.WEB_ON, E.WEB_OFF, decimals = 0, enabled = wLink)
    }
}

@Composable
private fun Tank(percent: Double?, color: Color) {
    Box(
        Modifier.width(44.dp).height(140.dp).clip(RoundedCornerShape(10.dp))
            .background(C.tankBg).border(3.dp, C.tankBorder, RoundedCornerShape(10.dp)).padding(5.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        val f = ((percent ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat()
        if (f > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(f).clip(RoundedCornerShape(6.dp)).background(color))
    }
}

private const val TANK_LITERS = 100.0   // jak w panelu (fresh/grey_tank_liters)
private val YELLOW_TXT = Color(0xFFFFD400)

/** Kolorowy opis stanu spustu – te same kolory co pod przełącznikiem na panelu. */
private fun drainText(state: String): AnnotatedString = buildAnnotatedString {
    fun part(t: String) {
        val col = when {
            t.contains("otwarty") -> C.red
            t.contains("zamknięty") -> C.green
            else -> YELLOW_TXT
        }
        withStyle(SpanStyle(color = col)) { append(t) }
    }
    if (state.startsWith("Tryb ręczny")) {
        withStyle(SpanStyle(color = YELLOW_TXT)) { append("Tryb ręczny") }
        val rest = state.removePrefix("Tryb ręczny")
        if (rest.isNotBlank()) { withStyle(SpanStyle(color = C.grey)) { append(" · ") }; part(rest.trimStart(' ', '·')) }
    } else part(state)
}

@Composable
fun ScreenWater(c: PanelClient) {
    // Moduł wody (ESP32-C3 przez ESP-NOW); stara wersja panelu bez tej encji = traktuj jak połączony
    val link = c.bool(E.WATER_LINK) != false
    if (!link) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF3A3200)).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Mdi(I.LINK_OFF, YELLOW_TXT, 15.sp)
                Text(" Moduł wody: brak połączenia", color = YELLOW_TXT, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.alpha(if (link) 1f else 0.4f)) {
        listOf(Triple("Czysta", E.FRESH, C.water), Triple("Szara", E.GREY, C.brown)).forEach { (name, key, col) ->
            val pct = if (link) c.num(key) else null
            Card(Modifier.weight(1f), pad = PaddingValues(horizontal = 10.dp, vertical = 12.dp)) {
                Row {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Mdi(I.WATER, col, 16.sp); Text(" $name", color = C.label, fontSize = 14.sp, maxLines = 1, softWrap = false) }
                        Spacer(Modifier.height(20.dp))
                        Text(pct?.let { "${it.toInt()}%" } ?: "--%", color = C.text, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        if (pct != null) Text("ok. ${(pct * TANK_LITERS / 100.0).toInt()} l", color = C.grey, fontSize = 13.sp)
                    }
                    Tank(pct, col)
                }
            }
        }
    }
    // Spust: jak na panelu – suwak w prawo (włączony) = ZAMKNIĘTY; encja "Spust szarej wody": on = otwarty
    val open = c.bool("switch/" + E.DRAIN)
    val state = c.text(E.DRAIN_STATE)
    val manual = state?.startsWith("Tryb ręczny") == true
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mdi(I.VALVE, C.brown, 28.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Spust szarej wody", color = C.text, fontSize = 17.sp)
                when {
                    !link -> Text("zablokowany", color = C.grey, fontSize = 13.sp)
                    state != null -> Text(drainText(state), fontSize = 13.sp)
                    else -> Text(when (open) { true -> "Zawór otwarty"; false -> "Zawór zamknięty"; null -> "—" },
                        color = when (open) { true -> C.red; false -> C.green; null -> C.grey }, fontSize = 13.sp)
                }
            }
            Toggle(open?.let { !it }, enabled = link && !manual, checkedColor = C.brown) { closed -> c.switch(E.DRAIN, !closed) }
        }
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mdi(I.HOT_WATER, C.red, 30.sp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Ciepła woda", color = C.grey, fontSize = 13.sp)
                Text(fmt(c.num(E.T_WATER), 1, "°C"), color = C.text, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    val (bTxt, bCol) = modeState(c.text("select/" + E.BOIL_MODE), c.bool(E.BOIL_RUN))
    Card(pad = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mdi(I.BOILER, C.red, 22.sp)
            Text("  Bojler  ", color = C.label, fontSize = 16.sp)
            Dot(bCol, 8.dp); Text(" " + bTxt.replace("wyłączone", "wyłączony").replace("załączone", "załączony"), color = C.grey, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Mdi(I.FIRE, if (c.bool(E.BOIL_RUN) == true) C.red else C.tankBorder, 22.sp)
        }
        Spacer(Modifier.height(10.dp))
        ModeButtons(c, E.BOIL_MODE)
        Thresholds(c, E.BOIL_ON, E.BOIL_OFF, decimals = 0)
    }
}
