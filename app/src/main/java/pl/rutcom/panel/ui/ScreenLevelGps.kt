package pl.rutcom.panel.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import pl.rutcom.panel.E
import pl.rutcom.panel.PanelClient
import java.util.Locale
import kotlin.math.abs

@Composable
fun ScreenLevel(c: PanelClient) {
    var dims by remember { mutableStateOf(false) }
    val pitch = c.num(E.PITCH); val roll = c.num(E.ROLL)
    Card {
        Title(I.RV, C.green, "Poziomowanie") {
            Text(String.format(Locale.US, "Przód/tył %+.1f° · Bok %+.1f°", pitch ?: 0.0, roll ?: 0.0), color = C.grey, fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            LevelCircle(pitch, roll, Modifier.size(240.dp))
            Text("P", color = C.grey, fontSize = 14.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp))
            Text("T", color = C.grey, fontSize = 14.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
        }
    }
    Card {
        Text("Pod koła podłóż", color = C.label, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(70.dp)) {
                Lift("L", c.num(E.LIFT_FL)); Lift("L", c.num(E.LIFT_RL))
            }
            Spacer(Modifier.width(14.dp))
            Box(Modifier.width(110.dp).height(180.dp)) {
                Box(Modifier.fillMaxSize().padding(horizontal = 7.dp).clip(RoundedCornerShape(30.dp, 30.dp, 10.dp, 10.dp))
                    .background(C.tankBg).border(2.dp, Color(0xFF4A5D73), RoundedCornerShape(30.dp, 30.dp, 10.dp, 10.dp))) {
                    Text("przód", color = C.grey, fontSize = 12.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
                }
                Wheel(c.num(E.LIFT_FL), Modifier.align(Alignment.TopStart).padding(top = 30.dp))
                Wheel(c.num(E.LIFT_FR), Modifier.align(Alignment.TopEnd).padding(top = 30.dp))
                Wheel(c.num(E.LIFT_RL), Modifier.align(Alignment.BottomStart).padding(bottom = 22.dp))
                Wheel(c.num(E.LIFT_RR), Modifier.align(Alignment.BottomEnd).padding(bottom = 22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(70.dp)) {
                Lift("P", c.num(E.LIFT_FR)); Lift("P", c.num(E.LIFT_RR))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HoldBtn("Przytrzymaj: zeruj", Color(0xFF2E7D32), Modifier.weight(1f)) { c.press(E.LEVEL_ZERO) }
            Btn("Wymiary kampera", Modifier.weight(1f), bg = Color(0xFF6D4C1E), height = 46.dp) { dims = true }
        }
    }
    if (dims) DimsDialog(c) { dims = false }
}

/** Podkładka w pełnych cm; pomarańczowy dopiero, gdy trzeba podłożyć ponad 1 cm. */
private fun liftCm(v: Double?): Long? = v?.let { Math.round(it) }
private fun liftColor(v: Double?) = liftCm(v).let { if (it == null) C.dim else if (abs(it) > 1) C.orange else C.green }

@Composable
private fun Lift(side: String, v: Double?) {
    Text("$side ${liftCm(v)?.let { "$it cm" } ?: "—"}", color = liftColor(v), fontWeight = FontWeight.Bold, fontSize = 17.sp)
}

@Composable
private fun Wheel(v: Double?, modifier: Modifier) {
    Box(modifier.width(14.dp).height(40.dp).clip(RoundedCornerShape(4.dp)).background(liftColor(v)))
}

@Composable
private fun DimsDialog(c: PanelClient, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Card {
            Title(I.RV, C.amber, "Wymiary kampera") { Box(Modifier.clickable { onClose() }) { Mdi(I.CLOSE, C.grey, 24.sp) } }
            Spacer(Modifier.height(8.dp))
            listOf(E.WHEELBASE, E.TRACK_F, E.TRACK_R).forEach { name ->
                val v = c.num("number/$name")
                Text(name, color = C.grey, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PmBtn("−", v != null) { v?.let { c.number(name, it - 5) } }
                    Text(v?.let { "${it.toInt()} mm" } ?: "—", color = C.text, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                        modifier = Modifier.width(110.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    PmBtn("+", v != null) { v?.let { c.number(name, it + 5) } }
                }
            }
        }
    }
}

@Composable
fun ScreenGps(c: PanelClient) {
    val ctx = LocalContext.current
    val lat = c.num(E.GPS_LAT); val lon = c.num(E.GPS_LON)
    val fix = c.num(E.GPS_FIX)
    val has = lat != null && lon != null && (fix ?: 0.0) >= 1
    var map by remember { mutableStateOf<MapView?>(null) }
    var centeredOnce by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, C.border, RoundedCornerShape(14.dp))) {
        AndroidView(factory = { context ->
            Configuration.getInstance().userAgentValue = context.packageName
            MapView(context).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(15.0)
                map = this
            }
        }, update = { mv ->
            if (has) {
                val p = GeoPoint(lat!!, lon!!)
                mv.overlays.removeAll { it is Marker }
                mv.overlays.add(Marker(mv).apply { position = p; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM); title = "Kamper" })
                if (!centeredOnce) { mv.controller.setCenter(p); centeredOnce = true }
                mv.invalidate()
            }
        }, modifier = Modifier.fillMaxSize())
        if (!has) Text("Brak pozycji GPS", color = C.text, modifier = Modifier.align(Alignment.Center).background(C.card).padding(10.dp))
        Text("© OpenStreetMap", color = Color(0xFF333333), fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mdi(I.MARKER, C.red, 22.sp); Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Pozycja", color = C.grey, fontSize = 14.sp)
                Text(if (has) String.format(Locale.US, "%.4f %s, %.4f %s", abs(lat!!), if (lat >= 0) "N" else "S", abs(lon!!), if (lon >= 0) "E" else "W") else "—",
                    color = C.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            Text(when { fix == null -> "—"; fix >= 3 -> "fix 3D"; fix >= 2 -> "fix 2D"; fix >= 1 -> "fix"; else -> "brak fix" },
                color = if ((fix ?: 0.0) >= 1) C.green else C.red, fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row {
            GpsItem(I.SPEED, C.amber, "Prędkość", c.num(E.GPS_SPEED)?.let { "${it.toInt()} km/h" }, Modifier.weight(1f))
            GpsItem(I.ALT, C.green, "Wysokość", c.num(E.GPS_ALT)?.let { "${it.toInt()} m n.p.m." }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row {
            GpsItem(I.COMPASS, C.grey, "Kierunek", c.num(E.GPS_COURSE)?.takeIf { (c.num(E.GPS_SPEED) ?: 0.0) > 2 }?.let { "${it.toInt()}°" }, Modifier.weight(1f))
            GpsItem(I.SAT, C.purple, "Satelity", c.num(E.GPS_SATS)?.toInt()?.toString(), Modifier.weight(1f))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn("Wyśrodkuj mapę", Modifier.weight(1f), bg = Color(0xFF1F5F6A), enabled = has) {
            if (has) map?.controller?.animateTo(GeoPoint(lat!!, lon!!))
        }
        Btn("Google Maps", Modifier.weight(1f), bg = Color(0xFF1F5F6A), enabled = has) {
            if (has) runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapsUrl(lat!!, lon!!)))) }
        }
    }
    // link do Map Google z pozycją kampera: dotknij = otwórz, przyciski = kopiuj / wyślij
    if (has) {
        val url = mapsUrl(lat!!, lon!!)
        Card(pad = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Mdi(I.MARKER, C.red, 18.sp)
                Text("  Link do Map Google", color = C.grey, fontSize = 14.sp)
            }
            Text(url, color = C.blue, fontSize = 15.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                modifier = Modifier.padding(vertical = 6.dp).clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Kopiuj link", Modifier.weight(1f), height = 40.dp) {
                    val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("Kamper", url))
                    android.widget.Toast.makeText(ctx, "Skopiowano link", android.widget.Toast.LENGTH_SHORT).show()
                }
                Btn("Wyślij link", Modifier.weight(1f), height = 40.dp) {
                    runCatching {
                        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "Kamper: $url"), "Wyślij pozycję kampera"))
                    }
                }
            }
        }
    }
}

/** Link do Map Google z pinezką w pozycji kampera (działa w aplikacji Mapy i w przeglądarce). */
fun mapsUrl(lat: Double, lon: Double) = String.format(Locale.US, "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f", lat, lon)

@Composable
private fun GpsItem(icon: Int, color: Color, label: String, value: String?, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Mdi(icon, color, 22.sp); Spacer(Modifier.width(8.dp))
        Column {
            Text(label, color = C.grey, fontSize = 14.sp)
            Text(value ?: "—", color = C.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}
