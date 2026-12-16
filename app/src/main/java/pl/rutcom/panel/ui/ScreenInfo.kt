package pl.rutcom.panel.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.rutcom.panel.E
import pl.rutcom.panel.PanelClient
import pl.rutcom.panel.Weather
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Ekrany aplikacji (zakładki: Informacje, GPS, Ustawienia; reszta otwierana z kafli). */
object S { const val INFO = 0; const val HEAT = 1; const val POWER = 2; const val WATER = 3; const val LEVEL = 4
    const val GPS = 5; const val SETTINGS = 6; const val FORECAST = 7 }

private val HB = Color(0xFF223041)

/** Kafel jak na panelu: tytuł na środku, strzałka w prawym górnym rogu, ikona łącza w lewym. */
@Composable
private fun Tile(icon: Int, iconColor: Color, title: String, onClick: () -> Unit, link: Pair<Int, Color>? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.clickable(onClick = onClick), pad = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Box(Modifier.fillMaxWidth()) {
            link?.let { Mdi(it.first, it.second, 20.sp, Modifier.align(Alignment.CenterStart)) }
            Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                Mdi(icon, iconColor, 22.sp); Text("  $title", color = C.label, fontSize = 16.sp)
            }
            Mdi(I.CHEVRON, C.blue, 22.sp, Modifier.align(Alignment.CenterEnd))
        }
        content()
    }
}

@Composable
private fun HBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.clip(RoundedCornerShape(10.dp)).background(HB).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, content = content)
}

/** Temperatura po lewej, dodatkowe informacje po prawej, jedna pod drugą. */
@Composable
private fun TempTile(icon: Int, iconColor: Color, title: String, temp: Double?, onClick: () -> Unit, rows: List<@Composable RowScope.() -> Unit>,
                     extra: @Composable ColumnScope.() -> Unit = {}) {
    Tile(icon, iconColor, title, onClick) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // oba kafle (Na zewnątrz, Wewnątrz) mają identyczny układ: ta sama czcionka i szerokość pól po prawej
            Text(fmt(temp, 1, "°C"), color = C.text, fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.width(136.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { r -> HBar(Modifier.fillMaxWidth().height(32.dp), r) }
            }
        }
        extra()
    }
}

