package pl.rutcom.panel

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet4Address
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Szukanie panelu w sieci Wi-Fi, do której jest podłączony telefon (router kampera albo hotspot "RUTCOM panel").
 * Sprawdza adresy z tej samej podsieci /24: panel odpowiada na GET /sensor/Czas pracy.
 */
class PanelFinder(private val ctx: Context) {

    /** Sieć Wi-Fi telefonu: (sieć, adres IPv4 telefonu) albo null, gdy telefon nie jest w Wi-Fi. */
    fun wifi(): Pair<Network, Inet4Address>? {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return null
        @Suppress("DEPRECATION")
        for (n in cm.allNetworks) {
            val caps = cm.getNetworkCapabilities(n) ?: continue
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
            val addr = cm.getLinkProperties(n)?.linkAddresses?.map { it.address }?.filterIsInstance<Inet4Address>()?.firstOrNull() ?: continue
            return n to addr
        }
        return null
    }

    /** Klucz sieci (podsieć /24) – żeby nie szukać w kółko w tej samej sieci. */
    fun subnetKey(): String? = wifi()?.second?.hostAddress?.substringBeforeLast('.')

    /** Zwraca "http://a.b.c.d" panelu albo null. Trwa do kilku sekund. */
    suspend fun find(): String? = withContext(Dispatchers.IO) {
        val (net, me) = wifi() ?: return@withContext null
        val http = OkHttpClient.Builder()
            .socketFactory(net.socketFactory)
            .connectTimeout(700, TimeUnit.MILLISECONDS)
            .readTimeout(1500, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
        val prefix = me.hostAddress!!.substringBeforeLast('.')
        val mine = me.hostAddress!!.substringAfterLast('.').toInt()
        // najpierw typowe adresy (brama/hotspot .1), potem reszta podsieci
        val order = (listOf(1) + (2..254)).filter { it != mine }
        val found = AtomicReference<String?>(null)
        val sem = Semaphore(40)
        coroutineScope {
            order.map { h ->
                async {
                    if (found.get() != null) return@async
                    sem.withPermit {
                        if (found.get() != null) return@withPermit
                        val url = "http://$prefix.$h"
                        if (isPanel(http, url)) found.compareAndSet(null, url)
                    }
                }
            }.awaitAll()
        }
        http.dispatcher.executorService.shutdown()
        http.connectionPool.evictAll()
        found.get()
    }

    private fun isPanel(http: OkHttpClient, url: String): Boolean = runCatching {
        http.newCall(Request.Builder().url("$url/sensor/${E.UPTIME}").build()).execute().use { r ->
            r.isSuccessful && (r.body?.string() ?: "").contains(E.UPTIME)
        }
    }.getOrDefault(false)
}
