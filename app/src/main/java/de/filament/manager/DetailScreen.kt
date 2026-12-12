package de.filament.manager

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFmt = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.GERMANY)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    spool: Spool,
    profiles: ProfileSet?,
    onSetProfile: (String?) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onArchive: (Boolean) -> Unit = {},
    onRebuy: () -> Unit = {},
    onAddUsage: (Double, String) -> Unit,
    onDeleteUsage: (Long) -> Unit,
) {
    var showUsage by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var usageToDelete by remember { mutableStateOf<Usage?>(null) }
    var pickingProfile by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var correcting by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(spool.title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
                actions = {
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "Bearbeiten") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Mehr") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Restmenge korrigieren") },
                                leadingIcon = { Icon(Icons.Default.Tune, null) },
                                onClick = { menu = false; correcting = true },
                            )
                            DropdownMenuItem(
                                text = { Text(if (spool.archived) "Aus dem Archiv holen" else "Ins Archiv verschieben") },
                                leadingIcon = { Icon(if (spool.archived) Icons.Default.Unarchive else Icons.Default.Archive, null) },
                                onClick = { menu = false; onArchive(!spool.archived) },
                            )
                            DropdownMenuItem(
                                text = { Text("Nachkaufen (neue Rolle)") },
                                leadingIcon = { Icon(Icons.Default.AddShoppingCart, null) },
                                onClick = { menu = false; onRebuy() },
                            )
                            DropdownMenuItem(
                                text = { Text("Löschen") },
                                leadingIcon = { Icon(Icons.Default.Delete, null) },
                                onClick = { menu = false; confirmDelete = true },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (spool.archived) ExtendedFloatingActionButton(
                onClick = onRebuy,
                icon = { Icon(Icons.Default.AddShoppingCart, null) },
                text = { Text("Nachkaufen") },
            ) else ExtendedFloatingActionButton(
                onClick = { showUsage = true },
                icon = { Icon(Icons.Default.Remove, null) },
                text = { Text("Verbrauch eintragen") },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (spool.archived) item {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Archive, null)
                        Spacer(Modifier.width(10.dp))
                        Text("Diese Rolle ist archiviert.", Modifier.weight(1f))
                        TextButton(onClick = { onArchive(false) }) { Text("Zurückholen") }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        SpoolGraphic(Color(spool.colorArgb), spool.fraction, Modifier.size(120.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Restmenge", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            fmtGrams(spool.remaining),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            color = levelColor(spool.fraction),
                        )
                        Text(
                            "${fmt(spool.fraction * 100.0)} % · ≈ ${fmt(spool.remainingMeters)} m",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { spool.fraction },
                            color = levelColor(spool.fraction),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier.fillMaxWidth().height(10.dp),
                            drawStopIndicator = {},
                        )
                        if (spool.remaining <= 0.0 && !spool.archived) {
                            Spacer(Modifier.height(8.dp))
                            Text("Leer – über ⋮ ins Archiv verschieben oder nachkaufen", color = Color(0xFFE53935), fontWeight = FontWeight.Medium)
                        } else if (spool.fraction < LOW_THRESHOLD && !spool.archived) {
                            Spacer(Modifier.height(8.dp))
                            Text("Fast leer – Nachkauf einplanen!", color = Color(0xFFE53935), fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoRow("Material", spool.material)
                        InfoRow("Farbe", spool.colorName.ifBlank { "–" })
                        InfoRow("Durchmesser", "${fmt(spool.diameter, 2)} mm")
                        InfoRow("Nettogewicht", fmtGrams(spool.netWeight))
                        InfoRow("Verbraucht", fmtGrams(spool.used))
                        if (spool.spoolWeight > 0) InfoRow("Leergewicht Spule", fmtGrams(spool.spoolWeight))
                        if (spool.spoolWeight > 0) InfoRow("Soll-Gewicht auf Waage", fmtGrams(spool.remaining + spool.spoolWeight))
                        spool.price?.let { p ->
                            InfoRow("Preis", fmtMoney(p))
                            InfoRow("Preis pro kg", fmtMoney(p / spool.netWeight * 1000))
                            spool.remainingValue?.let { InfoRow("Restwert", fmtMoney(it)) }
                        }
                    }
                }
            }
            if (profiles != null) item {
                val (p, manual) = spool.effectiveProfile(profiles)
                PrintSettingsCard(profiles.printer, p, manual, spool.brand, onChange = { pickingProfile = true })
            }
            item {
                Text("Verlauf", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            }
            if (spool.usages.isEmpty()) item {
                Text("Noch kein Verbrauch eingetragen.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(spool.usages.sortedByDescending { it.timestamp }, key = { it.id }) { u ->
                ListItem(
                    headlineContent = {
                        Text(
                            (if (u.grams < 0) "+ " else "− ") + fmtGrams(kotlin.math.abs(u.grams)),
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    supportingContent = {
                        Text(listOf(dateFmt.format(Date(u.timestamp)), u.note).filter { it.isNotBlank() }.joinToString(" · "))
                    },
                    trailingContent = {
                        IconButton(onClick = { usageToDelete = u }) { Icon(Icons.Default.DeleteOutline, "Eintrag löschen") }
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (pickingProfile && profiles != null) {
        val auto = matchProfile(profiles.profiles, spool.brand, spool.line, spool.material)
        ProfilePickerDialog(profiles, spool.profile, auto, onDismiss = { pickingProfile = false }, onPick = {
            onSetProfile(it); pickingProfile = false
        })
    }

    if (correcting) CorrectRemainingDialog(spool, onDismiss = { correcting = false }, onConfirm = { g ->
        onAddUsage(g, "Korrektur"); correcting = false
    })

    if (showUsage) UsageDialog(spool, onDismiss = { showUsage = false }, onConfirm = { g, n -> onAddUsage(g, n); showUsage = false })

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Rolle löschen?") },
        text = { Text("„${spool.title}“ und der gesamte Verlauf werden gelöscht.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Löschen") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } },
    )

    usageToDelete?.let { u ->
        AlertDialog(
            onDismissRequest = { usageToDelete = null },
            title = { Text("Eintrag löschen?") },
            text = {
                Text(
                    if (u.grams < 0) "${fmtGrams(-u.grams)} werden von der Restmenge wieder abgezogen."
                    else "${fmtGrams(u.grams)} werden der Restmenge wieder gutgeschrieben."
                )
            },
            confirmButton = { TextButton(onClick = { onDeleteUsage(u.id); usageToDelete = null }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { usageToDelete = null }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
        Text(value, fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable
internal fun PrintSettingsCard(printer: String, p: PrintProfile?, manual: Boolean, brand: String, onChange: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Druckeinstellungen", style = MaterialTheme.typography.titleMedium)
                    Text(printer, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onChange) { Text("Profil ändern") }
            }
            if (p == null) {
                Text("Für dieses Material wurde kein Profil gefunden. Wähle eines über „Profil ändern“.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Text(p.name, fontWeight = FontWeight.SemiBold)
                    Text(
                        listOf(
                            if (p.source == "bambu") "Bambu Studio" else "OrcaSlicer-Bibliothek",
                            if (manual) "manuell gewählt" else "automatisch zugeordnet",
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            p.nozzle?.let { n ->
                val first = p.nozzleFirst?.takeIf { it != n }?.let { " (1. Schicht $it °C)" } ?: ""
                InfoRow("Düse", "$n °C$first")
            }
            if (p.nozzleLow != null && p.nozzleHigh != null) InfoRow("Temperaturbereich", "${p.nozzleLow}–${p.nozzleHigh} °C")
            plateText(p.textured)?.let { InfoRow("Textured PEI Plate", it) }
            plateText(p.smooth)?.let { InfoRow("Smooth PEI / High Temp", it) }
            listOf("Cool Plate" to p.cool, "Engineering Plate" to p.eng, "Cool Plate SuperTack" to p.supertack)
                .forEach { (n, t) -> if (t != null && t > 0) InfoRow(n, "$t °C") }
            p.maxVol?.let { InfoRow("Max. Volumenstrom", "${fmt(it, if (it % 1.0 == 0.0) 0 else 1)} mm³/s") }
            p.flow?.let { InfoRow("Flussrate", fmt(it, 2)) }
            if (p.fanMin != null && p.fanMax != null) {
                InfoRow("Bauteillüfter", if (p.fanMin == p.fanMax) "${p.fanMax} %" else "${p.fanMin}–${p.fanMax} %")
            }
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    !manual && !p.isGeneric && !vendorMatches(brand, p) ->
                        "Kein Profil von ${brand.ifBlank { "diesem Hersteller" }} vorhanden – ähnliches Profil für ${p.type} gewählt."
                    p.source == "bambu" && !p.isGeneric -> "Offizielles Profil: in Bambu Studio / Bambu Handy einfach „${p.name}“ auswählen."
                    p.isGeneric -> "Generisches Profil: kein Herstellerprofil vorhanden, die Herstellerangaben können abweichen."
                    else -> "Herstellerprofil aus der OrcaSlicer-Bibliothek. In Bambu Studio fehlt es; dort „Generic ${p.type}“ wählen und die Werte oben übernehmen."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun plateText(t: Int?): String? = when {
    t == null -> null
    t <= 0 -> "nicht empfohlen"
    else -> "$t °C"
}

/** Verbrauchsmenge, die die Restmenge genau auf [newRemaining] setzt (negativ = Filament wird gutgeschrieben). */
fun correctionGrams(spool: Spool, newRemaining: Double): Double = (spool.netWeight - newRemaining) - spool.used

/** Restmenge direkt eingeben; die Differenz wird als Eintrag "Korrektur" gespeichert. */
@Composable
internal fun CorrectRemainingDialog(spool: Spool, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var input by remember { mutableStateOf("") }
    val value = parseNum(input)
    val valid = value != null && value >= 0 && value <= spool.netWeight
    val diff = if (valid) correctionGrams(spool, value!!) else null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restmenge korrigieren") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Bisher berechnet: ${fmtGrams(spool.remaining)} von ${fmtGrams(spool.netWeight)}")
                OutlinedTextField(
                    value = input, onValueChange = { input = it },
                    label = { Text("Tatsächlich noch übrig (g)") },
                    singleLine = true,
                    isError = input.isNotBlank() && !valid,
                    supportingText = { if (input.isNotBlank() && !valid) Text("Zwischen 0 und ${fmtGrams(spool.netWeight)}") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (diff != null && kotlin.math.abs(diff) >= 0.05) Text(
                    if (diff < 0) "Es werden ${fmtGrams(-diff)} gutgeschrieben." else "Es werden ${fmtGrams(diff)} als verbraucht eingetragen.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Die Änderung erscheint im Verlauf als „Korrektur“ und lässt sich dort wieder löschen.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { diff?.let(onConfirm) }, enabled = diff != null && kotlin.math.abs(diff) >= 0.05) { Text("Übernehmen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
