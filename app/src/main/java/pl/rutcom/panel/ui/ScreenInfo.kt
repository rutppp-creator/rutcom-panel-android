package pl.rutcom.panel.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.rutcom.panel.E
import pl.rutcom.panel.PanelClient
import java.util.Locale
import kotlin.math.abs

@Composable
fun ScreenInfo(c: PanelClient) {
    TempRow(I.HOME_T, C.amber, "Wewnątrz", c.num(E.T_IN))
    TempRow(I.THERMO, C.blue, "Na zewnątrz", c.num(E.T_OUT))
    TempRow(I.HOT_WATER, C.red, "Ciepła woda", c.num(E.T_WATER))

    // Bateria (stacja Tallpower)
    val linkOk = c.text(E.TP_LINK)?.let { !it.contains("brak", true) } ?: false
    Card {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Mdi(I.BATT_PLUS, C.green, 22.sp)
                    Text("  Stan baterii", color = C.label, fontSize = 16.sp)
                }
                if (linkOk) Text(c.num(E.TP_RSSI)?.let { "${it.toInt()} dBm" } ?: "", color = C.grey, fontSize = 13.sp)
                else Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(C.dim, 8.dp); Text(" brak łącza", color = C.grey, fontSize = 13.sp)
                }
            }
            Mdi(if (linkOk) I.LINK else I.LINK_OFF, if (linkOk) C.green else C.grey, 20.sp, Modifier.align(Alignment.TopEnd))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (linkOk) c.num(E.TP_SOC)?.let { "${it.toInt()}%" } ?: "—" else "--", color = C.text, fontSize = 56.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(watts(if (linkOk) c.num(E.TP_IN) else null), color = C.blue, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(watts(if (linkOk) c.num(E.TP_OUT) else null), color = C.red, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
        Card(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) { Mdi(I.GAUGE, C.grey, 14.sp); Text(" Ciśnienie", color = C.grey, fontSize = 13.sp) }
            Text(c.num(E.PRESSURE)?.let { "${it.toInt()} hPa" } ?: "—", color = C.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp)); Divider(); Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { Mdi(I.HUMID, C.blue, 14.sp); Text(" Wilgotność", color = C.grey, fontSize = 13.sp) }
            Text(c.num(E.HUMIDITY)?.let { "${it.toInt()} %" } ?: "—", color = C.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        Card(Modifier.weight(1f).fillMaxHeight()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                LevelCircle(c.num(E.PITCH), c.num(E.ROLL), Modifier.size(96.dp))
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Mdi(I.GPS, C.blue, 14.sp)
                    Text(" " + gpsShort(c), color = C.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Pasek stanów: Ogrzewanie / Webasto / Bojler
    Card(pad = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
        StatusRow(I.HEAT, C.amber, "Ogrzewanie", c.text("select/" + E.HEAT_MODE)?.lowercase(), C.orange, workDot = if (c.bool(E.HEAT_RUN) == true) C.red else C.dim)
        Divider()
        val wState = c.text(E.WEB_STATE)
        val wMount = c.bool("switch/" + E.WEB_MOUNTAIN) == true
        val wColor = webastoColor(wState)
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Mdi(I.FAN, C.fanOrange, 24.sp)
            Text("  Webasto ", color = C.text, fontSize = 17.sp)
            if (wMount) Mdi(I.MOUNTAIN, C.blue, 16.sp)
            Spacer(Modifier.weight(1f))
            if (c.bool(E.WEB_LINK) == false) {
                Dot(C.dim); Spacer(Modifier.width(6.dp))
                Text("brak sygnału", color = C.grey, fontSize = 16.sp)
                Spacer(Modifier.width(6.dp)); Mdi(I.LINK_OFF, C.grey, 16.sp)
            } else {
                Dot(wColor); Spacer(Modifier.width(6.dp))
                Text(wState ?: "—", color = wColor, fontSize = 16.sp)
                if (wState == "załączone" || wState == "rozruch") c.num("number/" + E.WEB_LEVEL)?.let { Text("  moc ${it.toInt()}", color = C.text, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
        }
        Divider()
        StatusRow(I.BOILER, C.red, "Bojler", c.text("select/" + E.BOIL_MODE)?.lowercase(), C.orange, workDot = if (c.bool(E.BOIL_RUN) == true) C.red else C.dim, masculine = true)
    }
}

@Composable
private fun TempRow(icon: Int, color: Color, name: String, v: Double?) {
    Card(pad = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mdi(icon, color, 28.sp, Modifier.width(38.dp))
            Text(name, color = C.label, fontSize = 17.sp, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
            Text(fmt(v, 1, "°C"), color = C.text, fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun StatusRow(icon: Int, iconColor: Color, name: String, mode: String?, modeColor: Color, workDot: Color, masculine: Boolean = false) {
    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Mdi(icon, iconColor, 24.sp)
        Text("  $name", color = C.text, fontSize = 17.sp)
        Spacer(Modifier.weight(1f))
        val mc = when (mode) { "wyłącz", null -> C.dim; "włącz" -> C.red; else -> modeColor }
        Dot(mc); Spacer(Modifier.width(6.dp))
        val e = if (masculine) "y" else "e"
        Text(when (mode) { "wyłącz" -> "wyłączon$e"; "włącz" -> "załączon$e"; null -> "—"; else -> mode }, color = mc, fontSize = 16.sp)
        Spacer(Modifier.width(10.dp)); Dot(workDot)
    }
}

/** Moc jak na panelu: 4 cyfry z zerami ("0035 W"), bez danych "---- W". */
private fun watts(v: Double?) = if (v == null) "---- W" else String.format(Locale.US, "%04d W", v.toInt().coerceIn(0, 9999))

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
