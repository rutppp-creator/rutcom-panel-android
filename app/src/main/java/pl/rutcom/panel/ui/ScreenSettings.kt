package pl.rutcom.panel.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import pl.rutcom.panel.BuildConfig
import pl.rutcom.panel.ConnMode
import pl.rutcom.panel.Connection
import pl.rutcom.panel.E
import pl.rutcom.panel.Link
import pl.rutcom.panel.PanelClient
import pl.rutcom.panel.Prefs
import pl.rutcom.panel.WgTunnel
import kotlin.math.roundToInt

@Composable
fun ScreenSettings(conn: Connection, onScanQr: () -> Unit) {
    val c = conn.client
    val on = conn.connected
    Card {
        Text("PANEL", color = C.label, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        NumSlider(c, E.BRIGHTNESS, I.BRIGHT, C.yellow, "%", 10f, 100f, 5f, on)
        NumSlider(c, E.TIMEOUT, I.TIMER, C.green, " min", 0f, 30f, 1f, on)
        val rssi = c.num(E.WIFI_RSSI)
        val up = c.num("sensor/" + E.UPTIME)
        Text(
            "Wi-Fi panelu: ${rssi?.let { "${it.toInt()} dBm" } ?: "—"}\nCzas pracy: ${up?.let { uptime(it) } ?: "—"}",
            color = C.grey, fontSize = 13.sp, lineHeight = 20.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("VPN panelu", color = C.text, fontSize = 15.sp); Spacer(Modifier.weight(1f))
            Toggle(c.bool("switch/" + E.VPN_EN), on && conn.link == Link.LOCAL) { c.switch(E.VPN_EN, it) }
        }
        if (conn.link == Link.VPN) Text("VPN panelu można wyłączyć tylko w sieci kampera.", color = C.dim, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        HoldBtn("Przytrzymaj: restart panelu", Color(0xFF6A3D7A), Modifier.fillMaxWidth(), icon = I.RESTART, enabled = on) {
            c.switch(E.RESTART, true)
        }
    }

    var editOpen by remember { mutableStateOf(false) }
    var urlsOpen by remember { mutableStateOf(false) }
    val p = conn.prefs
    var mode by remember { mutableStateOf(p.mode) }
    var downOnClose by remember { mutableStateOf(p.tunnelDownOnClose) }
    Card {
        Text("POŁĄCZENIE APLIKACJI", color = C.label, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(ConnMode.AUTO to "Auto", ConnMode.LOCAL to "Wi-Fi", ConnMode.VPN to "VPN").forEach { (m, l) ->
                Btn(l, Modifier.weight(1f), selected = mode == m, height = 38.dp) { mode = m; p.mode = m; conn.reconfigure() }
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.clickable { urlsOpen = true }) {
            Column {
                KV("W kamperze (Wi-Fi)", conn.localAddr.removePrefix("http://"))
                Text(when (conn.localSource) {
                    "panel" -> "adres podany przez panel"
                    "siec" -> "znaleziony w sieci Wi-Fi"
                    "reczny" -> "wpisany ręcznie"
                    else -> "adres domyślny"
                }, color = C.grey, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                KV("Zdalnie (WireGuard)", p.vpnUrl.removePrefix("http://"))
            }
        }
        Spacer(Modifier.height(6.dp))
        Btn(if (conn.searching) "Szukam panelu…" else "Szukaj panelu w Wi-Fi", Modifier.fillMaxWidth(), height = 40.dp,
            enabled = !conn.searching, icon = I.WIFI, iconColor = C.blue) { conn.searchNow() }
        conn.searchResult?.let { Text(it, color = C.grey, fontSize = 12.sp) }
        Spacer(Modifier.height(4.dp))
        val wgOk = p.wgConfig.isNotBlank()
        KV("Tunel", when {
            !wgOk -> "brak kluczy"
            conn.wg.isUp -> "aktywny"
            else -> "wyłączony"
        }, if (conn.wg.isUp) C.green else if (!wgOk) C.red else C.grey)
        conn.tunnelError?.let { Text(it, color = C.red, fontSize = 12.sp) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Rozłącz tunel po zamknięciu", color = C.text, fontSize = 15.sp); Spacer(Modifier.weight(1f))
            Toggle(downOnClose) { downOnClose = it; p.tunnelDownOnClose = it }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Import QR", Modifier.weight(1f), icon = I.QR, onClick = onScanQr)
            Btn("Edytuj klucze", Modifier.weight(1f), icon = I.KEY) { editOpen = true }
        }
    }
    Text("RUTCOM Panel · wersja ${BuildConfig.VERSION_NAME}" + (c.text(E.FW)?.let { " · panel $it" } ?: ""), color = C.grey, fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)

    if (editOpen) WgEditDialog(conn) { editOpen = false }
    if (urlsOpen) UrlsDialog(conn) { urlsOpen = false }
}

private fun uptime(s: Double): String {
    val t = s.toLong(); val d = t / 86400; val h = (t % 86400) / 3600; val m = (t % 3600) / 60
    return "$d d $h h $m min"
}

@Composable
private fun NumSlider(c: PanelClient, name: String, icon: Int, color: Color, unit: String, min: Float, max: Float, step: Float, enabled: Boolean) {
    val remote = c.num("number/$name")?.toFloat()
    var local by remember { mutableStateOf<Float?>(null) }
    val v = local ?: remote
    Row(verticalAlignment = Alignment.CenterVertically) {
        Mdi(icon, color, 20.sp); Spacer(Modifier.width(8.dp))
        Text(name, color = C.text, fontSize = 15.sp); Spacer(Modifier.weight(1f))
        Text(v?.let { "${it.roundToInt()}$unit" } ?: "—", color = C.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
    Slider(
        value = v ?: min, onValueChange = { local = (it / step).roundToInt() * step },
        onValueChangeFinished = { local?.let { c.number(name, it.toDouble()) }; local = null },
        valueRange = min..max, enabled = enabled && remote != null,
        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = color, inactiveTrackColor = C.track,
            activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent)
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = C.text, unfocusedTextColor = C.text, focusedBorderColor = C.blue, unfocusedBorderColor = C.border,
    focusedLabelColor = C.blue, unfocusedLabelColor = C.grey, cursorColor = C.blue
)

@Composable
private fun WgEditDialog(conn: Connection, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf(conn.prefs.wgConfig.ifBlank { Prefs.template() }) }
    var err by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(12.dp)) {
            Card {
                Title(I.KEY, C.amber, "Klucze WireGuard") { Box(Modifier.clickable { onClose() }) { Mdi(I.CLOSE, C.grey, 24.sp) } }
                Text("Konfiguracja w formacie WireGuard. Zostaje tylko w tym telefonie.", color = C.grey, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text, onValueChange = { text = it; err = null },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 340.dp).verticalScroll(rememberScrollState()),
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = C.text),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                    colors = fieldColors()
                )
                err?.let { Text(it, color = C.red, fontSize = 12.sp) }
                Spacer(Modifier.height(8.dp))
                Btn("Nowe klucze telefonu", Modifier.fillMaxWidth(), icon = I.KEY) {
                    val (priv, pub) = WgTunnel.newKeys()
                    text = if (Regex("(?m)^\\s*PrivateKey\\s*=.*$").containsMatchIn(text))
                        text.replace(Regex("(?m)^\\s*PrivateKey\\s*=.*$"), "PrivateKey = $priv")
                    else Prefs.template(priv)
                    copy(ctx, pub)
                    Toast.makeText(ctx, "Klucz publiczny telefonu skopiowany – dodaj go jako peer na serwerze", Toast.LENGTH_LONG).show()
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Kopiuj klucz publ.", Modifier.weight(1f)) {
                        WgTunnel.publicKeyOf(text)?.let { copy(ctx, it); Toast.makeText(ctx, "Skopiowano: $it", Toast.LENGTH_LONG).show() }
                            ?: run { err = "Najpierw wpisz albo wygeneruj PrivateKey" }
                    }
                    Btn("Zapisz", Modifier.weight(1f), selected = true) {
                        val e = WgTunnel.validate(text)
                        if (e != null) err = "Błąd: $e" else { conn.prefs.wgConfig = text.trim(); conn.reconfigure(); onClose() }
                    }
                }
            }
        }
    }
}

@Composable
private fun UrlsDialog(conn: Connection, onClose: () -> Unit) {
    var local by remember { mutableStateOf(conn.prefs.localUrl) }
    var vpn by remember { mutableStateOf(conn.prefs.vpnUrl) }
    Dialog(onDismissRequest = onClose) {
        Card {
            Title(I.WIFI, C.blue, "Adresy panelu") { Box(Modifier.clickable { onClose() }) { Mdi(I.CLOSE, C.grey, 24.sp) } }
            OutlinedTextField(local, { local = it }, label = { Text("W kamperze (Wi-Fi)") }, singleLine = true, colors = fieldColors(), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vpn, { vpn = it }, label = { Text("Przez WireGuard") }, singleLine = true, colors = fieldColors(), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Btn("Zapisz", Modifier.fillMaxWidth(), selected = true) {
                fun norm(s: String) = s.trim().let { if (it.startsWith("http")) it else "http://$it" }
                conn.setManualUrls(norm(local), norm(vpn)); onClose()
            }
        }
    }
}

private fun copy(ctx: Context, s: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("WireGuard", s))
}
