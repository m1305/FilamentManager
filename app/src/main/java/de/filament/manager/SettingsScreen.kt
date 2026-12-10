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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onChange: (AppSettings) -> Unit,
    onBack: () -> Unit,
    onOpenDb: () -> Unit,
    profiles: ProfileSet?,
) {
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

            SettingsCard("Filament-Datenbank", null) {
                SwitchRow(
                    title = "Nur passende Filamente anzeigen",
                    subtitle = "Blendet in der Datenbank-Auswahl abgewählte Materialien und Durchmesser aus",
                    checked = settings.filterDb,
                    enabled = true,
                ) { onChange(settings.copy(filterDb = it)) }
                TextButton(onClick = onOpenDb) { Text("Datenbank-Stand & Aktualisierung") }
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
