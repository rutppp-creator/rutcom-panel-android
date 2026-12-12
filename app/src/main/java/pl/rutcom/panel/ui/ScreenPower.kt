package pl.rutcom.panel.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import pl.rutcom.panel.E
import pl.rutcom.panel.PanelClient
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private fun segColor(fr: Float): Color = when {
    fr < .15f -> Color(0xFFC62828); fr < .30f -> Color(0xFFEF6C00); fr < .55f -> Color(0xFFFFB300)
    fr < .80f -> Color(0xFFFDD835); fr < .95f -> Color(0xFFC0CA33); else -> Color(0xFF7CD67C)
}

@Composable
private fun SocGauge(soc: Double?, modifier: Modifier) {
    Canvas(modifier) {
        val n = 27
        val cx = size.width / 2f; val cy = size.height * 0.55f
        val r = size.minDimension * 0.42f
        for (i in 0 until n) {
            val fr = i / (n - 1f)
            val a = Math.toRadians(135.0 + 270.0 * fr)
            val on = soc != null && fr * 100f <= soc
            val c = if (on) segColor(fr) else Color(0xFF2C3B4D)
            val p0 = Offset(cx + (r - 9.dp.toPx()) * cos(a).toFloat(), cy + (r - 9.dp.toPx()) * sin(a).toFloat())
            val p1 = Offset(cx + (r + 7.dp.toPx()) * cos(a).toFloat(), cy + (r + 7.dp.toPx()) * sin(a).toFloat())
            drawLine(c, p0, p1, 9.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun Seg(value: String, ghost: String, color: Color, size: TextUnit) {
    Box {
        Text(ghost, fontFamily = SegFont, fontSize = size, color = color.copy(alpha = 0.07f))
        Text(value.padStart(ghost.length, '!'), fontFamily = SegFont, fontSize = size, color = color)
    }
}

@Composable
fun ScreenPower(c: PanelClient) {
    val link = c.text(E.TP_LINK)?.let { !it.contains("brak") } ?: false
    val soc = c.num(E.TP_SOC)
    var cellsOpen by remember { mutableStateOf(false) }

    Card(pad = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        val guard = c.text(E.TP_GUARD)
        val thresh = c.text(E.TP_THRESH)
        Text(
            if (!link) "Brak połączenia ze stacją" else when (guard) {
                "ładuje", "dozwolone" -> "Ładowanie dozwolone" + (thresh?.let { ", " + it.substringBefore(",") } ?: "")
                "odcięte" -> "Ładowanie odcięte" + (thresh?.let { ", " + it.substringAfter(", ", "") } ?: "")
                else -> "Strażnik: ${guard ?: "—"}"
            },
            color = if (link) C.grey else C.red, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Mdi(I.PLUG, if (c.bool(E.TP_230) == true) C.green else C.tankBorder, 24.sp)
            Spacer(Modifier.width(6.dp))
            Mdi(I.FLASH, if (c.bool(E.TP_MPPT) == true) C.amber else C.tankBorder, 24.sp)
            Spacer(Modifier.weight(1f))
            val dcOn = c.text(E.TP_DC_STATE) == "załączone"
            Mdi(I.POWER, if (dcOn) C.amber else C.tankBorder, 24.sp)
            Spacer(Modifier.width(6.dp))
            Mdi(I.SINE, if (c.bool(E.TP_INV) == true) C.green else C.tankBorder, 24.sp)
            Spacer(Modifier.width(6.dp))
            Mdi(I.USB, if ((c.num(E.TP_OUT_USB) ?: 0.0) > 0.5) C.blue else C.tankBorder, 24.sp)
        }
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            SocGauge(if (link) soc else null, Modifier.fillMaxSize())
            Row(Modifier.align(Alignment.Center).padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                Seg(if (link && soc != null) soc.toInt().toString() else "--", "88", Color.White, 56.sp)
                Text(" %", color = C.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Text(if (link) c.text(E.TP_ETA) ?: "" else "", color = C.blue, fontSize = 14.sp,
                modifier = Modifier.align(Alignment.BottomCenter))
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("WEJŚCIE", color = C.blue, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 2.sp)
                Row(verticalAlignment = Alignment.Bottom) {
                    Seg(if (link) (c.num(E.TP_IN)?.toInt() ?: 0).toString() else "", "8888", C.blue, 34.sp)
                    Text(" W", color = C.blue, fontWeight = FontWeight.Bold)
                }
                Text("AC: ${w(c, E.TP_IN_AC)} · DC: ${w(c, E.TP_IN_DC)}", color = C.grey, fontSize = 12.sp)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("WYJŚCIE", color = C.red, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 2.sp)
                Row(verticalAlignment = Alignment.Bottom) {
                    Seg(if (link) (c.num(E.TP_OUT)?.toInt() ?: 0).toString() else "", "8888", C.red2, 34.sp)
                    Text(" W", color = C.red2, fontWeight = FontWeight.Bold)
                }
                Text("AC: ${w(c, E.TP_OUT_AC)} · DC: ${w(c, E.TP_OUT_DC)} · USB: ${w(c, E.TP_OUT_USB)}", color = C.grey, fontSize = 12.sp)
            }
        }
    }

    Card(pad = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        val guard = c.text(E.TP_GUARD)
        val gCol = when (guard) { "ładuje" -> C.red; "dozwolone" -> C.green; "odcięte" -> C.amber; else -> C.dim }
        Title(I.GUARD, C.amber, "Strażnik ładowania", 15.sp) {
            Dot(gCol); Spacer(Modifier.width(6.dp))
            Text(guard ?: "—", color = gCol, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Text(c.text(E.TP_THRESH)?.replaceFirstChar { it.uppercase() } ?: "", color = C.grey, fontSize = 13.sp)
        SwitchRow("Nadzór AC", c.bool("switch/" + E.TP_SUP_AC), link) { c.switch(E.TP_SUP_AC, it) }
        SwitchRow("Nadzór MPPT", c.bool("switch/" + E.TP_SUP_MPPT), link) { c.switch(E.TP_SUP_MPPT, it) }
        Divider()
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Mdi(I.POWER, C.amber, 18.sp)
            Text(" DC 12 V ", color = C.text, fontSize = 15.sp)
            Text(fmt(c.num(E.TP_DC_V), 1, " V"), color = C.grey, fontSize = 15.sp)
            Text(" – wymuszaj", color = C.text, fontSize = 15.sp)
            Spacer(Modifier.weight(1f))
            Toggle(c.bool("switch/" + E.TP_DC_FORCE), link) { c.switch(E.TP_DC_FORCE, it) }
        }
    }

    Card(pad = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Box {
            Column {
                Row {
                    Column(Modifier.weight(1f)) {
                        Text("Bateria", color = C.grey, fontSize = 14.sp)
                        val a = c.num(E.TP_BAT_A)
                        Row {
                            Text(fmt(c.num(E.TP_BAT_V), 2, " V "), color = C.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(a?.let { String.format(Locale.US, "%+.1f A", it) } ?: "", color = if ((a ?: 0.0) >= 0) C.green else C.red,
                                fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Ogniwa", color = C.grey, fontSize = 14.sp)
                        Text(cellRange(c), color = C.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row {
                    Column(Modifier.weight(1f)) {
                        Text("Łącze", color = C.grey, fontSize = 14.sp)
                        Text(if (link) c.num(E.TP_RSSI)?.let { "${it.toInt()} dBm" } ?: "połączona" else "brak", color = if (link) C.green else C.red,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Temperatura", color = C.grey, fontSize = 14.sp)
                        Text(c.text(E.TP_BAT_TEMP) ?: "—", color = C.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                }
            }
            Box(
                Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape).background(C.blue).clickable { cellsOpen = true },
                contentAlignment = Alignment.Center
            ) { Mdi(I.CHEVRON, C.bg, 22.sp) }
        }
    }

    if (cellsOpen) CellsDialog(c) { cellsOpen = false }
}

private fun w(c: PanelClient, key: String) = "${c.num(key)?.toInt() ?: 0} W"

private fun cellRange(c: PanelClient): String {
    val v = (1..15).mapNotNull { c.num(E.cell(it)) }.filter { it > 0.5 }
    if (v.isEmpty()) return "—"
    return String.format(Locale.US, "%.3f-%.3f V", v.min(), v.max())
}

@Composable
private fun SwitchRow(label: String, checked: Boolean?, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.text, fontSize = 15.sp)
        Spacer(Modifier.weight(1f))
        Toggle(checked, enabled, onChange)
    }
}

@Composable
private fun CellsDialog(c: PanelClient, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Card {
            Title(I.POWER, C.green, "Ogniwa (15S LiFePO4)") {
                Box(Modifier.clickable { onClose() }) { Mdi(I.CLOSE, C.grey, 24.sp) }
            }
            val v = (1..15).map { c.num(E.cell(it)) }
            val ok = v.filterNotNull().filter { it > 0.5 }
            val mx = ok.maxOrNull(); val mn = ok.minOrNull()
            Spacer(Modifier.height(8.dp))
            for (row in 0 until 5) {
                Row(Modifier.fillMaxWidth()) {
                    for (col in 0 until 3) {
                        val i = row * 3 + col
                        val x = v[i]
                        val color = when { x == null -> C.dim; x == mx -> C.red; x == mn -> C.blue; else -> C.text }
                        Column(Modifier.weight(1f).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${i + 1}", color = C.grey, fontSize = 12.sp)
                            Text(x?.let { String.format(Locale.US, "%.3f", it) } ?: "—", color = color, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            KV("Różnica", c.num(E.TP_CELL_DIFF)?.let { "${it.toInt()} mV" } ?: "—")
            KV("W przedziale", c.text(E.TP_CELLS_RANGE) ?: "—")
        }
    }
}
