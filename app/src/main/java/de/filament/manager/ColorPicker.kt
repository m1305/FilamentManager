package de.filament.manager

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// ---------------------------------------------------------------------------
// Farbumrechnung (ohne Android-Abhängigkeit, damit testbar)
// ---------------------------------------------------------------------------

/** ARGB -> (Farbton 0..360, Sättigung 0..1, Helligkeit 0..1) */
fun argbToHsv(argb: Long): Triple<Float, Float, Float> {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val d = mx - mn
    val h = when {
        d == 0f -> 0f
        mx == r -> 60f * (((g - b) / d) % 6f)
        mx == g -> 60f * (((b - r) / d) + 2f)
        else -> 60f * (((r - g) / d) + 4f)
    }.let { if (it < 0) it + 360f else it }
    val s = if (mx == 0f) 0f else d / mx
    return Triple(h, s, mx)
}

fun hsvToArgb(h: Float, s: Float, v: Float): Long {
    val c = v * s
    val x = c * (1 - abs((h / 60f) % 2f - 1))
    val m = v - c
    val (r, g, b) = when {
        h < 60 -> Triple(c, x, 0f)
        h < 120 -> Triple(x, c, 0f)
        h < 180 -> Triple(0f, c, x)
        h < 240 -> Triple(0f, x, c)
        h < 300 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    fun ch(f: Float) = ((f + m) * 255f + 0.5f).toInt().coerceIn(0, 255).toLong()
    return 0xFF000000 or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
}

fun argbToHex(argb: Long) = "#%06X".format(argb and 0xFFFFFF)

// ---------------------------------------------------------------------------
// Farbwähler-Dialog
// ---------------------------------------------------------------------------

@Composable
fun ColorPickerDialog(
    title: String,
    initialArgb: Long,
    initialName: String,
    showSaveOption: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (argb: Long, name: String, saveToMyColors: Boolean) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val start = remember { argbToHsv(initialArgb) }
    var hue by remember { mutableFloatStateOf(start.first) }
    var sat by remember { mutableFloatStateOf(start.second) }
    var value by remember { mutableFloatStateOf(start.third) }
    var name by remember { mutableStateOf(initialName) }
    var save by remember { mutableStateOf(true) }
    val argb = hsvToArgb(hue, sat, value)
    var hex by remember { mutableStateOf(argbToHex(initialArgb)) }
    // Hex-Feld folgt dem Farbwähler, solange es nicht gerade bearbeitet wird
    LaunchedEffect(argb) { if (hexToArgb(hex) != argb) hex = argbToHex(argb) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SatValSquare(hue, sat, value, onChange = { s, v -> sat = s; value = v })
                HueBar(hue, onChange = { hue = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SpoolGraphic(Color(argb), 1f, Modifier.size(52.dp))
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { t ->
                            hex = t
                            hexToArgb(t)?.let { a -> argbToHsv(a).let { (h, s, v) -> hue = h; sat = s; value = v } }
                        },
                        label = { Text("Farbcode") },
                        singleLine = true,
                        isError = hexToArgb(hex) == null,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Farbname (z. B. Galaxy Blue)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                if (showSaveOption) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = save, onCheckedChange = { save = it })
                    Text("In „Meine Farben“ speichern")
                }
                if (onDelete != null) TextButton(onClick = onDelete) {
                    Text("Farbe löschen", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(argb, name.trim(), save) }) { Text("Übernehmen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Feld für Sättigung (links→rechts) und Helligkeit (oben→unten) beim aktuellen Farbton. */
@Composable
private fun SatValSquare(hue: Float, sat: Float, value: Float, onChange: (Float, Float) -> Unit) {
    var size by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    fun update(o: Offset) {
        if (size.width <= 0f) return
        onChange((o.x / size.width).coerceIn(0f, 1f), 1f - (o.y / size.height).coerceIn(0f, 1f))
    }
    Canvas(
        Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))
            .pointerInput(Unit) { detectTapGestures { update(it) } }
            .pointerInput(Unit) { detectDragGestures { change, _ -> update(change.position) } }
    ) {
        size = this.size
        drawRect(Brush.horizontalGradient(listOf(Color.White, Color(hsvToArgb(hue, 1f, 1f)))))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val c = Offset(sat * this.size.width, (1f - value) * this.size.height)
        drawCircle(Color.White, 11.dp.toPx(), c, style = Stroke(3.dp.toPx()))
        drawCircle(Color.Black.copy(alpha = 0.5f), 13.dp.toPx(), c, style = Stroke(1.dp.toPx()))
    }
}

/** Regenbogen-Leiste für den Farbton. */
@Composable
private fun HueBar(hue: Float, onChange: (Float) -> Unit) {
    var width by remember { mutableFloatStateOf(0f) }
    fun update(x: Float) { if (width > 0f) onChange((x / width).coerceIn(0f, 1f) * 359.9f) }
    Canvas(
        Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp))
            .pointerInput(Unit) { detectTapGestures { update(it.x) } }
            .pointerInput(Unit) { detectDragGestures { change, _ -> update(change.position.x) } }
    ) {
        width = size.width
        drawRect(Brush.horizontalGradient((0..6).map { Color(hsvToArgb(it * 60f % 360f, 1f, 1f)) }.let {
            it.dropLast(1) + Color(hsvToArgb(359.9f, 1f, 1f))
        }))
        val x = hue / 360f * size.width
        drawCircle(Color.White, size.height / 2 - 2.dp.toPx(), Offset(x, size.height / 2), style = Stroke(3.dp.toPx()))
    }
}

// ---------------------------------------------------------------------------
// Farbpalette für "Neue Rolle": Meine Farben, Zuletzt verwendet, Standard, "+"
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPalette(
    selectedArgb: Long,
    myColors: List<PresetColor>,
    recent: List<PresetColor>,
    onSelect: (PresetColor) -> Unit,
    onAddCustom: () -> Unit,
    onEditCustom: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (myColors.isNotEmpty()) {
            PaletteLabel("Meine Farben · gedrückt halten zum Bearbeiten")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                myColors.forEachIndexed { i, c ->
                    NamedColor(c, selectedArgb == c.argb, onClick = { onSelect(c) }, onLongClick = { onEditCustom(i) })
                }
            }
        }
        if (recent.isNotEmpty()) {
            PaletteLabel("Zuletzt verwendet")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.forEach { c -> NamedColor(c, selectedArgb == c.argb, onClick = { onSelect(c) }) }
            }
        }
        PaletteLabel("Standardfarben")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            presetColors.forEach { c -> ColorDot(Color(c.argb), size = 36, selected = selectedArgb == c.argb) { onSelect(c) } }
            // "+" für eine eigene Farbe
            Box(
                Modifier.size(36.dp).clip(CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable(onClick = onAddCustom),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Add, "Eigene Farbe", tint = MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable
private fun PaletteLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Farbpunkt mit Namen darunter (für eigene und zuletzt verwendete Farben). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NamedColor(c: PresetColor, selected: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    Column(
        Modifier.width(64.dp).clip(RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(Color(c.argb))
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape,
                )
        )
        Text(
            c.name.ifBlank { argbToHex(c.argb) },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else null,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}
