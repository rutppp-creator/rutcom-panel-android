package pl.rutcom.panel.ui

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.rutcom.panel.FcDay
import pl.rutcom.panel.Weather
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

// Kolory jak na ekranie prognozy panelu (rutcom_pogoda.h)
fun tempColor(t: Double): Color = when {
    t.isNaN() -> C.grey
    t <= -5 -> Color(0xFF7FB2FF); t <= 0 -> C.blue; t < 10 -> C.green
    t < 20 -> Color(0xFFFFD54F); t < 28 -> C.orange; else -> C.red
}
fun windColor(w: Double): Color = when {
    w.isNaN() || w < 20 -> Color(0xFF9FB3C8); w < 40 -> Color(0xFFFFD54F); w < 60 -> C.orange; else -> C.red
}
private val GREY_FILTER = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun WxIcon(code: Int, day: Boolean, size: Dp, grey: Boolean = false) {
    Image(painterResource(Weather.icon(code, day)), null, Modifier.size(size), colorFilter = if (grey) GREY_FILTER else null)
}

private fun deg(v: Double) = if (v.isNaN()) "—" else "${v.roundToInt()}°"

private fun localFmt(pattern: String, epochSec: Long, off: Int): String {
    val f = SimpleDateFormat(pattern, Locale("pl")); f.timeZone = TimeZone.getTimeZone("UTC")
    return f.format(Date((epochSec + off) * 1000))
}

@Composable
fun ScreenForecast(w: Weather) {
    val d = w.data
    val grey = w.failed && d != null
    if (d == null) {
        Card(pad = PaddingValues(16.dp, 28.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Mdi(I.NO_LINK, C.grey, 48.sp)
                Text(if (w.loading) "Pobieram prognozę…" else "Prognoza niedostępna", color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Open-Meteo, potrzebny internet w telefonie", color = C.grey, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Btn("Spróbuj teraz", Modifier.fillMaxWidth(), enabled = !w.loading) { w.refreshNow() }
            }
        }
        return
    }
    if (grey) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(Modifier.clip(RoundedCornerShape(50)).background(C.btn).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Mdi(I.NO_LINK, C.grey, 15.sp)
                Text(" brak internetu · prognoza z ${SimpleDateFormat("HH:mm", Locale.US).format(Date(d.fetchedMs))}", color = C.grey, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    val a = if (grey) 0.75f else 1f
    fun col(c: Color) = if (grey) C.grey else c

    // ---- bieżąca pogoda + 4 godziny ----
    Card(Modifier.alpha(a), pad = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        Text("${if (d.fromGps) "GPS" else "ostatnia pozycja"} · " + String.format(Locale.US, "%.2f %s %.2f %s",
            abs(d.lat), if (d.lat >= 0) "N" else "S", abs(d.lon), if (d.lon >= 0) "E" else "W"), color = C.grey, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            WxIcon(d.code, d.day, 64.dp, grey)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(if (d.temp.isNaN()) "—" else String.format(Locale.US, "%.1f°C", d.temp), color = col(tempColor(d.temp)), fontSize = 40.sp, fontWeight = FontWeight.Bold)
                Text("odczuwalna ${deg(d.feels)}C" + (if (d.hum >= 0) " · wilg. ${d.hum}%" else ""), color = C.grey, fontSize = 13.sp)
            }
        }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(Modifier.weight(1.6f)) {
                Text(Weather.arrow(d.dir) + " ", color = col(windColor(d.wind)), fontSize = 14.sp)
                Text("${d.wind.roundToInt()} km/h", color = col(windColor(d.wind)), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                Text(" ${Weather.dir8(d.dir)} · por. ${d.gust.roundToInt()}", color = C.grey, fontSize = 12.sp, maxLines = 1)
            }
            Chip(Modifier.weight(1f)) {
                Mdi(I.CLOUD, C.grey, 14.sp)
                Text(" ${if (d.cloud >= 0) d.cloud else "—"}%", color = C.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(" zachm.", color = C.grey, fontSize = 12.sp, maxLines = 1)
            }
            Chip(Modifier.weight(1f)) {
                Mdi(I.WATER, C.grey, 14.sp)
                Text(" " + (if (d.precip.isNaN()) "—" else String.format(Locale.US, "%.1f", d.precip)), color = C.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(" mm", color = C.grey, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(6.dp)); Divider()
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            d.hours.forEach { h ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(localFmt("HH:mm", h.t, d.off), color = C.grey, fontSize = 13.sp)
                    WxIcon(h.code, h.day, 34.dp, grey)
                    Text(deg(h.temp), color = col(tempColor(h.temp)), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (h.pp >= 0) Text("opady ${h.pp}%", color = C.grey, fontSize = 11.sp)
                }
            }
        }
        Text("Open-Meteo · aktualizacja ${SimpleDateFormat("HH:mm", Locale.US).format(Date(d.fetchedMs))}", color = C.grey, fontSize = 11.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }

    // ---- 5 dni ----
    d.days.forEachIndexed { i, day -> DayRow(day, i == 0, d.off, grey) }
}

@Composable
private fun Chip(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF223041)).padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, content = content)
}

@Composable
private fun DayRow(x: FcDay, today: Boolean, off: Int, grey: Boolean) {
    fun col(c: Color) = if (grey) C.grey else c
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().alpha(if (grey) 0.75f else 1f).clip(shape).background(C.card)
            .border(if (today) 1.5.dp else 1.dp, if (today && !grey) C.blue else C.border, shape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(52.dp)) {
            Text(if (today) "DZIŚ" else localFmt("EEE", x.t, off).uppercase(Locale("pl")).removeSuffix("."),
                color = if (today) col(C.blue) else C.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(localFmt("dd.MM", x.t, off), color = C.grey, fontSize = 12.sp)
        }
        WxIcon(x.code, true, 46.dp, grey)
        Spacer(Modifier.width(6.dp))
        Row(Modifier.width(84.dp), verticalAlignment = Alignment.Bottom) {
            Text(deg(x.tmax), color = col(tempColor(x.tmax)), fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Text(" / ", color = C.grey, fontSize = 15.sp)
            Text(deg(x.tmin), color = col(tempColor(x.tmin)), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Weather.arrow(x.dir) + " ", color = col(windColor(x.wind)), fontSize = 13.sp)
                Text("${if (x.wind.isNaN()) "—" else x.wind.roundToInt()}", color = col(windColor(x.wind)), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(" km/h por. ", color = C.grey, fontSize = 12.sp, maxLines = 1)
                Text("${if (x.gust.isNaN()) "—" else x.gust.roundToInt()}", color = col(windColor(x.gust)), fontSize = 12.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Mdi(I.WATER, col(C.blue), 12.sp)
                Text(" " + (if (x.rain.isNaN()) "—" else String.format(Locale.US, "%.1f", x.rain)), color = if (x.rain > 0) col(C.blue) else C.grey,
                    fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(" mm ", color = C.grey, fontSize = 12.sp)
                if (x.pp >= 0) Text("${x.pp}%", color = col(C.blue), fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                if (x.cloud >= 0) { Mdi(I.CLOUD, C.grey, 12.sp); Text(" ${x.cloud}%", color = C.grey, fontSize = 12.sp) }
            }
        }
    }
}