@Composable
fun ScreenInfo(c: PanelClient, w: Weather, open: (Int) -> Unit) {
    // ---- Na zewnątrz (pasek prognozy na dziś) ----
    val today = w.data?.days?.firstOrNull()
    TempTile(I.THERMO, C.blue, "Na zewnątrz", c.num(E.T_OUT), { open(S.FORECAST) }, listOf<@Composable RowScope.() -> Unit>(
        {
            if (today != null) {
                WxIcon(today.code, true, 22.dp, w.failed)
                Text(" dziś ", color = C.grey, fontSize = 14.sp)
                Text("${today.tmax.roundToInt()}°", color = if (w.failed) C.grey else tempColor(today.tmax), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(" / ", color = C.grey, fontSize = 14.sp)
                Text("${today.tmin.roundToInt()}°", color = if (w.failed) C.grey else tempColor(today.tmin), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            } else Text("prognoza…", color = C.grey, fontSize = 14.sp)
        },
        {
            Mdi(I.WATER, C.blue, 16.sp)
            Text(" ${today?.pp?.takeIf { it >= 0 }?.let { "$it%" } ?: "—"}", color = C.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(" opady", color = C.grey, fontSize = 14.sp)
        }
    ))
    // ---- Wewnątrz ----
    TempTile(I.HOME_T, C.amber, "Wewnątrz", c.num(E.T_IN), { open(S.HEAT) }, listOf<@Composable RowScope.() -> Unit>(
        {
            Mdi(I.WATER, C.blue, 16.sp)
            Text(" ${c.num(E.HUMIDITY)?.toInt() ?: "—"}", color = C.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(" % wilg.", color = C.grey, fontSize = 14.sp)
        },
        {
            Mdi(I.GAUGE, C.grey, 16.sp)
            Text(" ${c.num(E.PRESSURE)?.toInt() ?: "—"}", color = C.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(" hPa", color = C.grey, fontSize = 14.sp)
        }
    )) {
        // Ogrzewanie i Webasto w tym samym kaflu (cały kafel otwiera ekran Ogrzewania)
        Spacer(Modifier.height(10.dp)); Divider()
        val hMode = c.text("select/" + E.HEAT_MODE)
        val hRun = c.bool(E.HEAT_RUN) == true
        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Mdi(I.HEAT, C.amber, 28.sp)
            Text("  Ogrzewanie  ", color = C.text, fontSize = 17.sp)
            Dot(if (hRun) C.red else C.dim)
            Spacer(Modifier.weight(1f))
            val mc = when (hMode) { "Wyłącz", null -> C.dim; "Włącz" -> C.red; else -> C.orange }
            Text(when (hMode) { "Wyłącz" -> "wyłączone"; "Włącz" -> "załączone"; null -> "—"; else -> hMode.lowercase() }, color = mc, fontSize = 15.sp)
        }
        Divider()
        val wState = c.text(E.WEB_STATE)
        val wLink = c.bool(E.WEB_LINK) == true
        val wMount = c.bool("switch/" + E.WEB_MOUNTAIN) == true
        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Mdi(I.FAN, C.fanOrange, 28.sp)
            Text("  Webasto ", color = C.text, fontSize = 17.sp)
            if (wMount) Mdi(I.MOUNTAIN, C.blue, 18.sp)
            Spacer(Modifier.width(4.dp))
            Mdi(if (wLink) I.LINKV else I.LINKV_OFF, if (wLink) C.fanOrange else C.dim, 18.sp)
            Spacer(Modifier.weight(1f))
            if (!wLink) Text("brak sygnału", color = C.grey, fontSize = 15.sp)
            else {
                Text(wState ?: "—", color = webastoColor(wState), fontSize = 15.sp)
                if (wState == "załączone" || wState == "rozruch")
                    c.num("number/" + E.WEB_LEVEL)?.let { Text(" · moc ${it.toInt()}", color = C.text, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
            }
        }
    }

    // ---- Woda ----
    WaterTile(c) { open(S.WATER) }
    // ---- Bateria ----
    BatteryTile(c) { open(S.POWER) }
    // ---- Pozycja ----
    PositionTile(c) { open(S.LEVEL) }
}

@Composable
private fun WaterTile(c: PanelClient, onClick: () -> Unit) {
    val link = c.bool(E.WATER_LINK) != false
    Tile(I.WATER_T, C.red, "Woda", onClick, link = (if (link) I.LINKV else I.LINKV_OFF) to (if (link) C.green else C.dim)) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(fmt(c.num(E.T_WATER), 1, "°C"), color = C.text, fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                    modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                val (bTxt, _) = modeState(c.text("select/" + E.BOIL_MODE), c.bool(E.BOIL_RUN))
                val bMode = c.text("select/" + E.BOIL_MODE)
                Bar2(I.BOILER, C.red, {
                    Text("Bojler", color = C.text, fontSize = 15.sp)
                    Spacer(Modifier.width(6.dp))
                    Dot(if (c.bool(E.BOIL_RUN) == true) C.red else C.dim, 8.dp)
                }, if (bMode == "Termostat") "termostat" else bTxt.replace("wyłączone", "wyłączony").replace("załączone", "załączony"),
                    when (bMode) { "Termostat" -> C.orange; "Włącz" -> C.red; else -> C.grey }, false)
                val st = c.text(E.DRAIN_STATE)
                val (t, col) = when {
                    !link -> "brak połączenia" to C.grey
                    st == null -> (if (c.bool("switch/" + E.DRAIN) == true) "otwarty" else "zamknięty").let { it to (if (it == "otwarty") C.red else C.green) }
                    st.startsWith("Tryb ręczny") -> ("ręcznie · " + st.substringAfter("zawór ", "").ifEmpty { "?" }) to Color(0xFFFFD400)
                    st.startsWith("Otwieram") || st.startsWith("Zamykam") -> st to Color(0xFFFFD400)
                    st.contains("otwarty") -> "otwarty" to C.red
                    st.contains("zamknięty") -> "zamknięty" to C.green
                    else -> st to Color(0xFFFFD400)
                }
                Bar2(I.VALVE, C.brown, { Text("Zawór", color = C.text, fontSize = 15.sp) }, t, col, true)
            }
            Spacer(Modifier.width(10.dp))
            listOf(Triple("czysta", E.FRESH, C.water), Triple("szara", E.GREY, C.brown)).forEach { (n, k, col) ->
                val v = if (link) c.num(k) else null
                Column(Modifier.padding(start = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    MiniTank(v, col)
                    Text(v?.let { "${it.toInt()}%" } ?: "--%", color = C.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(n, color = C.grey, fontSize = 12.sp)
                }
            }
        }
    }
}

/** Pasek w kaflu Woda: ikona + 2 linie (nazwa / stan); Bojler i Zawór mają jednakową wysokość. */
@Composable
private fun Bar2(icon: Int, iconColor: Color, line1: @Composable RowScope.() -> Unit, line2: String, line2Color: Color, bold: Boolean) {
    Row(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).background(HB).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Mdi(icon, iconColor, 24.sp)
        Spacer(Modifier.width(10.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, content = line1)
            Text(line2, color = line2Color, fontSize = 15.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun MiniTank(percent: Double?, color: Color) {
    Box(Modifier.width(48.dp).height(96.dp).clip(RoundedCornerShape(9.dp)).background(C.tankBg)
        .border(3.dp, C.tankBorder, RoundedCornerShape(9.dp)).padding(5.dp), contentAlignment = Alignment.BottomCenter) {
        val f = ((percent ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat()
        if (f > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(f).clip(RoundedCornerShape(5.dp)).background(color))
    }
}

private val SEGC = listOf(0xFFD32F2F, 0xFFE64A19, 0xFFF57C00, 0xFFFB8C00, 0xFFFFA000, 0xFFFFC107, 0xFFFDD835, 0xFFD4E157, 0xFF9CCC65, 0xFF7CB342, 0xFF7CB342)

@Composable
private fun BatteryTile(c: PanelClient, onClick: () -> Unit) {
    val link = c.text(E.TP_LINK)?.let { !it.contains("brak", true) } ?: false
    val soc = if (link) c.num(E.TP_SOC) else null
    val din = c.num(E.TP_IN) ?: 0.0; val dout = c.num(E.TP_OUT) ?: 0.0
    Tile(I.BATT_PLUS, C.green, "Bateria", onClick, link = (if (link) I.LINKV else I.LINKV_OFF) to (if (link) C.green else C.dim)) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
            Text(soc?.let { "${it.toInt()}%" } ?: "--", color = if (soc != null) C.text else C.grey, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            val (t, col) = when {
                !link -> "brak łącza" to C.dim
                soc == null -> "brak danych" to C.dim
                din >= 10 -> "ładuje" to C.blue
                c.text(E.TP_LOCK) == "zablokowane" -> "blokada" to C.red
                dout >= 10 -> "rozładowuje" to C.amber
                else -> "czuwa" to C.grey
            }
            Text(t, color = col, fontSize = 15.sp, modifier = Modifier.padding(bottom = 9.dp))
            Spacer(Modifier.weight(1f))
            val grid = link && c.bool(E.TP_230) == true
            Row(Modifier.padding(bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Mdi(I.PLUG, if (grid) Color.White else C.dim, 17.sp)
                Text(" 230 V", color = if (grid) Color.White else C.dim, fontSize = 15.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (i in 0 until 11) {
                val lit = soc != null && (i + 0.5) * (100.0 / 11.0) <= soc
                Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(3.dp)).background(if (lit) Color(SEGC[i]) else C.border))
            }
        }
        Divider()
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.Bottom) {
            Text(if (link) String.format(Locale.US, "%04d", c.num(E.TP_IN)?.toInt()?.coerceIn(0, 9999) ?: 0) else "----", color = C.blue, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            Text(" W", color = C.blue, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 7.dp))
            Spacer(Modifier.weight(1f))
            Text(if (link) String.format(Locale.US, "%04d", c.num(E.TP_OUT)?.toInt()?.coerceIn(0, 9999) ?: 0) else "----", color = C.red, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            Text(" W", color = C.red, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 7.dp))
        }
    }
}

@Composable
private fun PositionTile(c: PanelClient, onClick: () -> Unit) {
    Tile(I.RV, C.grey, "Pozycja", onClick) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceAround) {
            CamperWheels(c.num(E.LIFT_FL), c.num(E.LIFT_FR), c.num(E.LIFT_RL), c.num(E.LIFT_RR))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val p = c.num(E.PITCH); val r = c.num(E.ROLL)
                LevelCircle(p, r, Modifier.size(112.dp))
                Text(if (p != null && r != null) String.format(Locale.US, "%+.1f° · %+.1f°", p, r) else "—", color = C.grey, fontSize = 12.sp)
            }
        }
        HBar(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            Mdi(I.GPS, C.blue, 15.sp)
            Text("  " + gpsShort(c), color = C.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
        }
    }
}

/** Kamper z góry z liczbą cm do podłożenia przy każdym kole (pełne cm, pomarańczowy powyżej 1 cm). */
@Composable
private fun CamperWheels(fl: Double?, fr: Double?, rl: Double?, rr: Double?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(verticalArrangement = Arrangement.spacedBy(30.dp), horizontalAlignment = Alignment.End) { WheelCm(fl); WheelCm(rl) }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.width(52.dp).height(96.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val wpx = 8.dp.toPx(); val hpx = 22.dp.toPx(); val wheel = Color(0xFF3D5066)
                fun wh(x: Float, y: Float) = drawRoundRect(wheel, Offset(x, y), androidx.compose.ui.geometry.Size(wpx, hpx), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
                wh(-1f, 14.dp.toPx()); wh(size.width - wpx + 1f, 14.dp.toPx())
                wh(-1f, size.height - 12.dp.toPx() - hpx); wh(size.width - wpx + 1f, size.height - 12.dp.toPx() - hpx)
            }
            Box(Modifier.padding(horizontal = 4.dp).fillMaxSize().clip(RoundedCornerShape(16.dp, 16.dp, 8.dp, 8.dp)).background(C.tankBg)
                .border(2.dp, Color(0xFF4A5D73), RoundedCornerShape(16.dp, 16.dp, 8.dp, 8.dp))) {
                Box(Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp).fillMaxWidth().height(14.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF33475B)))
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(30.dp)) { WheelCm(fr); WheelCm(rr) }
    }
}

@Composable
private fun WheelCm(x: Double?) {
    val cm = x?.let { Math.round(it) }
    Text(cm?.let { String.format(Locale.US, "%02d", it) } ?: "--", color = when { cm == null -> C.dim; abs(cm) > 1 -> C.orange; else -> C.green },
        fontWeight = FontWeight.Bold, fontSize = 20.sp)
}

fun gpsShort(c: PanelClient): String {
    val lat = c.num(E.GPS_LAT); val lon = c.num(E.GPS_LON)
    if (lat == null || lon == null) return "brak GPS"
    return String.format(Locale.US, "%.4f %s, %.4f %s", abs(lat), if (lat >= 0) "N" else "S", abs(lon), if (lon >= 0) "E" else "W")
}

/** Okrąg poziomicy: kulka przesuwa się zgodnie z przechyłem (pełna skala ±5°). */
@Composable
fun LevelCircle(pitch: Double?, roll: Double?, modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val ctr = Offset(size.width / 2f, size.height / 2f)
        drawCircle(Color(0xFF243243), r, ctr)
        drawCircle(Color(0xFF4A5D73), r, ctr, style = Stroke(1.5f))
        drawLine(Color(0xFF3D5066), Offset(ctr.x, ctr.y - r), Offset(ctr.x, ctr.y + r), 1.5f)
        drawLine(Color(0xFF3D5066), Offset(ctr.x - r, ctr.y), Offset(ctr.x + r, ctr.y), 1.5f)
        val target = r * 0.24f
        drawCircle(Color(0xFF7CD67C), target, ctr, style = Stroke(5f))
        if (pitch != null && roll != null) {
            val full = 5.0
            val dx = (roll / full).coerceIn(-1.0, 1.0).toFloat() * (r - target)
            val dy = (-pitch / full).coerceIn(-1.0, 1.0).toFloat() * (r - target)
            val ok = abs(pitch) < 0.5 && abs(roll) < 0.5
            drawCircle(if (ok) Color(0xFF7CD67C) else Color(0xFFFFB74D), r * 0.15f, Offset(ctr.x + dx, ctr.y + dy))
        }
    }
}
