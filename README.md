# RUTCOM Panel – aplikacja Android

Lustrzane odbicie panelu kampera (Waveshare ESP32-S3-Touch-LCD-5B, ESPHome) na telefonie.

- Dane na żywo ze strony WWW panelu (ESPHome `web_server` v3: strumień `/events` + polecenia POST). Panelu nie trzeba zmieniać.
- Najpierw próba w sieci Wi-Fi kampera (`http://10.148.88.13`), potem przez **wbudowany tunel WireGuard** (`http://10.10.10.2`).
- Zakładki jak na panelu: Informacje, Ogrzewanie, Zasilanie, Woda, Poziomowanie, GPS, Ustawienia.
- Wersja = czas budowania (czas polski), format `RRMMDD.GGMM`.

## Pobranie APK
Każdy push na `main` buduje APK (GitHub Actions). Plik jest w zakładce **Releases** (`RUTCOM-Panel-RRMMDD.GGMM.apk`).

## WireGuard
Telefon to osobny peer na serwerze (np. `10.10.10.3/32`). Klucze wpisuje się w aplikacji (Ustawienia → Edytuj klucze → Nowe klucze telefonu)
albo importuje z kodu QR. **Klucze nie trafiają do repozytorium.**

APK jest podpisany stałym kluczem RUTCOM (sekrety Actions), więc nowe wersje instalują się na starą.
