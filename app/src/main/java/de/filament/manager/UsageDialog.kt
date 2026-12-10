package de.filament.manager

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private enum class UsageMode(val label: String) { GRAMS("Gramm"), METERS("Meter"), WEIGH("Gewogen") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageDialog(spool: Spool, onDismiss: () -> Unit, onConfirm: (grams: Double, note: String) -> Unit) {
    var mode by remember { mutableStateOf(UsageMode.GRAMS) }
    var input by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val value = parseNum(input)
    val grams: Double? = when (mode) {
        UsageMode.GRAMS -> value?.takeIf { it > 0 }
        UsageMode.METERS -> value?.takeIf { it > 0 }?.let { it * spool.gramsPerMeter }
        UsageMode.WEIGH -> value?.takeIf { it >= 0 }?.let { spool.remaining - (it - spool.spoolWeight).coerceAtLeast(0.0) }
    }
    val newRemaining = grams?.let { (spool.remaining - it).coerceAtLeast(0.0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verbrauch eintragen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(spool.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    UsageMode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = mode == m,
                            onClick = { mode = m; input = "" },
                            shape = SegmentedButtonDefaults.itemShape(i, UsageMode.entries.size),
                            label = { Text(m.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = {
                        Text(
                            when (mode) {
                                UsageMode.GRAMS -> "Verbraucht (g)"
                                UsageMode.METERS -> "Verbraucht (m)"
                                UsageMode.WEIGH -> "Rolle wiegt jetzt (g, inkl. Spule)"
                            }
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                if (mode == UsageMode.WEIGH) {
                    Text(
                        if (spool.spoolWeight > 0) "Leergewicht Spule: ${fmtGrams(spool.spoolWeight)} wird abgezogen."
                        else "Tipp: Hinterlege das Leergewicht der Spule (Rolle bearbeiten), sonst wird mit 0 g gerechnet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (mode == UsageMode.METERS) {
                    Text(
                        "≈ ${fmt(spool.gramsPerMeter, 2)} g pro Meter (${spool.material}, ${fmt(spool.diameter, 2)} mm)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Notiz (optional, z. B. Druckteil)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Verbrauch", style = MaterialTheme.typography.labelMedium)
                            Text(grams?.let { (if (it < 0) "+" else "") + fmtGrams(kotlin.math.abs(it)) } ?: "–",
                                fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Neuer Rest", style = MaterialTheme.typography.labelMedium)
                            Text(newRemaining?.let { fmtGrams(it) } ?: fmtGrams(spool.remaining), fontWeight = FontWeight.Bold,
                                color = levelColor(((newRemaining ?: spool.remaining) / spool.netWeight).toFloat()))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = grams != null && grams != 0.0, onClick = {
                val n = note.ifBlank { if (mode == UsageMode.WEIGH) "Nachgewogen" else "" }
                onConfirm(grams!!, n)
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
