package pl.rutcom.panel

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.delay
import pl.rutcom.panel.ui.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var conn: Connection
    private lateinit var weather: Weather

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) conn.vpnPermissionGranted()
        else Toast.makeText(this, "Bez zgody na VPN aplikacja działa tylko w sieci kampera", Toast.LENGTH_LONG).show()
    }

    private val qrScan = registerForActivityResult(ScanContract()) { r ->
        val txt = r.contents ?: return@registerForActivityResult
        val err = WgTunnel.validate(txt)
        if (err != null) {
            Toast.makeText(this, "To nie jest konfiguracja WireGuard: $err", Toast.LENGTH_LONG).show()
        } else {
            conn.prefs.wgConfig = txt.trim()
            Toast.makeText(this, "Zaimportowano klucze WireGuard", Toast.LENGTH_SHORT).show()
            conn.reconfigure()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        conn = Connection(applicationContext, lifecycleScope)
        weather = Weather(applicationContext, lifecycleScope, conn.client)
        setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, 1f)) {
                App(conn, weather, ::askVpn, ::scanQr, ::exitApp)
            }
        }
    }

    override fun onStart() { super.onStart(); conn.start(); weather.start() }

    override fun onStop() {
        super.onStop()
        weather.stop()
        conn.stop(tunnelDown = conn.prefs.tunnelDownOnClose)
    }

    /** Zamknięcie aplikacji: rozłącza panel i tunel WireGuard, usuwa z ostatnich aplikacji. */
    private fun exitApp() {
        conn.stop(tunnelDown = true)
        finishAndRemoveTask()
    }

    private fun askVpn() { conn.ensureVpnIntent()?.let { vpnPermission.launch(it) } ?: conn.vpnPermissionGranted() }

    private fun scanQr() {
        qrScan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Zeskanuj kod QR WireGuard").setBeepEnabled(false).setOrientationLocked(false))
    }
}

/** Zakładki jak w panelu: tylko Informacje, GPS i Ustawienia; pozostałe ekrany otwierane z kafli Informacji. */
private val TABS = listOf(I.INFO to S.INFO, I.GPS to S.GPS, I.COG to S.SETTINGS)

