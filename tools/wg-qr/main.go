// RUTCOM WG-QR: generuje klucze WireGuard dla telefonu, kod QR dla aplikacji RUTCOM Panel
// i polecenie dodania peera na MikroTiku. Działa bez internetu, niczego nie wysyła.
package main

import (
	"bytes"
	"crypto/rand"
	"encoding/base64"
	"fmt"
	"image"
	"image/png"
	"log"
	"strings"

	"github.com/lxn/walk"
	. "github.com/lxn/walk/declarative"
	qrcode "github.com/skip2/go-qrcode"
	"golang.org/x/crypto/curve25519"
)

var version = "dev"

func isKey(s string) bool {
	b, err := base64.StdEncoding.DecodeString(strings.TrimSpace(s))
	return err == nil && len(b) == 32
}

func newKeys() (priv, pub string) {
	var k [32]byte
	if _, err := rand.Read(k[:]); err != nil {
		panic(err)
	}
	k[0] &= 248
	k[31] &= 127
	k[31] |= 64
	p, err := curve25519.X25519(k[:], curve25519.Basepoint)
	if err != nil {
		panic(err)
	}
	return base64.StdEncoding.EncodeToString(k[:]), base64.StdEncoding.EncodeToString(p)
}

func randKey() string {
	var k [32]byte
	rand.Read(k[:])
	return base64.StdEncoding.EncodeToString(k[:])
}

func main() {
	var mw *walk.MainWindow
	var srv, ep, addr, allow, psk, ifc *walk.LineEdit
	var mk, pubOut, cfgOut *walk.TextEdit
	var qrView *walk.ImageView
	var status *walk.Label

	generate := func() {
		s := strings.TrimSpace(srv.Text())
		if !isKey(s) {
			walk.MsgBox(mw, "Błąd", "Klucz publiczny serwera ma złą postać (44 znaki base64 zakończone =).", walk.MsgBoxIconError)
			return
		}
		p := strings.TrimSpace(psk.Text())
		if p != "" && !isKey(p) {
			walk.MsgBox(mw, "Błąd", "PresharedKey ma złą postać.", walk.MsgBoxIconError)
			return
		}
		if p == "" {
			p = randKey()
		}
		priv, pub := newKeys()
		cfg := fmt.Sprintf("[Interface]\nPrivateKey = %s\nAddress = %s\n\n[Peer]\nPublicKey = %s\nPresharedKey = %s\nEndpoint = %s\nAllowedIPs = %s\nPersistentKeepalive = 25",
			priv, strings.TrimSpace(addr.Text()), s, p, strings.TrimSpace(ep.Text()), strings.TrimSpace(allow.Text()))
		pngBytes, err := qrcode.Encode(cfg, qrcode.Medium, 360)
		if err != nil {
			walk.MsgBox(mw, "Błąd", err.Error(), walk.MsgBoxIconError)
			return
		}
		img, _ := png.Decode(bytes.NewReader(pngBytes))
		bmp, err := walk.NewBitmapFromImageForDPI(img.(image.Image), 96)
		if err == nil {
			if old := qrView.Image(); old != nil {
				old.Dispose()
			}
			qrView.SetImage(bmp)
		}
		crlf := func(t string) string { return strings.ReplaceAll(t, "\n", "\r\n") }
		mk.SetText(fmt.Sprintf(`/interface/wireguard/peers/add interface=%s public-key="%s" preshared-key="%s" allowed-address=%s comment="RUTCOM telefon"`,
			strings.TrimSpace(ifc.Text()), pub, p, strings.TrimSpace(addr.Text())))
		pubOut.SetText(pub)
		cfgOut.SetText(crlf(cfg))
		status.SetText("Gotowe. 1) Wklej polecenie w Terminalu MikroTika. 2) Telefon: RUTCOM Panel → Ustawienia → Import QR.")
	}

	copyText := func(te **walk.TextEdit) func() {
		return func() {
			if t := (*te).Text(); t != "" {
				walk.Clipboard().SetText(t)
				status.SetText("Skopiowano do schowka.")
			}
		}
	}

	lbl := func(t string) Label { return Label{Text: t, TextColor: walk.RGB(0x55, 0x65, 0x75)} }

	if err := (MainWindow{
		AssignTo: &mw,
		Title:    "RUTCOM – klucze WireGuard dla telefonu  (" + version + ")",
		MinSize:  Size{Width: 980, Height: 640},
		Size:     Size{Width: 1060, Height: 700},
		Layout:   HBox{},
		Children: []Widget{
			Composite{
				Layout:  VBox{},
				MaxSize: Size{Width: 440},
				Children: []Widget{
					Label{Text: "Działa bez internetu, klucze nie są nigdzie wysyłane.", TextColor: walk.RGB(0x2E, 0x7D, 0x32)},
					lbl("Klucz publiczny serwera (MikroTik → WireGuard → public-key)"),
					LineEdit{AssignTo: &srv},
					lbl("Endpoint serwera"),
					LineEdit{AssignTo: &ep, Text: "vpn.cuw.bobowa.pl:51820"},
					lbl("Adres telefonu w tunelu"),
					LineEdit{AssignTo: &addr, Text: "10.10.10.3/32"},
					lbl("Dozwolone adresy (AllowedIPs)"),
					LineEdit{AssignTo: &allow, Text: "10.10.10.0/24, 192.168.0.0/24"},
					lbl("PresharedKey (puste = nowy dla telefonu)"),
					LineEdit{AssignTo: &psk},
					lbl("Nazwa interfejsu WireGuard na MikroTiku"),
					LineEdit{AssignTo: &ifc, Text: "wireguard1"},
					PushButton{Text: "Wygeneruj klucze telefonu i kod QR", MinSize: Size{Height: 40}, OnClicked: generate},
					VSpacer{},
					Label{AssignTo: &status, Text: ""},
				},
			},
			Composite{
				Layout: VBox{},
				Children: []Widget{
					ImageView{AssignTo: &qrView, Mode: ImageViewModeShrink, MinSize: Size{Width: 360, Height: 360}},
					lbl("1. Polecenie dla MikroTika (Terminal):"),
					TextEdit{AssignTo: &mk, ReadOnly: true, VScroll: true, MinSize: Size{Height: 60}},
					PushButton{Text: "Kopiuj polecenie", OnClicked: copyText(&mk)},
					lbl("Klucz publiczny telefonu:"),
					TextEdit{AssignTo: &pubOut, ReadOnly: true, MaxSize: Size{Height: 26}},
					lbl("Konfiguracja w kodzie QR (zawiera klucz prywatny – nie wysyłaj nikomu):"),
					TextEdit{AssignTo: &cfgOut, ReadOnly: true, VScroll: true, MinSize: Size{Height: 110}},
				},
			},
		},
	}.Create()); err != nil {
		log.Fatal(err)
	}
	mw.Run()
}
