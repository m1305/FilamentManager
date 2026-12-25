package de.filament.manager

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, theme = "android:Theme.Material.Light.NoActionBar")

    private val db = parseDb(File("src/main/assets/spoolmandb.json").readText(), false)
    private val profiles = parseProfiles(File("src/main/assets/profiles_a1.json").readText())

    private val now = 1_765_000_000_000L
    private val sample = listOf(
        Spool(1, "Bambu Lab", "PLA", "Charcoal", 0xFF000000, 1.75, 1000.0, 250.0, 22.99, now,
            listOf(Usage(11, 312.0, "Werkzeughalter", now), Usage(12, 145.5, "Benchy x3", now + 1000)), line = "Matte", density = 1.32),
        Spool(2, "eSun", "PETG", "Blau", 0xFF1E88E5, 1.75, 1000.0, 0.0, 22.0, now, listOf(Usage(21, 905.0, "", now))),
        Spool(3, "Prusament", "PLA", "Orange", 0xFFFB8C00, 1.75, 1000.0, 0.0, null, now, listOf(Usage(31, 700.0, "", now))),
        Spool(4, "Polymaker", "PLA", "Weiß", 0xFFF5F5F5, 1.75, 1000.0, 0.0, null, now, line = "PolyTerra"),
        Spool(5, "Bambu Lab", "PLA", "Charcoal", 0xFF000000, 1.75, 1000.0, 250.0, 22.99, now + 5000, line = "Matte", density = 1.32),
        Spool(6, "Bambu Lab", "PLA", "Charcoal", 0xFF000000, 1.75, 1000.0, 250.0, 22.99, now + 9000, line = "Matte", density = 1.32),
    )
    private val archived = listOf(
        Spool(7, "eSun", "PETG", "Rot", 0xFFE53935, 1.75, 1000.0, 0.0, 20.0, now, listOf(Usage(71, 1000.0, "", now)), archived = true),
        Spool(8, "Sunlu", "PLA+", "Gelb", 0xFFFDD835, 1.75, 1000.0, 0.0, null, now, listOf(Usage(81, 985.0, "", now)), archived = true),
    )

    @Composable
    private fun Wrap(content: @Composable () -> Unit) {
        val lo = LocalLifecycleOwner.current
        val owner = object : OnBackPressedDispatcherOwner {
            override val onBackPressedDispatcher = OnBackPressedDispatcher()
            override val lifecycle: Lifecycle get() = lo.lifecycle
        }
        CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides owner) { FilamentTheme(content = content) }
    }

    @Test fun list() = paparazzi.snapshot { Wrap { ListScreen(sample, {}, {}, { _, _, _ -> }) } }
    @Test fun detail() = paparazzi.snapshot { Wrap { DetailScreen(sample[0], profiles, onSetProfile = {}, onBack = {}, onEdit = {}, onDelete = {}, onAddUsage = { _, _ -> }, onDeleteUsage = {}) } }
    @Test fun detailOrca() = paparazzi.snapshot { Wrap { DetailScreen(sample[1], profiles, onSetProfile = {}, onBack = {}, onEdit = {}, onDelete = {}, onAddUsage = { _, _ -> }, onDeleteUsage = {}) } }
    @Test fun edit() = paparazzi.snapshot { Wrap { EditSpoolScreen(null, db, profiles, AppSettings(), {}, { _, _ -> }) } }
    @Test fun pickerMakers() = paparazzi.snapshot { Wrap { DbPickerScreen(db, onCancel = {}, onPick = {}) } }
    @Test fun pickerBambu() = paparazzi.snapshot { Wrap { DbPickerScreen(db, onCancel = {}, onPick = {}, initialManufacturer = "Bambu Lab") } }
    @Test fun settingsCards() = paparazzi.snapshot {
        Wrap {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                listOf(sample[0], sample[1], sample[2]).forEach { s ->
                    val (p, manual) = s.effectiveProfile(profiles)
                    PrintSettingsCard(profiles.printer, p, manual, s.brand, {})
                }
            }
        }
    }
    private val mine = AppSettings(materials = setOf("PLA", "PETG", "TPU"), diameters = setOf(1.75))
    @Test fun settings() = paparazzi.snapshot { Wrap { SettingsScreen(mine, {}, {}, {}, profiles) } }
    @Test fun editMine() = paparazzi.snapshot { Wrap { EditSpoolScreen(null, db, profiles, mine, {}, { _, _ -> }) } }
    @Test fun settingsDark() = paparazzi.snapshot {
        FilamentTheme(dark = true) { SettingsScreen(mine.copy(theme = ThemeMode.DARK), {}, {}, {}, profiles) }
    }
    @Test fun listDark() = paparazzi.snapshot { FilamentTheme(dark = true) { ListScreen(sample, {}, {}, { _, _, _ -> }) } }
    @Test fun listGrouped() = paparazzi.snapshot { Wrap { ListScreen(sample, {}, {}, { _, _, _ -> }, archivedCount = 2) } }
    @Test fun groupExpanded() = paparazzi.snapshot {
        Wrap { GroupCard(listOf(sample[0], sample[4], sample[5]), expanded = true, onToggle = {}, onOpen = {}, onQuickUse = {}) }
    }
    @Test fun archive() = paparazzi.snapshot { Wrap { ArchiveScreen(archived, {}, {}, {}) } }
    @Test fun detailArchived() = paparazzi.snapshot { Wrap { DetailScreen(archived[0], profiles, onSetProfile = {}, onBack = {}, onEdit = {}, onDelete = {}, onAddUsage = { _, _ -> }, onDeleteUsage = {}) } }
    @Test fun listUpdate() = paparazzi.snapshot {
        Wrap { ListScreen(sample.take(3), {}, {}, { _, _, _ -> }, update = UpdateInfo("1.5", "x", "y")) }
    }
    @Test fun settingsUpdate() = paparazzi.snapshot {
        Wrap { SettingsScreen(mine, {}, {}, {}, profiles, appVersion = "1.4", updateCheck = UpdateCheckState.Result("Du hast die neueste Version (1.4).")) }
    }
    @Test fun editColors() = paparazzi.snapshot {
        Wrap {
            Column(Modifier.padding(16.dp)) {
                ColorPalette(
                    selectedArgb = 0xFF1A2B6D,
                    myColors = listOf(PresetColor("Galaxy Blue", 0xFF1A2B6D), PresetColor("Mint", 0xFF98E2C6)),
                    recent = listOf(PresetColor("Jade White", 0xFFF2F2EA), PresetColor("Bambu Green", 0xFF00AE42)),
                    onSelect = {}, onAddCustom = {}, onEditCustom = {},
                )
            }
        }
    }
    @Test fun colorPicker() = paparazzi.snapshot {
        Wrap { ColorPickerDialog("Eigene Farbe", 0xFF1A2B6D, "Galaxy Blue", true, {}, { _, _, _ -> }) }
    }
    @Test fun listTiles() = paparazzi.snapshot { Wrap { ListScreen(sample, {}, {}, { _, _, _ -> }, layout = ListLayout.TILES) } }
    @Test fun listTilesDark() = paparazzi.snapshot {
        FilamentTheme(dark = true) { ListScreen(sample, {}, {}, { _, _, _ -> }, layout = ListLayout.TILES, groupSame = false) }
    }
    private val brandSample = sample + listOf(
        Spool(20, "Bambu Lab", "PLA", "Jade White", 0xFFF2F2EA, 1.75, 1000.0, 250.0, null, now, line = "Basic"),
        Spool(21, "Bambu Lab", "PETG", "Rot", 0xFFC62828, 1.75, 1000.0, 250.0, null, now, line = "HF"),
        Spool(22, "Bambu Lab", "PLA", "Bambu Green", 0xFF00AE42, 1.75, 1000.0, 250.0, null, now, line = "Basic"),
        Spool(23, "Polymaker", "PLA", "Weiß", 0xFFF5F5F5, 1.75, 1000.0, 0.0, null, now, line = "PolyTerra"),
        Spool(24, "Polymaker", "PLA", "Lavendel", 0xFFB39DDB, 1.75, 1000.0, 0.0, null, now, line = "PolyTerra"),
        Spool(25, "eSun", "PETG", "Schwarz", 0xFF212121, 1.75, 1000.0, 0.0, null, now),
    )
    @Test fun brands() = paparazzi.snapshot { Wrap { BrandScreen(brandSample, {}) } }
    @Test fun brandsDark() = paparazzi.snapshot { FilamentTheme(dark = true) { BrandScreen(brandSample, {}) } }
    @Test fun listByBrand() = paparazzi.snapshot {
        Wrap { ListScreen(brandSample, {}, {}, { _, _, _ -> }, layout = ListLayout.TILES, grouping = ListGrouping.BRAND) }
    }
    @Test fun listByMaterialCards() = paparazzi.snapshot {
        Wrap { ListScreen(brandSample, {}, {}, { _, _, _ -> }, grouping = ListGrouping.MATERIAL) }
    }
    @Test fun listByBrandDark() = paparazzi.snapshot {
        FilamentTheme(dark = true) { ListScreen(brandSample, {}, {}, { _, _, _ -> }, layout = ListLayout.TILES, grouping = ListGrouping.BRAND) }
    }
    @Test fun brandsMaterial() = paparazzi.snapshot { Wrap { BrandScreen(brandSample, {}, by = StatsGroup.MATERIAL) } }
    @Test fun about() = paparazzi.snapshot { Wrap { AboutScreen("1.8", {}, {}) } }
    @Test fun correct() = paparazzi.snapshot { Wrap { CorrectRemainingDialog(sample[0], {}, {}) } }
    // Entwürfe dunkle Farbkonzepte: Kacheln nach Marke, Karten, Detail
    private fun darkTiles(st: DarkStyle) = paparazzi.snapshot {
        FilamentTheme(dark = true, darkStyle = st) { ListScreen(brandSample, {}, {}, { _, _, _ -> }, layout = ListLayout.TILES, grouping = ListGrouping.BRAND) }
    }
    private fun darkCards(st: DarkStyle) = paparazzi.snapshot {
        FilamentTheme(dark = true, darkStyle = st) { ListScreen(brandSample, {}, {}, { _, _, _ -> }) }
    }
    private fun darkDetail(st: DarkStyle) = paparazzi.snapshot {
        FilamentTheme(dark = true, darkStyle = st) {
            DetailScreen(sample[0], profiles, onSetProfile = {}, onBack = {}, onEdit = {}, onDelete = {}, onAddUsage = { _, _ -> }, onDeleteUsage = {})
        }
    }
    @Test fun darkTealTiles() = darkTiles(DarkStyle.GRAPHITE_TEAL)
    @Test fun darkTealCards() = darkCards(DarkStyle.GRAPHITE_TEAL)
    @Test fun darkTealDetail() = darkDetail(DarkStyle.GRAPHITE_TEAL)
    @Test fun darkBlueTiles() = darkTiles(DarkStyle.GRAPHITE_BLUE)
    @Test fun darkBlueCards() = darkCards(DarkStyle.GRAPHITE_BLUE)
    @Test fun darkBlueDetail() = darkDetail(DarkStyle.GRAPHITE_BLUE)
    @Test fun darkMonoTiles() = darkTiles(DarkStyle.GRAPHITE_MONO)
    @Test fun darkMonoCards() = darkCards(DarkStyle.GRAPHITE_MONO)
    @Test fun darkMonoDetail() = darkDetail(DarkStyle.GRAPHITE_MONO)
    @Test fun usage() = paparazzi.snapshot { Wrap { UsageDialog(sample[0], {}, { _, _ -> }) } }

    @Test fun math() {
        val s = sample[2]
        assertEquals(300.0, s.remaining, 0.001)
        assertEquals(2.98, s.gramsPerMeter, 0.01)
        assertEquals(1.75, parseNum("1,75")!!, 0.0)
        assertEquals("1000", fmtInput(1000.0))
    }
}