@Composable
fun App(conn: Connection, weather: Weather, askVpn: () -> Unit, scanQr: () -> Unit, exit: () -> Unit) {
    var screen by rememberSaveable { mutableIntStateOf(S.INFO) }
    // systemowe "Wstecz" na każdym ekranie poza Informacjami wraca do Informacji
    androidx.activity.compose.BackHandler(enabled = screen != S.INFO) { screen = S.INFO }
    Column(Modifier.fillMaxSize().background(C.bg).systemBarsPadding()) {
        Header(conn, exit)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val showLost = !conn.connected && screen != S.SETTINGS && screen != S.FORECAST
            if (showLost) {
                NoConnection(conn, askVpn) { screen = S.SETTINGS }
            } else key(screen) {
                val scroll = rememberScrollState()
                val mod = if (screen == S.GPS) Modifier else Modifier.verticalScroll(scroll)
                Column(mod.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val c = conn.client
                    when (screen) {
                        S.INFO -> ScreenInfo(c, weather) { screen = it }
                        S.HEAT -> ScreenHeat(c)
                        S.POWER -> ScreenPower(c)
                        S.WATER -> ScreenWater(c)
                        S.LEVEL -> ScreenLevel(c)
                        S.GPS -> ScreenGps(c)
                        S.FORECAST -> ScreenForecast(weather)
                        else -> ScreenSettings(conn, scanQr)
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
        TabBar(screen) { screen = it }
    }
}

@Composable
private fun Header(conn: Connection, exit: () -> Unit) {
    var confirmExit by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo_rutcom), "RUTCOM", Modifier.height(22.dp))
        Spacer(Modifier.weight(1f))
        val (label, icon, ok) = when (conn.link) {
            Link.LOCAL -> Triple("Wi-Fi kampera", I.WIFI, true)
            Link.VPN -> Triple("VPN", I.VPN, true)
            Link.CONNECTING -> Triple("Łączę…", I.LINK, null)
            Link.NONE -> Triple("Brak", I.NO_LINK, false)
        }
        val fg = when (ok) { true -> C.green; false -> C.red; null -> C.amber }
        val bg = when (ok) { true -> Color(0xFF173323); false -> Color(0xFF3A1C1C); null -> Color(0xFF3A2E1C) }
        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Mdi(icon, fg, 16.sp); Spacer(Modifier.width(6.dp))
            Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(19.dp)).background(C.btn).clickable { confirmExit = true },
            contentAlignment = Alignment.Center) { Mdi(I.POWER_OFF, C.red, 22.sp) }
    }
    if (confirmExit) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { confirmExit = false }) {
            Card {
                Text("Zamknąć aplikację?", color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Połączenie z panelem i tunel WireGuard zostaną rozłączone.", color = C.grey, fontSize = 14.sp,
                    modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Anuluj", Modifier.weight(1f)) { confirmExit = false }
                    Btn("Zamknij", Modifier.weight(1f), bg = Color(0xFF8E2C2C)) { confirmExit = false; exit() }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 6.dp)) {
        val day = SimpleDateFormat("EEEE", Locale("pl")).format(now).uppercase(Locale("pl"))
        Text("$day · " + SimpleDateFormat("dd-MM-yyyy · HH:mm", Locale.US).format(now), color = C.grey, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        val right = when (conn.link) {
            Link.LOCAL, Link.VPN -> conn.prefs.let { if (conn.link == Link.LOCAL) it.localUrl else it.vpnUrl }.removePrefix("http://") +
                    (if (conn.latencyMs >= 0) " · ${conn.latencyMs} ms" else "")
            Link.CONNECTING -> conn.detail
            Link.NONE -> "ponawiam za ${conn.retryInSec} s"
        }
        Text(right, color = C.grey, fontSize = 13.sp)
    }
}

@Composable
private fun TabBar(screen: Int, onSelect: (Int) -> Unit) {
    // ekrany otwierane z kafli: po lewej "Zamknij · wróć do Informacji", podświetlone Informacje
    val sub = TABS.none { it.second == screen }
    val sel = if (sub) S.INFO else screen
    Row(Modifier.fillMaxWidth().height(84.dp).background(C.tabBg), verticalAlignment = Alignment.CenterVertically) {
        if (sub) {
            Row(
                Modifier.weight(1f).padding(start = 10.dp, end = 8.dp).height(60.dp).clip(RoundedCornerShape(12.dp))
                    .background(C.card).clickable { onSelect(S.INFO) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
            ) {
                Mdi(I.CLOSE, C.text, 24.sp)
                Text("  Zamknij", color = C.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(" · wróć", color = C.grey, fontSize = 13.sp)
            }
            Box(Modifier.width(1.dp).height(60.dp).background(C.border))
        }
        TABS.forEach { (icon, id) ->
            val on = id == sel
            Box(Modifier.then(if (sub) Modifier.width(66.dp) else Modifier.weight(1f)).fillMaxHeight().clickable { onSelect(id) }) {
                if (on) Box(Modifier.align(Alignment.TopCenter).padding(horizontal = 6.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(C.blue))
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Mdi(icon, if (on) C.blue else C.grey, 44.sp)
                }
            }
        }
    }
}

@Composable
private fun NoConnection(conn: Connection, askVpn: () -> Unit, openSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.Center) {
        Card(pad = PaddingValues(horizontal = 16.dp, vertical = 28.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (conn.link == Link.CONNECTING) {
                    Mdi(I.LINK, C.amber, 56.sp)
                    Text("Łączę z panelem…", color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(conn.detail, color = C.grey, fontSize = 14.sp)
                } else {
                    Mdi(I.NO_LINK, C.red, 56.sp)
                    Text("Brak połączenia z panelem", color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    val p = conn.prefs
                    val lines = buildList {
                        if (p.mode != ConnMode.VPN) add("Wi-Fi kampera: brak odpowiedzi z ${p.localUrl.removePrefix("http://")}")
                        if (p.mode != ConnMode.LOCAL) add("WireGuard: " + (conn.tunnelError ?: "brak odpowiedzi"))
                    }
                    Text(lines.joinToString("\n"), color = C.grey, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
                    if (conn.lastDataMs > 0) {
                        val ago = (System.currentTimeMillis() - conn.lastDataMs) / 60000
                        Text("Ostatnie dane: ${SimpleDateFormat("HH:mm", Locale.US).format(Date(conn.lastDataMs))} ($ago min temu)",
                            color = C.grey, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                    }
                    Spacer(Modifier.height(18.dp))
                    if (conn.needVpnPermission) {
                        Btn("Zezwól na VPN", Modifier.fillMaxWidth(), selected = true, onClick = askVpn)
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("Ponów teraz", Modifier.weight(1f), selected = !conn.needVpnPermission) { conn.retryNow() }
                        Btn("Ustawienia", Modifier.weight(1f), onClick = openSettings)
                    }
                }
            }
        }
    }
}
