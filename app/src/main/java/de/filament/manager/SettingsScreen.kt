package de.filament.manager

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onChange: (AppSettings) -> Unit,
    onBack: () -> Unit,
    onOpenDb: () -> Unit,
    profiles: ProfileSet?,
    onExport: () -> Unit = {},
    onImport: () -> Unit = {},
    appVersion: String = "",
    updateCheck: UpdateCheckState = UpdateCheckState.Idle,
    onCheckUpdate: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
) {
    // null = kein Dialog, -1 = neue Farbe, >=0 = bearbeiten
    var colorDialog by remember { mutableStateOf<Int?>(null) }
    colorDialog?.let { idx ->
        val editing = settings.customColors.getOrNull(idx)
        ColorPickerDialog(
            title = if (editing != null) "Farbe bearbeiten" else "Neue Farbe",
            initialArgb = editing?.argb ?: 0xFF1E88E5,
            initialName = editing?.name ?: "",
            showSaveOption = false,
            onDismiss = { colorDialog = null },
            onConfirm = { a, n, _ ->
                val c = PresetColor(n, a)
                onChange(settings.copy(customColors =
                    if (editing != null) settings.customColors.toMutableList().also { it[idx] = c } else settings.customColors + c))
                colorDialog = null
            },
            onDelete = editing?.let { { onChange(settings.copy(customColors = settings.customColors.filterIndexed { i, _ -> i != idx })); colorDialog = null } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Einstellungen") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsCard("Erscheinungsbild", "„System“ folgt der Einstellung des Handys.") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { i, mode ->
                        SegmentedButton(
                            selected = settings.theme == mode,
                            onClick = { onChange(settings.copy(theme = mode)) },
                            shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                            label = { Text(mode.label) },
                        )
                    }
                }
            }

            SettingsCard("Übersicht", "„Kacheln“ zeigt jede Rolle klein mit Farbe, Material und Restmenge – so passen viel mehr auf den Bildschirm. Umschalten geht auch direkt oben in der Übersicht.") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ListLayout.entries.forEachIndexed { i, l ->
                        SegmentedButton(
                            selected = settings.listLayout == l,
                            onClick = { onChange(settings.copy(listLayout = l)) },
                            shape = SegmentedButtonDefaults.itemShape(i, ListLayout.entries.size),
                            label = { Text(l.label) },
                        )
                    }
                }
                SwitchRow(
                    title = "Gleiche Rollen zusammenfassen",
                    subtitle = "Rollen mit gleichem Hersteller, Linie, Farbe und Material als eine Karte. Antippen zeigt jede einzelne Rolle.",
                    checked = settings.groupSame,
                    enabled = true,
                ) { onChange(settings.copy(groupSame = it)) }
            }

            SettingsCard(
                "Materialien",
                "Nur diese Materialien werden beim Anlegen einer Rolle angeboten.",
            ) {
                Materials.densities.keys.forEach { m ->
                    val checked = m in settings.materials
                    val isLast = checked && settings.materials.size == 1
                    SwitchRow(
                        title = m,
                        subtitle = if (m == OTHER_MATERIAL) "alle übrigen, z. B. PVA, HIPS, PP" else null,
                        checked = checked,
                        enabled = !isLast,
                    ) { on ->
                        onChange(settings.copy(materials = if (on) settings.materials + m else settings.materials - m))
                    }
                }
            }

            SettingsCard(
                "Filamentdurchmesser",
                if (settings.diameters.size == 1) "Bei nur einem Durchmesser entfällt die Auswahl beim Anlegen."
                else "Beide Durchmesser werden beim Anlegen angeboten.",
            ) {
                ALL_DIAMETERS.forEach { d ->
                    val checked = d in settings.diameters
                    SwitchRow(
                        title = "${fmt(d, 2)} mm",
                        subtitle = null,
                        checked = checked,
                        enabled = !(checked && settings.diameters.size == 1),
                    ) { on ->
                        onChange(settings.copy(diameters = if (on) settings.diameters + d else settings.diameters - d))
                    }
                }
            }

            SettingsCard("Eigene Farben", "Erscheinen beim Anlegen einer Rolle unter „Meine Farben“. Antippen zum Bearbeiten.") {
                if (settings.customColors.isNotEmpty()) FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    settings.customColors.forEachIndexed { i, c -> NamedColor(c, false, onClick = { colorDialog = i }) }
                }
                TextButton(onClick = { colorDialog = -1 }) { Text("+ Farbe hinzufügen") }
            }

            SettingsCard("Filament-Datenbank", null) {
                SwitchRow(
                    title = "Nur passende Filamente anzeigen",
                    subtitle = "Blendet in der Datenbank-Auswahl abgewählte Materialien und Durchmesser aus",
                    checked = settings.filterDb,
                    enabled = true,
                ) { onChange(settings.copy(filterDb = it)) }
                TextButton(onClick = onOpenDb) { Text("Datenbank-Stand & Aktualisierung") }
            }

            SettingsCard(
                "Datensicherung",
                "Speichert alle Rollen, den Verlauf und die Einstellungen in einer Datei, z. B. in Google Drive oder Downloads.",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onExport, modifier = Modifier.weight(1f)) { Text("Exportieren") }
                    OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f)) { Text("Importieren") }
                }
            }

            SettingsCard("App-Updates", "Installiert: Version $appVersion") {
                SwitchRow(
                    title = "Beim Start nach Updates suchen",
                    subtitle = "Zeigt einen Hinweis, sobald auf GitHub eine neue Version bereitsteht",
                    checked = settings.checkUpdates,
                    enabled = true,
                ) { onChange(settings.copy(checkUpdates = it)) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = onCheckUpdate, enabled = updateCheck != UpdateCheckState.Running) { Text("Jetzt prüfen") }
                    Spacer(Modifier.width(12.dp))
                    when (updateCheck) {
                        UpdateCheckState.Running -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        is UpdateCheckState.Result -> Text(updateCheck.message, style = MaterialTheme.typography.bodySmall)
                        UpdateCheckState.Idle -> {}
                    }
                }
            }

            SettingsCard("Über die App", "Lizenz, Quellcode, Datenschutz und verwendete Daten") {
                TextButton(onClick = onOpenAbout) { Text("Über die App anzeigen") }
            }

            if (profiles != null) SettingsCard("Drucker", null) {
                Text(profiles.printer, fontWeight = FontWeight.Medium)
                Text(
                    "Die Druckeinstellungen gelten für diesen Drucker. Ein anderer Drucker erfordert eine neue App-Version.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                "Bereits angelegte Rollen bleiben unverändert, auch wenn ihr Material abgewählt ist.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsCard(title: String, subtitle: String?, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
