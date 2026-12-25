package de.filament.manager

import android.os.Bundle
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: SpoolViewModel = viewModel()
            val dark = when (vm.settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Statusleisten-Symbole passend zum gewählten Erscheinungsbild (hell/dunkel)
            SideEffect {
                val style = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            FilamentTheme(dark = dark) { App(vm) }
        }
    }
}

private val Teal = Color(0xFF00695C)

@Composable
fun FilamentTheme(
    dark: Boolean = isSystemInDarkTheme(),
    darkStyle: DarkStyle = DarkStyle.TEAL,
    content: @Composable () -> Unit,
) {
    val scheme = if (dark) darkStyle.scheme else lightColorScheme(
        primary = Teal, secondary = Color(0xFFF4511E),
        primaryContainer = Color(0xFFB2DFDB), onPrimaryContainer = Color(0xFF00251F),
        secondaryContainer = Color(0xFFDCEFEC), onSecondaryContainer = Color(0xFF00201C),
    )
    MaterialTheme(colorScheme = scheme, shapes = if (dark) darkStyle.shapes else androidx.compose.material3.Shapes(), content = content)
}

/** Neutral kühles Dunkelgrau; Container (Zusammenfassung, Knöpfe, Auswahl) grau statt farbig. */
private fun graphite(accent: Color, onAccent: Color) = darkColorScheme(
    primary = accent, onPrimary = onAccent, secondary = accent, onSecondary = onAccent,
    primaryContainer = Color(0xFF2B2E33), onPrimaryContainer = Color(0xFFE6E8EB),
    secondaryContainer = Color(0xFF34373D), onSecondaryContainer = Color(0xFFE6E8EB),
    tertiaryContainer = Color(0xFF2B2E33), onTertiaryContainer = Color(0xFFE6E8EB),
    background = Color(0xFF131416), surface = Color(0xFF131416),
    onBackground = Color(0xFFE6E8EB), onSurface = Color(0xFFE6E8EB),
    surfaceVariant = Color(0xFF2C2F34), onSurfaceVariant = Color(0xFFA9AEB6),
    surfaceContainerLowest = Color(0xFF0E0F11), surfaceContainerLow = Color(0xFF1A1B1E),
    surfaceContainer = Color(0xFF1D1F22), surfaceContainerHigh = Color(0xFF212327),
    surfaceContainerHighest = Color(0xFF24262A),
    outline = Color(0xFF6E737B), outlineVariant = Color(0xFF3A3D43),
)

/** Farbkonzepte für das dunkle Erscheinungsbild. */
enum class DarkStyle(val label: String, val scheme: androidx.compose.material3.ColorScheme, val shapes: androidx.compose.material3.Shapes) {
    /** Bisher: Petrol-Grün */
    TEAL("Petrol", darkColorScheme(
        primary = Color(0xFF4DB6AC), onPrimary = Color(0xFF00332E), secondary = Color(0xFFFF8A65),
        primaryContainer = Color(0xFF004D40), onPrimaryContainer = Color(0xFFB2DFDB),
        secondaryContainer = Color(0xFF1F3B38), onSecondaryContainer = Color(0xFFCCE8E4),
    ), androidx.compose.material3.Shapes()),

    /** Graphit mit Petrol: neutral kühles Grau, Akzent wie im hellen Layout, Flächen grau statt farbig */
    GRAPHITE_TEAL("Graphit · Petrol", graphite(accent = Color(0xFF5FC4B8), onAccent = Color(0xFF00201C)), androidx.compose.material3.Shapes()),

    /** Graphit mit Stahlblau: neutral kühles Grau, gedämpfter blauer Akzent */
    GRAPHITE_BLUE("Graphit · Stahlblau", graphite(accent = Color(0xFF9DB7D5), onAccent = Color(0xFF0D1C2C)), androidx.compose.material3.Shapes()),

