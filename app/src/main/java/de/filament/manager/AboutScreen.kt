package de.filament.manager

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val SOURCE_URL = "https://github.com/$UPDATE_REPO"

/** Ein mitgelieferter Fremdbestandteil mit Lizenz. */
data class ThirdParty(val name: String, val use: String, val copyright: String, val license: String, val url: String, val asset: String)

val THIRD_PARTY = listOf(
    ThirdParty(
        "SpoolmanDB", "Hersteller, Filamente und Farben",
        "Copyright (c) 2024 Donkie", "MIT", "https://github.com/Donkie/SpoolmanDB", "licenses/spoolmandb-mit.txt",
    ),
    ThirdParty(
        "Bambu Studio", "Druckprofile für den Bambu Lab A1 (umgewandelt)",
        "© Bambu Lab und Mitwirkende", "AGPL-3.0", "https://github.com/bambulab/BambuStudio", "licenses/agpl-3.0.txt",
    ),
    ThirdParty(
        "OrcaSlicer Filament Library", "Druckprofile weiterer Hersteller (umgewandelt)",
        "© SoftFever und Mitwirkende", "AGPL-3.0", "https://github.com/SoftFever/OrcaSlicer", "licenses/agpl-3.0.txt",
    ),
    ThirdParty(
        "Android Jetpack (AndroidX, Compose, Material)", "Programmbibliotheken der App",
        "© The Android Open Source Project", "Apache-2.0", "https://developer.android.com/jetpack", "licenses/apache-2.0.txt",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(appVersion: String, onBack: () -> Unit, onOpenUrl: (String) -> Unit) {
    val ctx = LocalContext.current
    var showLicense by remember { mutableStateOf<Pair<String, String>?>(null) }
    fun openLicense(title: String, asset: String) {
        val text = runCatching { ctx.assets.open(asset).bufferedReader().readText() }.getOrDefault("Lizenztext nicht gefunden.")
        showLicense = title to text
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Über die App") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AboutCard("Filament") {
                Text("Version $appVersion", style = MaterialTheme.typography.bodyMedium)
                Text("© 2026 m1305", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Freie Software unter der GNU Affero General Public License 3.0 (AGPL-3.0). " +
                        "Du darfst die App nutzen, weitergeben und verändern; veränderte Versionen müssen " +
                        "ebenfalls mit Quellcode unter der AGPL-3.0 weitergegeben werden.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onOpenUrl(SOURCE_URL) }) { Text("Quellcode") }
                    OutlinedButton(onClick = { openLicense("AGPL-3.0", "licenses/agpl-3.0.txt") }) { Text("Lizenztext") }
                }
            }

            AboutCard("Haftungsausschluss") {
                Hint(
                    "Alle Angaben – Restmengen, Längen, Preise und vorgeschlagene Druckeinstellungen – sind ohne Gewähr. " +
                        "Bitte beachte immer die Angaben des Filament- und Druckerherstellers. " +
                        "Die App wird ohne jede Garantie bereitgestellt (siehe AGPL-3.0, Abschnitte 15 und 16).",
                )
            }

            AboutCard("Marken") {
                Hint(
                    "Diese App ist ein privates Projekt und steht in keiner Verbindung zu Bambu Lab oder den genannten " +
                        "Filament-Herstellern. Produkt- und Markennamen gehören ihren jeweiligen Inhabern und werden nur " +
                        "zur Beschreibung verwendet.",
                )
            }

            AboutCard("Datenschutz") {
                Hint(
                    "Alle deine Daten (Rollen, Verbrauch, Einstellungen) bleiben auf deinem Gerät. " +
                        "Es gibt kein Konto, keine Werbung und kein Tracking. Datensicherungen erstellst du selbst als Datei.",
                )
                Hint(
                    "Die App verbindet sich nur mit GitHub (GitHub Inc., USA): beim Suchen nach App-Updates " +
                        "(abschaltbar in den Einstellungen), beim Aktualisieren der Filament-Datenbank (nur auf Knopfdruck) " +
                        "und beim Herunterladen eines Updates. Dabei erhält GitHub technisch bedingt die IP-Adresse deines " +
                        "Geräts. Es gilt die Datenschutzerklärung von GitHub.",
                )
                TextButton(
                    onClick = { onOpenUrl("https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement") },
                    contentPadding = PaddingValues(0.dp),
                ) { Text("Datenschutzerklärung von GitHub") }
            }

            AboutCard("Verwendete Daten und Bibliotheken") {
                THIRD_PARTY.forEachIndexed { i, t ->
                    if (i > 0) HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(t.name, style = MaterialTheme.typography.titleSmall)
                        Text("${t.use} · ${t.license}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(t.copyright, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row {
                            TextButton(onClick = { onOpenUrl(t.url) }, contentPadding = PaddingValues(end = 12.dp)) { Text("Quelle") }
                            TextButton(onClick = { openLicense("${t.name} – ${t.license}", t.asset) }) { Text("Lizenz") }
                        }
                    }
                }
            }
        }
    }

    showLicense?.let { (title, text) ->
        AlertDialog(
            onDismissRequest = { showLicense = null },
            title = { Text(title) },
            text = {
                SelectionContainer {
                    Text(
                        text, fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 13.sp,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showLicense = null }) { Text("Schließen") } },
        )
    }
}

@Composable
private fun AboutCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall)
