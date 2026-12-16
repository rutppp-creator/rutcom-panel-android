package pl.rutcom.panel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.rutcom.panel.E
import pl.rutcom.panel.PanelClient
import pl.rutcom.panel.R
import java.util.Locale

// Kolory jak na ekranie LVGL panelu
object C {
    val bg = Color(0xFF0F1722)
    val card = Color(0xFF1B2735)
    val border = Color(0xFF2C3B4D)
    val tabBg = Color(0xFF131E2B)
    val text = Color(0xFFE8EEF4)
    val label = Color(0xFFC5D1DD)
    val grey = Color(0xFF8FA3B8)
    val dim = Color(0xFF5A6B7D)
    val btn = Color(0xFF2C3B4D)
    val track = Color(0xFF3A4A5C)
    val blue = Color(0xFF4FC3F7)
    val water = Color(0xFF29B6F6)
    val red = Color(0xFFEF5350)
    val red2 = Color(0xFFE53935)
    val orange = Color(0xFFFFA04D)
    val amber = Color(0xFFFFB74D)
    val fanOrange = Color(0xFFFF8A3D)
    val green = Color(0xFF7CD67C)
    val yellow = Color(0xFFFDD835)
    val brown = Color(0xFFA1887F)
    val purple = Color(0xFFBA68C8)
    val tankBg = Color(0xFF243243)
    val tankBorder = Color(0xFF3D5066)
}

val MdiFont = FontFamily(Font(R.font.mdi))
val SegFont = FontFamily(Font(R.font.dseg7))

// Kody ikon Material Design Icons (te same co w panelu)
object I {
    const val INFO = 0xF02FD; const val HEAT = 0xF0438; const val POWER = 0xF12A6; const val WATER = 0xF058C
    const val RV = 0xF11D4; const val GPS = 0xF01A4; const val COG = 0xF0493
    const val HOME_T = 0xF0F54; const val THERMO = 0xF050F; const val HOT_WATER = 0xF1A85; const val BOILER = 0xF1352
    const val GAUGE = 0xF029A; const val HUMID = 0xF058E; const val LINK = 0xF0337; const val LINK_OFF = 0xF0338
    const val ARROW_DOWN = 0xF0045; const val ARROW_UP = 0xF005D; const val FAN = 0xF0210; const val PUMP = 0xF1A5B
    const val GLOW = 0xF1350; const val MOUNTAIN = 0xF02F5; const val MOUNTAIN_O = 0xF1C64; const val FIRE = 0xF0238
    const val PLUG = 0xF06A5; const val FLASH = 0xF0241; const val SINE = 0xF095B; const val USB = 0xF0553
    const val GUARD = 0xF1C3B; const val CHEVRON = 0xF0142; const val VALVE = 0xF1066; const val MARKER = 0xF034E
    const val SPEED = 0xF04C5; const val ALT = 0xF084F; const val COMPASS = 0xF0188; const val SAT = 0xF0471
    const val BRIGHT = 0xF00DF; const val TIMER = 0xF051B; const val RESTART = 0xF0709; const val QR = 0xF0432
    const val VPN = 0xF0582; const val WIFI = 0xF05A9; const val NO_LINK = 0xF0B5A; const val KEY = 0xF0306
    const val CLOSE = 0xF0156; const val POWER_OFF = 0xF0425
    const val CLOUD = 0xF015F; const val LINKV = 0xF0339; const val LINKV_OFF = 0xF033A; const val WATER_T = 0xF1A85
    const val LOCK = 0xF033E; const val LOCK_OPEN = 0xF0FC6; const val BATT_PLUS = 0xF010C
}

fun cp(code: Int) = String(Character.toChars(code))

@Composable
fun Mdi(code: Int, color: Color = C.text, size: TextUnit = 22.sp, modifier: Modifier = Modifier) {
    Text(cp(code), color = color, fontSize = size, fontFamily = MdiFont, modifier = modifier)
}

@Composable
fun Card(modifier: Modifier = Modifier, pad: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp), content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(C.card)
            .border(1.dp, C.border, RoundedCornerShape(14.dp))
            .padding(pad),
        content = content
    )
}

