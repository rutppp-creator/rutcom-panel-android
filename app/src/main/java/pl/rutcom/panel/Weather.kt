package pl.rutcom.panel

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Prognoza pogody z Open-Meteo (bez klucza), pobierana przez telefon – te same dane co na ekranie panelu. */
data class FcHour(val t: Long, val temp: Double, val pp: Int, val code: Int, val day: Boolean)
data class FcDay(val t: Long, val tmax: Double, val tmin: Double, val rain: Double, val pp: Int, val wind: Double,
                 val gust: Double, val dir: Int, val cloud: Int, val code: Int)
data class Forecast(
    val fetchedMs: Long, val off: Int, val lat: Double, val lon: Double, val fromGps: Boolean,
    val temp: Double, val feels: Double, val hum: Int, val precip: Double, val code: Int, val cloud: Int,
    val wind: Double, val dir: Int, val gust: Double, val day: Boolean,
    val hours: List<FcHour>, val days: List<FcDay>
)

class Weather(ctx: Context, private val scope: CoroutineScope, private val client: PanelClient) {
    private val sp = ctx.getSharedPreferences("rutcom_pogoda", Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()

    var data by mutableStateOf<Forecast?>(null); private set
    /** Ostatnia próba się nie udała (brak internetu) – pokazujemy starą prognozę na szaro. */
    var failed by mutableStateOf(false); private set
    var loading by mutableStateOf(false); private set

    private var job: Job? = null
    private var noCloud = false

    init {
        // prognoza z poprzedniego uruchomienia (do pokazania bez internetu)
        sp.getString("json", null)?.let { j ->
            runCatching { parse(JSONObject(j), sp.getLong("fetched", 0), sp.getFloat("lat", 0f).toDouble(), sp.getFloat("lon", 0f).toDouble(), sp.getBoolean("gps", false)) }
                .getOrNull()?.let { data = it; failed = System.currentTimeMillis() - it.fetchedMs > 35 * 60_000L }
        }
    }

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            delay(1500)   // chwila na pozycję GPS z panelu
            while (isActive) {
                val ok = refresh()
                delay(if (ok) 30 * 60_000L else 5 * 60_000L)
            }
        }
    }

    fun stop() { job?.cancel(); job = null }

    fun refreshNow() { scope.launch { refresh() } }

    /** Pozycja: GPS kampera z panelu, a bez niego ostatnia zapamiętana. */
    private fun position(): Triple<Double, Double, Boolean> {
        val lat = client.num(E.GPS_LAT); val lon = client.num(E.GPS_LON)
        if (lat != null && lon != null && !(lat == 0.0 && lon == 0.0)) {
            sp.edit().putFloat("pos_lat", lat.toFloat()).putFloat("pos_lon", lon.toFloat()).apply()
            return Triple(lat, lon, true)
        }
        return Triple(sp.getFloat("pos_lat", 49.6021f).toDouble(), sp.getFloat("pos_lon", 20.9535f).toDouble(), false)
    }

    private suspend fun refresh(): Boolean {
        if (loading) return false
        loading = true
        val (lat, lon, gps) = position()
        val res = withContext(Dispatchers.IO) {
            var out: Pair<String, Forecast>? = null
            for (attempt in 0..1) {
                val url = String.format(Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,weather_code," +
                    "cloud_cover,wind_speed_10m,wind_direction_10m,wind_gusts_10m,is_day" +
                    "&hourly=temperature_2m,precipitation_probability,weather_code,is_day" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum," +
                    "precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max,wind_direction_10m_dominant%s" +
                    "&forecast_days=5&forecast_hours=16&timezone=auto&timeformat=unixtime",
                    lat, lon, if (noCloud) "" else ",cloud_cover_mean")
                val r = runCatching {
                    http.newCall(Request.Builder().url(url).header("User-Agent", "RUTCOM-Panel-Android").build()).execute().use { it.code to (it.body?.string() ?: "") }
                }.getOrNull() ?: break
                if (r.first == 400 && !noCloud) { noCloud = true; continue }
                if (r.first == 200) {
                    out = runCatching { r.second to parse(JSONObject(r.second), System.currentTimeMillis(), lat, lon, gps) }.getOrNull()
                }
                break
            }
            out
        }
        loading = false
        if (res == null) { failed = true; return false }
        sp.edit().putString("json", res.first).putLong("fetched", res.second.fetchedMs)
            .putFloat("lat", lat.toFloat()).putFloat("lon", lon.toFloat()).putBoolean("gps", gps).apply()
        data = res.second; failed = false
        return true
    }

    private fun parse(r: JSONObject, fetched: Long, lat: Double, lon: Double, gps: Boolean): Forecast {
        val off = r.optInt("utc_offset_seconds", 0)
        val c = r.getJSONObject("current")
        val now = c.optLong("time")
        val hours = ArrayList<FcHour>()
        r.optJSONObject("hourly")?.let { h ->
            val ht = h.getJSONArray("time")
            for (i in 0 until ht.length()) {
                if (hours.size >= 4) break
                val t = ht.getLong(i)
                if (t <= now) continue
                if (((t + off) / 3600 % 24) % 3 != 0L) continue
                hours += FcHour(t, h.getJSONArray("temperature_2m").optDouble(i), h.getJSONArray("precipitation_probability").optInt(i, -1),
                    h.getJSONArray("weather_code").optInt(i, 3), h.getJSONArray("is_day").optInt(i, 1) != 0)
            }
        }
        val d = r.getJSONObject("daily")
        val dt = d.getJSONArray("time")
        fun arr(k: String) = d.optJSONArray(k)
        val days = (0 until minOf(5, dt.length())).map { i ->
            FcDay(dt.getLong(i), arr("temperature_2m_max")?.optDouble(i) ?: Double.NaN, arr("temperature_2m_min")?.optDouble(i) ?: Double.NaN,
                arr("precipitation_sum")?.optDouble(i) ?: Double.NaN, arr("precipitation_probability_max")?.optInt(i, -1) ?: -1,
                arr("wind_speed_10m_max")?.optDouble(i) ?: Double.NaN, arr("wind_gusts_10m_max")?.optDouble(i) ?: Double.NaN,
                arr("wind_direction_10m_dominant")?.optInt(i, 0) ?: 0, arr("cloud_cover_mean")?.optInt(i, -1) ?: -1,
                arr("weather_code")?.optInt(i, 3) ?: 3)
        }
        require(days.isNotEmpty())
        return Forecast(fetched, off, lat, lon, gps,
            c.optDouble("temperature_2m"), c.optDouble("apparent_temperature"), c.optInt("relative_humidity_2m", -1),
            c.optDouble("precipitation"), c.optInt("weather_code", 3), c.optInt("cloud_cover", -1),
            c.optDouble("wind_speed_10m"), c.optInt("wind_direction_10m", 0), c.optDouble("wind_gusts_10m"),
            c.optInt("is_day", 1) != 0, hours, days)
    }

    companion object {
        /** Ikona Meteocons dla kodu pogody WMO (jak w panelu). */
        fun icon(code: Int, day: Boolean): Int = when (code) {
            0 -> if (day) R.drawable.pg_clear_day else R.drawable.pg_clear_night
            1, 2 -> if (day) R.drawable.pg_partly_cloudy_day else R.drawable.pg_partly_cloudy_night
            3 -> R.drawable.pg_overcast
            45, 48 -> R.drawable.pg_fog
            51, 53, 55 -> R.drawable.pg_drizzle
            56, 57, 66, 67 -> R.drawable.pg_sleet
            61, 63, 65, 80, 81, 82 -> R.drawable.pg_rain
            71, 73, 75, 77, 85, 86 -> R.drawable.pg_snow
            95, 96, 99 -> R.drawable.pg_thunderstorms_rain
            else -> R.drawable.pg_overcast
        }
        fun dir8(deg: Int): String = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[((deg % 360 + 360 + 22) % 360) / 45]
        /** Strzałka w kierunku, w którym wieje wiatr (z SW -> na NE). */
        fun arrow(deg: Int): String = listOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")[(((deg + 180) % 360 + 360 + 22) % 360) / 45]
    }
}
