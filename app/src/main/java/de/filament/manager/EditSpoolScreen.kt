package de.filament.manager

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditSpoolScreen(
    spool: Spool?,
    db: FilamentDb?,
    profiles: ProfileSet?,
    settings: AppSettings,
    onCancel: () -> Unit,
    onSave: (Spool, Double?) -> Unit,
    /** Vorlage für eine neue Rolle (z. B. "Nachkaufen"); wird nur verwendet, wenn spool == null */
    template: Spool? = null,
    /** Farben bestehender Rollen, neueste zuerst */
    recentColors: List<PresetColor> = emptyList(),
    onCustomColorsChange: (List<PresetColor>) -> Unit = {},
) {
    val isNew = spool == null
    val src = spool ?: template
    var brand by rememberSaveable { mutableStateOf(src?.brand ?: "") }
    var line by rememberSaveable { mutableStateOf(src?.line ?: "") }
    var material by rememberSaveable { mutableStateOf(src?.material ?: settings.materialList.firstOrNull() ?: "PLA") }
    var density by rememberSaveable { mutableStateOf(src?.density) }
    var colorName by rememberSaveable { mutableStateOf(src?.colorName ?: "") }
    var colorArgb by rememberSaveable { mutableLongStateOf(src?.colorArgb ?: presetColors[0].argb) }
    var diameter by rememberSaveable { mutableStateOf(fmtInput(src?.diameter ?: settings.diameterList.first())) }
    var net by rememberSaveable { mutableStateOf(src?.netWeight?.let { fmtInput(it) } ?: "1000") }
    var spoolW by rememberSaveable { mutableStateOf(src?.spoolWeight?.takeIf { it > 0 }?.let { fmtInput(it) } ?: "") }
    var price by rememberSaveable { mutableStateOf(src?.price?.let { fmt(it, 2, grouping = false) } ?: "") }
    var start by rememberSaveable { mutableStateOf("") }
    var profile by rememberSaveable { mutableStateOf(src?.profile) }
    var fromDb by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var pickingProfile by remember { mutableStateOf(false) }
    /** null = kein Dialog, -1 = neue Farbe, >=0 = eigene Farbe bearbeiten */
    var colorDialog by remember { mutableStateOf<Int?>(null) }

    if (picking) {
        DbPickerScreen(db, filter = settings.takeIf { it.filterDb }, onCancel = { picking = false }, onPick = { p ->
            val l = p.line
            brand = l.manufacturer
            line = l.lineName
            colorName = p.color.name
            hexToArgb(p.color.hex)?.let { colorArgb = it }
            material = l.material
            density = l.density
            val dia = l.diameters.firstOrNull { d -> settings.diameters.any { kotlin.math.abs(it - d) < 0.05 } }
                ?: l.diameters.minByOrNull { kotlin.math.abs(it - (parseNum(diameter) ?: 1.75)) }
            if (dia != null) diameter = fmtInput(dia)
            p.weight?.let { w ->
                net = fmtInput(w.weight)
                spoolW = w.spoolWeight?.let { fmtInput(it) } ?: ""
            }
            profile = null
            fromDb = "${l.manufacturer} · ${l.colorTitle(p.color)}" + (l.tempText?.let { "\nHersteller: $it" } ?: "")
            picking = false
        })
        return
    }

    val netV = parseNum(net)
    val diaV = parseNum(diameter)
    val startV = parseNum(start)
    val valid = netV != null && netV > 0 && diaV != null && diaV > 0 &&
        (start.isBlank() || (startV != null && startV >= 0 && startV <= netV))

    val manual = profiles?.get(profile)
    val auto = profiles?.let { matchProfile(it.profiles, brand, line, material) }
    val shownProfile = manual ?: auto

    colorDialog?.let { idx ->
        val editing = settings.customColors.getOrNull(idx)
        ColorPickerDialog(
            title = if (editing != null) "Farbe bearbeiten" else "Eigene Farbe",
            initialArgb = editing?.argb ?: colorArgb,
            initialName = editing?.name ?: "",
            showSaveOption = editing == null,
            onDismiss = { colorDialog = null },
            onConfirm = { a, n, save ->
                colorArgb = a
                if (n.isNotBlank()) colorName = n
                when {
                    editing != null -> onCustomColorsChange(settings.customColors.toMutableList().also { it[idx] = PresetColor(n, a) })
                    save -> onCustomColorsChange(settings.customColors + PresetColor(n, a))
                }
                colorDialog = null
            },
            onDelete = editing?.let { { onCustomColorsChange(settings.customColors.filterIndexed { i, _ -> i != idx }); colorDialog = null } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (!isNew) "Rolle bearbeiten" else if (template != null) "Rolle nachkaufen" else "Neue Rolle") },
                navigationIcon = { IconButton(onClick = onCancel) { Icon(Icons.Default.Close, "Abbrechen") } },
                actions = {
                    TextButton(enabled = valid, onClick = {
                        onSave(
                            Spool(
                                id = spool?.id ?: -1,
                                brand = brand.trim(),
                                material = material,
                                colorName = colorName.trim(),
                                colorArgb = colorArgb,
                                diameter = diaV!!,
                                netWeight = netV!!,
                                spoolWeight = parseNum(spoolW) ?: 0.0,
                                price = parseNum(price),
                                created = spool?.created ?: 0,
                                line = line.trim(),
                                density = density,
                                profile = profile,
                            ),
                            if (isNew && start.isNotBlank()) startV else null,
                        )
                    }) { Text("Speichern") }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // --- Datenbank ---
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().clickable { picking = true },
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Storage, null)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Aus Filament-Datenbank wählen", fontWeight = FontWeight.SemiBold)
                        Text(
                            fromDb ?: "Hersteller und Farbe suchen – Gewicht, Spule & Farbe werden ausgefüllt",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }

            OutlinedTextField(brand, { brand = it }, label = { Text("Hersteller / Marke") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(line, { line = it }, label = { Text("Produktlinie (optional, z. B. Matte, Silk+)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Section("Material") {
                val options = settings.materialList.let { if (material in it) it else listOf(material) + it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { m ->
                        FilterChip(selected = material == m, onClick = {
                            if (material != m) { material = m; density = null }
                        }, label = { Text(m) })
                    }
                }
            }

            Section("Farbe") {
                val myColors = settings.customColors
                val known = myColors + presetColors
                val recent = buildList {
                    // aktuelle Farbe (z. B. aus der Datenbank) zeigen, wenn sie sonst nirgends auftaucht
                    if (known.none { it.argb == colorArgb } && recentColors.none { it.argb == colorArgb })
                        add(PresetColor(colorName, colorArgb))
                    addAll(recentColors.filter { r -> known.none { it.argb == r.argb } })
                }.distinctBy { it.argb }.take(8)
                ColorPalette(
                    selectedArgb = colorArgb,
                    myColors = myColors,
                    recent = recent,
                    onSelect = { c ->
                        val wasPalette = colorName.isBlank() || (known + recent).any { it.name == colorName }
                        colorArgb = c.argb
                        if (wasPalette && c.name.isNotBlank()) colorName = c.name
                    },
                    onAddCustom = { colorDialog = -1 },
                    onEditCustom = { colorDialog = it },
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(colorName, { colorName = it }, label = { Text("Farbname (z. B. Galaxy Black)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }

            // Durchmesser nur anzeigen, wenn mehrere eingestellt sind (oder die Rolle einen anderen hat)
            val diaOptions = settings.diameterList.let { l -> if (diaV == null || l.any { it == diaV }) l else listOf(diaV) + l }
            if (diaOptions.size > 1) Section("Durchmesser") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    diaOptions.forEach { d ->
                        FilterChip(selected = diaV == d, onClick = { diameter = fmtInput(d) }, label = { Text("${fmt(d, 2)} mm") })
                    }
                }
            }

            Section("Filamentgewicht (ohne Spule)") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(250, 500, 750, 1000, 2000, 3000).forEach { w ->
                        FilterChip(
                            selected = netV == w.toDouble(), onClick = { net = w.toString() },
                            label = { Text(if (w >= 1000) "${fmt(w / 1000.0, 0)} kg" else "$w g") },
                        )
                    }
                }
                NumField(net, { net = it }, "Gewicht in g", isError = netV == null || netV <= 0)
            }

            if (isNew) {
                NumField(
                    start, { start = it }, "Davon noch übrig (g) – nur bei angebrochener Rolle",
                    isError = start.isNotBlank() && !(startV != null && netV != null && startV in 0.0..netV),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumField(spoolW, { spoolW = it }, "Leergewicht Spule (g)", Modifier.weight(1f))
                NumField(price, { price = it }, "Preis (€)", Modifier.weight(1f))
            }

            // --- Druckprofil ---
            if (profiles != null) Section("Druckprofil · ${profiles.printer}") {
                OutlinedCard(Modifier.fillMaxWidth().clickable { pickingProfile = true }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(shownProfile?.name ?: "Kein passendes Profil", fontWeight = FontWeight.Medium)
                            Text(
                                (if (manual != null) "Manuell gewählt" else "Automatisch zugeordnet") +
                                    (shownProfile?.nozzle?.let { " · Düse $it °C" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("Ändern", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Text(
                "Leergewicht und Preis sind optional. Mit dem Leergewicht kannst du die Restmenge später einfach per Küchenwaage ermitteln.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (pickingProfile && profiles != null) {
        ProfilePickerDialog(profiles, profile, auto, onDismiss = { pickingProfile = false }, onPick = { profile = it; pickingProfile = false })
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun NumField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier.fillMaxWidth(), isError: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier,
    )
}