@Composable
fun Title(icon: Int, iconColor: Color, text: String, size: TextUnit = 16.sp, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Mdi(icon, iconColor, (size.value + 6).sp)
        Spacer(Modifier.width(8.dp))
        Text(text, color = C.label, fontSize = size)
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun Dot(color: Color, size: Dp = 10.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun Btn(text: String, modifier: Modifier = Modifier, selected: Boolean = false, enabled: Boolean = true,
        bg: Color = C.btn, height: Dp = 44.dp, icon: Int? = null, iconColor: Color = C.grey, onClick: () -> Unit) {
    Row(
        modifier
            .height(height)
            .padding(horizontal = 0.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) C.blue else bg)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Mdi(icon, iconColor, 20.sp); Spacer(Modifier.width(6.dp)) }
        Text(text, color = if (selected) C.bg else C.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
    }
}

/** Przycisk "przytrzymaj" – działa dopiero po długim naciśnięciu (jak na panelu). */
@Composable
fun HoldBtn(text: String, bg: Color, modifier: Modifier = Modifier, icon: Int? = null, enabled: Boolean = true, onHold: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    Row(
        modifier
            .height(46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (pressed) bg.copy(alpha = 0.6f) else bg)
            .alpha(if (enabled) 1f else 0.45f)
            .pointerInput(enabled) {
                if (enabled) detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                    onLongPress = { onHold() }
                )
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Mdi(icon, C.text, 20.sp); Spacer(Modifier.width(6.dp)) }
        Text(text, color = C.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun PmBtn(sign: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(C.btn)
            .alpha(if (enabled) 1f else 0.45f).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(sign, color = C.text, fontSize = 24.sp) }
}

@Composable
fun Toggle(checked: Boolean?, enabled: Boolean = true, checkedColor: Color = C.blue, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked == true, onCheckedChange = onChange, enabled = enabled && checked != null,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = checkedColor, checkedBorderColor = checkedColor,
            uncheckedThumbColor = Color.White, uncheckedTrackColor = C.track, uncheckedBorderColor = C.track
        )
    )
}

val MODES = listOf("Włącz", "Wyłącz", "Termostat")

@Composable
fun ModeButtons(c: PanelClient, selectName: String, enabled: Boolean = true) {
    val cur = c.text("select/$selectName")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MODES.forEach { m ->
            Btn(m, Modifier.weight(1f), selected = cur == m, enabled = enabled) { c.select(selectName, m) }
        }
    }
}

@Composable
fun Thresholds(c: PanelClient, onName: String, offName: String, unit: String = "°C", decimals: Int = 1, enabled: Boolean = true,
               onLabel: String = "Załącz poniżej", offLabel: String = "Wyłącz powyżej") {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        ThresholdCol(c, onName, onLabel, C.blue, unit, decimals, enabled, Modifier.weight(1f))
        Box(Modifier.width(1.dp).height(60.dp).background(C.border))
        ThresholdCol(c, offName, offLabel, C.orange, unit, decimals, enabled, Modifier.weight(1f))
    }
}

@Composable
private fun ThresholdCol(c: PanelClient, name: String, label: String, color: Color, unit: String, decimals: Int, enabled: Boolean, modifier: Modifier) {
    val v = c.num("number/$name")
    val step = c.states["number/$name"]?.optDouble("step", 1.0)?.takeIf { !it.isNaN() && it > 0 } ?: 1.0
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = C.grey, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            PmBtn("−", enabled && v != null) { v?.let { c.number(name, it - step) } }
            Text(fmt(v, decimals, unit), color = color, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
            PmBtn("+", enabled && v != null) { v?.let { c.number(name, it + step) } }
        }
    }
}

fun fmt(v: Double?, decimals: Int = 1, unit: String = ""): String =
    if (v == null) "—" else String.format(Locale.US, "%.${decimals}f", v) + unit

/** Stan urządzenia jak na panelu: załączone = czerwony, czuwa = zielony, wyłączone = szary. */
fun modeState(mode: String?, running: Boolean?): Pair<String, Color> = when (mode) {
    "Wyłącz" -> "wyłączone" to C.dim
    "Włącz" -> "załączone" to C.red
    "Termostat" -> if (running == true) "załączone" to C.red else "czuwa" to C.green
    null -> "—" to C.dim
    else -> mode.lowercase() to C.grey
}

@Composable
fun Divider() { Box(Modifier.fillMaxWidth().height(1.dp).background(C.border)) }

@Composable
fun KV(label: String, value: String, valueColor: Color = C.text, size: TextUnit = 15.sp) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, color = C.grey, fontSize = size)
        Spacer(Modifier.weight(1f))
        Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = size)
    }
}

fun webastoColor(s: String?): Color = when (s) {
    "załączone" -> C.red
    "rozruch" -> C.fanOrange
    "chłodzenie" -> C.amber
    else -> C.dim
}