    /** Graphit pur: nahezu ohne Akzentfarbe, Farbe kommt nur von den Filamenten */
    GRAPHITE_MONO("Graphit · Pur", graphite(accent = Color(0xFFE3E5E8), onAccent = Color(0xFF1A1B1E)), androidx.compose.material3.Shapes()),
}

/** Einfache Navigation: Liste -> Detail -> Bearbeiten, dazu Einstellungen und Archiv */
@Composable
fun App(vm: SpoolViewModel = viewModel()) {
    val context = LocalContext.current
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var rebuyFrom by rememberSaveable { mutableStateOf<Long?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showArchive by rememberSaveable { mutableStateOf(false) }
    var showBrands by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var brandsBy by rememberSaveable { mutableStateOf(StatsGroup.BRAND) }
    var dbDialog by rememberSaveable { mutableStateOf(false) }
    var emptyPrompt by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingImport by remember { mutableStateOf<Backup?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    /** Verbrauch buchen; ist die Rolle danach leer, Archivieren vorschlagen. */
    fun addUsage(id: Long, g: Double, note: String) {
        vm.addUsage(id, g, note)
        val s = vm.get(id)
        if (s != null && !s.archived && s.remaining <= 0.0) emptyPrompt = id
    }

    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { toast("Kein Browser gefunden") }
    }

    fun startRebuy(id: Long) {
        rebuyFrom = id; editId = null; editing = true
    }

    // --- Datensicherung über den Android-Dateidialog ---
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(vm.exportJson().toByteArray()) }
        }.onSuccess { toast("Sicherung gespeichert: ${vm.spools.size} Rollen") }
            .onFailure { toast("Speichern fehlgeschlagen: ${it.message}") }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
            vm.parseBackup(text)
        }.onSuccess { pendingImport = it }
            .onFailure { toast("Die Datei ist keine gültige Filament-Sicherung.") }
    }

    if (dbDialog) DbInfoDialog(vm.db, vm.profiles, vm.updateState, vm::updateDb, onDismiss = { dbDialog = false; vm.resetUpdateState() })

    pendingImport?.let { b ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Sicherung importieren") },
            text = {
                Text(
                    "Die Sicherung enthält ${b.spools.size} Rollen" +
                        (b.exported?.let { " (gespeichert am ${it.take(10).split("-").reversed().joinToString(".")})" } ?: "") + ".\n\n" +
                        "„Ersetzen“ löscht deine aktuellen ${vm.spools.size} Rollen und übernimmt die Sicherung samt Einstellungen.\n" +
                        "„Hinzufügen“ ergänzt nur Rollen, die noch fehlen."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = vm.applyBackup(b, replace = true); pendingImport = null
                    detailId = null; toast("$n Rollen wiederhergestellt")
                }) { Text("Ersetzen") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { pendingImport = null }) { Text("Abbrechen") }
                    TextButton(onClick = {
                        val n = vm.applyBackup(b, replace = false); pendingImport = null
                        toast(if (n == 0) "Keine neuen Rollen gefunden" else "$n Rollen hinzugefügt")
                    }) { Text("Hinzufügen") }
                }
            },
        )
    }

    emptyPrompt?.let { id ->
        val s = vm.get(id)
        if (s == null) emptyPrompt = null else AlertDialog(
            onDismissRequest = { emptyPrompt = null },
            title = { Text("Rolle ist leer") },
            text = { Text("„${s.title}“ ist aufgebraucht. Ins Archiv verschieben? Der Verlauf bleibt erhalten.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.setArchived(id, true); emptyPrompt = null
                    if (detailId == id) detailId = null
                }) { Text("Archivieren") }
            },
            dismissButton = { TextButton(onClick = { emptyPrompt = null }) { Text("Behalten") } },
        )
    }

    when {
        editing -> {
            BackHandler { editing = false; rebuyFrom = null }
            EditSpoolScreen(
                spool = editId?.let { vm.get(it) },
                db = vm.db,
                profiles = vm.profiles,
                settings = vm.settings,
                template = rebuyFrom?.let { vm.get(it) },
                recentColors = vm.spools.sortedByDescending { it.created }
                    .map { PresetColor(it.colorName, it.colorArgb) }.distinctBy { it.argb }.take(8),
                onCustomColorsChange = { vm.updateSettings(vm.settings.copy(customColors = it)) },
                onCancel = { editing = false; rebuyFrom = null },
                onSave = { spool, start ->
                    val id = vm.upsert(spool, start)
                    editing = false
                    rebuyFrom = null
                    showArchive = false
                    detailId = id
                },
            )
        }
        detailId != null && vm.get(detailId!!) != null -> {
            BackHandler { detailId = null }
            DetailScreen(
                spool = vm.get(detailId!!)!!,
                profiles = vm.profiles,
                onSetProfile = { vm.setProfile(detailId!!, it) },
                onBack = { detailId = null },
                onEdit = { editId = detailId; rebuyFrom = null; editing = true },
                onDelete = { vm.delete(detailId!!); detailId = null },
                onArchive = { a ->
                    vm.setArchived(detailId!!, a)
                    toast(if (a) "Ins Archiv verschoben" else "Zurück in der Übersicht")
                    if (a) detailId = null
                },
                onRebuy = { startRebuy(detailId!!) },
                onAddUsage = { g, note -> addUsage(detailId!!, g, note) },
                onDeleteUsage = { vm.deleteUsage(detailId!!, it) },
            )
        }
        showAbout -> {
            BackHandler { showAbout = false }
            AboutScreen(appVersion = vm.appVersion, onBack = { showAbout = false }, onOpenUrl = { openUrl(it) })
        }
        showSettings -> {
            BackHandler { showSettings = false }
            SettingsScreen(
                settings = vm.settings,
                onChange = vm::updateSettings,
                onBack = { showSettings = false },
                onOpenDb = { dbDialog = true },
                profiles = vm.profiles,
                onExport = { exportLauncher.launch("filament-sicherung-${LocalDate.now()}.json") },
                onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                appVersion = vm.appVersion,
                updateCheck = vm.updateCheck,
                onCheckUpdate = { vm.checkForUpdate(manual = true) },
                onOpenAbout = { showAbout = true },
            )
        }
        showBrands -> {
            BackHandler { showBrands = false }
            BrandScreen(
                spools = vm.spools.filterNot { it.archived },
                onBack = { showBrands = false },
                onOpen = { detailId = it },
                by = brandsBy,
                onByChange = { brandsBy = it },
            )
        }
        showArchive -> {
            BackHandler { showArchive = false }
            ArchiveScreen(
                spools = vm.spools.filter { it.archived },
                onBack = { showArchive = false },
                onOpen = { detailId = it },
                onRebuy = { startRebuy(it) },
            )
        }
        else -> ListScreen(
            spools = vm.spools.filterNot { it.archived },
            onOpen = { detailId = it },
            onAdd = { editId = null; rebuyFrom = null; editing = true },
            onAddUsage = { id, g, note -> addUsage(id, g, note) },
            onOpenSettings = { showSettings = true },
            onOpenDb = { dbDialog = true },
            groupSame = vm.settings.groupSame,
            layout = vm.settings.listLayout,
            onLayoutChange = { vm.updateSettings(vm.settings.copy(listLayout = it)) },
            grouping = vm.settings.listGrouping,
            onGroupingChange = { vm.updateSettings(vm.settings.copy(listGrouping = it)) },
            archivedCount = vm.spools.count { it.archived },
            onOpenArchive = { showArchive = true },
            onOpenBrands = { showBrands = true },
            onOpenAbout = { showAbout = true },
            update = vm.update,
            onDownloadUpdate = { vm.update?.let { openUrl(it.apkUrl ?: it.pageUrl) } },
            onDismissUpdate = vm::dismissUpdate,
        )
    }
}
