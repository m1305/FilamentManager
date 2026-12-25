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

/** Farbkonzepte für das dunkle Erscheinungsbild. */
enum class DarkStyle(val label: String, val scheme: androidx.compose.material3.ColorScheme, val shapes: androidx.compose.material3.Shapes) {
    /** Bisher: Petrol-Grün */
    TEAL("Petrol", darkColorScheme(
        primary = Color(0xFF4DB6AC), onPrimary = Color(0xFF00332E), secondary = Color(0xFFFF8A65),
        primaryContainer = Color(0xFF004D40), onPrimaryContainer = Color(0xFFB2DFDB),
        secondaryContainer = Color(0xFF1F3B38), onSecondaryContainer = Color(0xFFCCE8E4),
    ), androidx.compose.material3.Shapes()),

    /** Werkstatt: neutrales Graphit, Akzent Bernstein/Orange, eher eckig */
    WORKSHOP("Werkstatt", darkColorScheme(
        primary = Color(0xFFFFB74D), onPrimary = Color(0xFF3A2300), secondary = Color(0xFF90A4AE),
        primaryContainer = Color(0xFF5A3A00), onPrimaryContainer = Color(0xFFFFDDB0),
        secondaryContainer = Color(0xFF3A3530), onSecondaryContainer = Color(0xFFFFE0C2),
        background = Color(0xFF151515), surface = Color(0xFF151515),
        onBackground = Color(0xFFECE6E0), onSurface = Color(0xFFECE6E0),
        surfaceVariant = Color(0xFF34302C), onSurfaceVariant = Color(0xFFC9C1B8),
        surfaceContainerLowest = Color(0xFF0F0F0F), surfaceContainerLow = Color(0xFF1C1B1A),
        surfaceContainer = Color(0xFF211F1E), surfaceContainerHigh = Color(0xFF2A2826),
        surfaceContainerHighest = Color(0xFF2F2C2A),
        outline = Color(0xFF8A8178), outlineVariant = Color(0xFF4A4540),
    ), androidx.compose.material3.Shapes(
        extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(2.dp),
        small = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
        medium = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
        large = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
        extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    )),

    /** OLED: echtes Schwarz, Akzent Neon-Mint, sehr runde Formen */
    OLED("OLED-Schwarz", darkColorScheme(
        primary = Color(0xFF5CF2C8), onPrimary = Color(0xFF00382A), secondary = Color(0xFFFF6E9C),
        primaryContainer = Color(0xFF003D2E), onPrimaryContainer = Color(0xFF9FFFE3),
        secondaryContainer = Color(0xFF0F2A24), onSecondaryContainer = Color(0xFFB8FFE9),
        background = Color.Black, surface = Color.Black,
        onBackground = Color(0xFFF2F2F2), onSurface = Color(0xFFF2F2F2),
        surfaceVariant = Color(0xFF222222), onSurfaceVariant = Color(0xFFB0B0B0),
        surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0A0A0A),
        surfaceContainer = Color(0xFF101010), surfaceContainerHigh = Color(0xFF141414),
        surfaceContainerHighest = Color(0xFF161616),
        outline = Color(0xFF5E5E5E), outlineVariant = Color(0xFF2C2C2C),
    ), androidx.compose.material3.Shapes(
        extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
        small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
    )),

    /** Mitternacht: tiefes Nachtblau, Akzent Himmelblau mit Koralle */
    MIDNIGHT("Mitternacht", darkColorScheme(
        primary = Color(0xFF8AB4F8), onPrimary = Color(0xFF0B2A5B), secondary = Color(0xFFFF8A80),
        primaryContainer = Color(0xFF1E3A6E), onPrimaryContainer = Color(0xFFD6E3FF),
        secondaryContainer = Color(0xFF243552), onSecondaryContainer = Color(0xFFD6E3FF),
        background = Color(0xFF0E1522), surface = Color(0xFF0E1522),
        onBackground = Color(0xFFE2E8F2), onSurface = Color(0xFFE2E8F2),
        surfaceVariant = Color(0xFF2A3548), onSurfaceVariant = Color(0xFFB4C0D4),
        surfaceContainerLowest = Color(0xFF0A101A), surfaceContainerLow = Color(0xFF131C2C),
        surfaceContainer = Color(0xFF172133), surfaceContainerHigh = Color(0xFF1C2739),
        surfaceContainerHighest = Color(0xFF212D41),
        outline = Color(0xFF7B889E), outlineVariant = Color(0xFF34415A),
    ), androidx.compose.material3.Shapes()),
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
