package pl.rutcom.panel

import android.content.Context
import android.net.VpnService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import com.wireguard.crypto.KeyPair
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Tunel WireGuard wbudowany w aplikację (oficjalna biblioteka wireguard-android). */
class WgTunnel(ctx: Context) {
    private val app = ctx.applicationContext
    private val backend by lazy { GoBackend(app) }
    private val tunnel = object : Tunnel {
        override fun getName() = "rutcom"
        override fun onStateChange(newState: Tunnel.State) {}
    }
    @Volatile var isUp = false; private set

    fun up(configText: String) {
        val cfg = Config.parse(configText.byteInputStream())
        backend.setState(tunnel, Tunnel.State.UP, cfg)
        isUp = true
    }

    fun down() {
        if (!isUp) return
        runCatching { backend.setState(tunnel, Tunnel.State.DOWN, null) }
        isUp = false
    }

    companion object {
        fun validate(configText: String): String? =
            runCatching { Config.parse(configText.byteInputStream()); null }.getOrElse { it.message ?: "błędna konfiguracja" }

        /** Nowa para kluczy dla telefonu: (prywatny, publiczny) w base64. */
        fun newKeys(): Pair<String, String> {
            val kp = KeyPair()
            return kp.privateKey.toBase64() to kp.publicKey.toBase64()
        }

        fun publicKeyOf(configText: String): String? = runCatching {
            Config.parse(configText.byteInputStream()).`interface`.keyPair.publicKey.toBase64()
        }.getOrNull()
    }
}

enum class Link { CONNECTING, LOCAL, VPN, NONE }

/** Wybór drogi do panelu: najpierw Wi-Fi kampera, potem tunel WireGuard. Sam ponawia. */
class Connection(private val ctx: Context, private val scope: CoroutineScope) {
    val prefs = Prefs(ctx)
    val client = PanelClient(scope)
    val wg = WgTunnel(ctx)

    var link by mutableStateOf(Link.CONNECTING); private set
    var detail by mutableStateOf("łączę…"); private set
    var latencyMs by mutableLongStateOf(-1L); private set
    var lastDataMs by mutableLongStateOf(0L); private set
    var needVpnPermission by mutableStateOf(false); private set
    var tunnelError by mutableStateOf<String?>(null); private set
    var retryInSec by mutableStateOf(0); private set

    private var loop: Job? = null
    @Volatile private var lost = CompletableDeferred<Unit>()

    val connected get() = link == Link.LOCAL || link == Link.VPN

    fun start() {
        if (loop?.isActive == true) return
        loop = scope.launch { runLoop() }
    }

    fun stop(tunnelDown: Boolean) {
        loop?.cancel(); loop = null
        client.disconnect()
        if (tunnelDown) scope.launch(Dispatchers.IO) { wg.down() }
        link = Link.CONNECTING
    }

    fun retryNow() { stop(false); start() }

    fun vpnPermissionGranted() { needVpnPermission = false; retryNow() }

    /** Po zmianie ustawień: zamknij tunel (nowa konfiguracja) i połącz od nowa. */
    fun reconfigure() {
        stop(false)
        scope.launch {
            withContext(Dispatchers.IO) { wg.down() }
            start()
        }
    }

    private suspend fun open(url: String, timeoutMs: Long): Boolean {
        val opened = CompletableDeferred<Boolean>()
        lost = CompletableDeferred()
        val myLost = lost
        client.connect(url, object : PanelClient.Listener {
            override fun onOpen() { opened.complete(true) }
            override fun onFailure(t: Throwable?) { opened.complete(false); myLost.complete(Unit) }
        })
        val ok = withTimeoutOrNull(timeoutMs) { opened.await() } ?: false
        if (!ok) client.disconnect()
        return ok
    }

    private suspend fun tryConnect(): Boolean {
        val mode = prefs.mode
        link = Link.CONNECTING
        if (mode != ConnMode.VPN) {
            detail = "Wi-Fi kampera…"
            if (open(prefs.localUrl, 2500)) {
                withContext(Dispatchers.IO) { if (wg.isUp) wg.down() }
                link = Link.LOCAL; detail = "lokalnie"; return true
            }
        }
        if (mode == ConnMode.LOCAL) return false
        if (prefs.wgConfig.isBlank()) { tunnelError = "brak konfiguracji WireGuard"; return false }
        if (VpnService.prepare(ctx) != null) { needVpnPermission = true; tunnelError = "brak zgody na VPN"; return false }
        detail = "WireGuard…"
        if (!wg.isUp) {
            val err = withContext(Dispatchers.IO) { runCatching { wg.up(prefs.wgConfig); null }.getOrElse { it.message ?: it.javaClass.simpleName } }
            if (err != null) { tunnelError = "tunel: $err"; return false }
            delay(800)
        }
        tunnelError = null
        for (attempt in 1..2) {
            if (open(prefs.vpnUrl, 6000)) { link = Link.VPN; detail = "WireGuard"; return true }
        }
        tunnelError = "brak odpowiedzi panelu przez WireGuard"
        return false
    }

    private suspend fun runLoop() {
        var backoff = 3
        while (scope.isActive) {
            if (tryConnect()) {
                backoff = 3
                lastDataMs = System.currentTimeMillis()
                // Pilnowanie połączenia: ESPHome wysyła "ping" co ~10 s.
                while (true) {
                    val ended = withTimeoutOrNull(5000) { lost.await(); true } ?: false
                    if (ended) break
                    lastDataMs = client.lastEventMs
                    if (System.currentTimeMillis() - client.lastEventMs > 25_000) break
                    latencyMs = withContext(Dispatchers.IO) { client.ping() } ?: latencyMs
                }
                client.disconnect()
            }
            link = Link.NONE
            detail = "brak połączenia"
            for (s in backoff downTo 1) { retryInSec = s; delay(1000) }
            backoff = (backoff + 2).coerceAtMost(15)
        }
    }

    fun ensureVpnIntent() = VpnService.prepare(ctx)
}
