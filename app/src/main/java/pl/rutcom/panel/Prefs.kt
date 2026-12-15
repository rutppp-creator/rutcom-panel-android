package pl.rutcom.panel

import android.content.Context

/** Ustawienia aplikacji (tylko w pamięci telefonu, bez kopii zapasowej). */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("rutcom", Context.MODE_PRIVATE)

    var mode: ConnMode
        get() = runCatching { ConnMode.valueOf(sp.getString("mode", "AUTO")!!) }.getOrDefault(ConnMode.AUTO)
        set(v) = sp.edit().putString("mode", v.name).apply()

    /** Adres panelu w sieci Wi-Fi kampera. */
    var localUrl: String
        get() = sp.getString("local_url", "http://10.148.88.13")!!
        set(v) = sp.edit().putString("local_url", v.trim().trimEnd('/')).apply()

    /** Skąd jest adres lokalny: "vpn" (odczyt z panelu), "siec" (znaleziony w Wi-Fi), "reczny", "" (domyślny). */
    var localSource: String
        get() = sp.getString("local_src", "")!!
        set(v) = sp.edit().putString("local_src", v).apply()

    /** Adres panelu w tunelu WireGuard. */
    var vpnUrl: String
        get() = sp.getString("vpn_url", "http://10.10.10.2")!!
        set(v) = sp.edit().putString("vpn_url", v.trim().trimEnd('/')).apply()

    /** Pełna konfiguracja WireGuard w formacie wg-quick (z kluczami). */
    var wgConfig: String
        get() = sp.getString("wg_config", "")!!
        set(v) = sp.edit().putString("wg_config", v).apply()

    var tunnelDownOnClose: Boolean
        get() = sp.getBoolean("tunnel_down_on_close", true)
        set(v) = sp.edit().putBoolean("tunnel_down_on_close", v).apply()

    companion object {
        /** Szablon konfiguracji: klucze uzupełnia użytkownik (albo import z kodu QR). */
        fun template(privateKey: String = ""): String = """
            [Interface]
            PrivateKey = $privateKey
            Address = 10.10.10.5/32

            [Peer]
            PublicKey = MP4BXvQmPIbwpcOvifTo8EvNjzQbZtry0EhYjjes0DY=
            PresharedKey =
            Endpoint = vpn.cuw.bobowa.pl:51820
            AllowedIPs = 10.10.10.0/24
            PersistentKeepalive = 25
        """.trimIndent()
    }
}

enum class ConnMode(val label: String) {
    AUTO("Automatycznie"), LOCAL("Tylko Wi-Fi kampera"), VPN("Tylko WireGuard")
}
