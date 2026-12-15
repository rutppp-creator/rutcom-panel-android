package pl.rutcom.panel

import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Stan encji panelu (ESPHome web_server v3): strumień zdarzeń /events + polecenia POST.
 * Klucz encji = "domena/nazwa z yaml", np. "sensor/Temperatura wewnątrz".
 */
class PanelClient(private val scope: CoroutineScope) {

    /** Surowe dane JSON każdej encji (aktualizowane na żywo). */
    val states = mutableStateMapOf<String, JSONObject>()

    private val http = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)          // strumień SSE trwa bez końca
        .retryOnConnectionFailure(false)
        .build()
    private val cmdHttp = http.newBuilder().readTimeout(6, TimeUnit.SECONDS).build()

    @Volatile var baseUrl: String? = null; private set
    private var source: EventSource? = null
    @Volatile var lastEventMs: Long = 0; private set

    /** Wywoływane przy każdym stanie encji (wątek sieciowy). */
    @Volatile var onState: ((String, JSONObject) -> Unit)? = null

    interface Listener {
        fun onOpen()
        fun onFailure(t: Throwable?)
    }

    fun connect(url: String, listener: Listener) {
        disconnect()
        baseUrl = url
        val req = Request.Builder().url("$url/events").header("Accept", "text/event-stream").build()
        source = EventSources.createFactory(http).newEventSource(req, object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {
                lastEventMs = System.currentTimeMillis()
                listener.onOpen()
            }
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                lastEventMs = System.currentTimeMillis()
                if (type == "state") handleState(data)
            }
            override fun onClosed(eventSource: EventSource) {
                if (source === eventSource) listener.onFailure(null)
            }
            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                if (source === eventSource) listener.onFailure(t)
            }
        })
    }

    fun disconnect() {
        val s = source
        source = null
        s?.cancel()
    }

    private fun handleState(data: String) {
        val j = runCatching { JSONObject(data) }.getOrNull() ?: return
        val id = j.optString("id")
        val nameId = j.optString("name_id")
        val key = when {
            nameId.contains('/') -> nameId
            id.contains('/') -> id
            j.has("name") && id.contains('-') -> id.substringBefore('-') + "/" + j.optString("name")
            else -> id
        }
        onState?.invoke(key, j)
        scope.launch(Dispatchers.Main) { states[key] = j }
    }

    // ---------- odczyt ----------
    fun has(key: String) = states.containsKey(key)

    fun num(key: String): Double? {
        val j = states[key] ?: return null
        val v = j.opt("value")
        val d = when (v) {
            is Number -> v.toDouble()
            is String -> v.toDoubleOrNull()
            else -> null
        } ?: j.optString("state").trim().split(' ').firstOrNull()?.replace(',', '.')?.toDoubleOrNull()
        return d?.takeIf { !it.isNaN() }
    }

    fun bool(key: String): Boolean? {
        val j = states[key] ?: return null
        val v = j.opt("value")
        if (v is Boolean) return v
        return when (j.optString("state").uppercase()) { "ON" -> true; "OFF" -> false; else -> null }
    }

    fun text(key: String): String? {
        val j = states[key] ?: return null
        val s = j.optString("state", "")
        if (s.isNotEmpty() && s != "null") return s
        val v = j.opt("value")
        return if (v == null || v == JSONObject.NULL) null else v.toString()
    }

    // ---------- polecenia ----------
    private fun post(domain: String, name: String, action: String, params: Map<String, String> = emptyMap()) {
        val base = baseUrl?.toHttpUrlOrNull() ?: return
        val b = base.newBuilder().addPathSegment(domain).addPathSegment(name).addPathSegment(action)
        params.forEach { (k, v) -> b.addQueryParameter(k, v) }
        val req = Request.Builder().url(b.build()).post(ByteArray(0).toRequestBody(null)).build()
        scope.launch(Dispatchers.IO) { runCatching { cmdHttp.newCall(req).execute().close() } }
    }

    fun switch(name: String, on: Boolean) = post("switch", name, if (on) "turn_on" else "turn_off")
    fun select(name: String, option: String) = post("select", name, "set", mapOf("option" to option))
    fun number(name: String, value: Double) =
        post("number", name, "set", mapOf("value" to (if (value % 1.0 == 0.0) value.toLong().toString() else value.toString())))
    fun press(name: String) = post("button", name, "press")

    /** Krótkie zapytanie do panelu: czas odpowiedzi w ms albo null. */
    fun ping(): Long? {
        val base = baseUrl?.toHttpUrlOrNull() ?: return null
        val url = base.newBuilder().addPathSegment("sensor").addPathSegment(E.UPTIME).build()
        val t0 = System.nanoTime()
        return runCatching {
            cmdHttp.newCall(Request.Builder().url(url).build()).execute().use { if (it.code in 200..499) (System.nanoTime() - t0) / 1_000_000 else null }
        }.getOrNull()
    }
}

/** Nazwy encji dokładnie jak w waveshare-5b.yaml. */
object E {
    const val T_IN = "sensor/Temperatura wewnątrz"
    const val T_OUT = "sensor/Temperatura na zewnątrz"
    const val T_WATER = "sensor/Temperatura ciepłej wody"
    const val PRESSURE = "sensor/Ciśnienie"
    const val HUMIDITY = "sensor/Wilgotność wewnątrz"
    const val FRESH = "sensor/Poziom czystej wody"
    const val GREY = "sensor/Poziom szarej wody"
    const val WIFI_RSSI = "sensor/Siła sygnału Wi-Fi"
    const val UPTIME = "Czas pracy"

