# RUTCOM WG-QR (Windows)
Generuje klucze WireGuard telefonu, kod QR do importu w aplikacji i polecenie peera dla MikroTika. Bez internetu.

Budowanie (Linux/Windows z Go):
    rsrc -manifest wgqr.manifest -ico rutcom.ico -arch amd64 -o rsrc_windows_amd64.syso
    GOOS=windows GOARCH=amd64 CGO_ENABLED=0 go build -trimpath -ldflags "-s -w -H windowsgui -X main.version=RRMMDD.GGMM" -o RUTCOM-WG-QR.exe .