    const val PITCH = "sensor/Przechył przód-tył"
    const val ROLL = "sensor/Przechył na bok"
    const val LIFT_FL = "sensor/Podłóż: lewe przednie"
    const val LIFT_FR = "sensor/Podłóż: prawe przednie"
    const val LIFT_RL = "sensor/Podłóż: lewe tylne"
    const val LIFT_RR = "sensor/Podłóż: prawe tylne"

    const val GPS_FIX = "sensor/GPS fix"
    const val GPS_LAT = "sensor/GPS szerokość"
    const val GPS_LON = "sensor/GPS długość"
    const val GPS_SPEED = "sensor/GPS prędkość"
    const val GPS_COURSE = "sensor/GPS kierunek"
    const val GPS_ALT = "sensor/GPS wysokość"
    const val GPS_SATS = "sensor/GPS satelity"

    // Ogrzewanie
    const val HEAT_MODE = "Ogrzewanie - tryb"
    const val HEAT_ON = "Ogrzewanie termostat: załączenie poniżej"
    const val HEAT_OFF = "Ogrzewanie termostat: wyłączenie powyżej"
    const val HEAT_RUN = "binary_sensor/Ogrzewanie pracuje"

    // Bojler
    const val BOIL_MODE = "Bojler - tryb"
    const val BOIL_ON = "Bojler termostat: załączenie poniżej"
    const val BOIL_OFF = "Bojler termostat: wyłączenie powyżej"
    const val BOIL_RUN = "binary_sensor/Bojler grzeje"

    // Webasto
    const val WEB_MODE = "Webasto - tryb"
    const val WEB_ON = "Webasto termostat: załączenie poniżej"
    const val WEB_OFF = "Webasto termostat: wyłączenie powyżej"
    const val WEB_LEVEL = "Webasto poziom mocy"
    const val WEB_MOUNTAIN = "Webasto tryb górski"
    const val WEB_STATE = "text_sensor/Webasto stan"
    const val WEB_STAGE = "text_sensor/Webasto etap"
    const val WEB_ERR = "text_sensor/Webasto błąd"
    const val WEB_TEMP = "sensor/Webasto temperatura komory"
    const val WEB_VOLT = "sensor/Webasto napięcie"
    const val WEB_FAN = "binary_sensor/Webasto wentylator"
    const val WEB_PUMP = "binary_sensor/Webasto pompka paliwa"
    const val WEB_GLOW = "binary_sensor/Webasto świeca żarowa"
    const val WEB_LINK = "binary_sensor/Webasto przewód danych"

    // Woda
    const val DRAIN = "Spust szarej wody"                      // switch: on = otwarty
    const val DRAIN_STATE = "text_sensor/Spust - stan"
    const val WATER_LINK = "binary_sensor/Woda - połączenie"

    // Zasilanie (stacja Tallpower przez C3)
    const val TP_LINK = "text_sensor/Stacja - połączenie"
    const val TP_RSSI = "sensor/Stacja - sygnał łącza"
    const val TP_CH = "sensor/Stacja - kanał łącza"     // od wersji panelu z tą encją
    const val TP_SOC = "sensor/Naładowanie"
    const val TP_ETA = "text_sensor/Czas do pełna / rozładowania"
    const val TP_IN = "sensor/Moc wejścia"
    const val TP_IN_AC = "sensor/Ładowanie z sieci 230 V"
    const val TP_IN_DC = "sensor/Ładowanie z MPPT (PV, alternator)"
    const val TP_OUT = "sensor/Moc wyjścia"
    const val TP_OUT_AC = "sensor/Wyjście AC"
    const val TP_OUT_DC = "sensor/Wyjście DC 12 V"
    const val TP_OUT_USB = "sensor/USB"
    const val TP_DC_V = "sensor/DC 12 V - napięcie"
    const val TP_DC_STATE = "text_sensor/DC 12 V - stan"
    const val TP_BAT_V = "sensor/Bateria - napięcie"
    const val TP_BAT_A = "sensor/Bateria - prąd"
    const val TP_CELL_DIFF = "sensor/Różnica ogniw"
    const val TP_BAT_TEMP = "text_sensor/Bateria - temperatura"
    const val TP_CELLS_RANGE = "text_sensor/Ogniwa w przedziale"
    const val TP_LOCK = "text_sensor/Blokada ładowania"        // nieznana / brak danych / zablokowane / odblokowane
    const val TP_LOCK_THR = "text_sensor/Progi blokady"
    const val TP_230 = "binary_sensor/230 V podłączone"
    const val TP_INV = "binary_sensor/Przetwornica AC"
    const val TP_MPPT = "binary_sensor/MPPT ładuje"
    const val TP_THR_ON = "Blokuj ładowanie od SOC"            // number
    const val TP_THR_OFF = "Odblokuj ładowanie poniżej SOC"    // number
    const val TP_UNLOCK = "Zdejmij blokadę ładowania"          // button
    fun cell(i: Int) = "sensor/Ogniwo $i"

    // Ustawienia
    const val BRIGHTNESS = "Jasność ekranu"
    const val TIMEOUT = "Wygaszanie ekranu"
    const val WHEELBASE = "Rozstaw osi"
    const val TRACK_F = "Rozstaw kół przód"
    const val TRACK_R = "Rozstaw kół tył"
    const val LEVEL_ZERO = "Zeruj poziomicę"
    const val WIFI_EN = "Wi-Fi włączone"
    const val VPN_EN = "VPN włączony"
    const val RESTART = "Restart sterownika"
    const val FW = "text_sensor/Wersja firmware"
    const val IP = "text_sensor/Adres IP"          // adres panelu w sieci Wi-Fi kampera
}
