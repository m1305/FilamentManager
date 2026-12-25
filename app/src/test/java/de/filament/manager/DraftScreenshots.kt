package de.filament.manager

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Rule
import org.junit.Test

/** Layout-Entwürfe: "Marken & Farben" in der Hauptansicht und Spulen ganz in Farbe. */
class DraftScreenshots {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, theme = "android:Theme.Material.Light.NoActionBar")

    private val now = 1_765_000_000_000L
    private fun sp(id: Long, brand: String, mat: String, name: String, argb: Long, used: Double = 0.0, line: String = "") =
        Spool(id, brand, mat, name, argb, 1.75, 1000.0, 250.0, 22.0, now + id,
            if (used > 0) listOf(Usage(id * 10, used, "", now)) else emptyList(), line = line)

    private val spools = listOf(
        sp(1, "Bambu Lab", "PLA", "Charcoal", 0xFF000000, 458.0, "Matte"),
        sp(2, "Bambu Lab", "PLA", "Charcoal", 0xFF000000, line = "Matte"),
        sp(3, "Bambu Lab", "PLA", "Charcoal", 0xFF000000, line = "Matte"),
        sp(4, "Bambu Lab", "PLA", "Jade White", 0xFFF2F2EA, 120.0, "Basic"),
        sp(5, "Bambu Lab", "PETG", "Rot", 0xFFC62828, 820.0, "HF"),
        sp(6, "Bambu Lab", "PLA", "Bambu Green", 0xFF00AE42, line = "Basic"),
        sp(7, "Polymaker", "PLA", "Weiß", 0xFFF5F5F5, line = "PolyTerra"),
        sp(8, "Polymaker", "PLA", "Weiß", 0xFFF5F5F5, 300.0, "PolyTerra"),
        sp(9, "Polymaker", "PLA", "Lavendel", 0xFFB39DDB, 650.0, "PolyTerra"),
        sp(10, "eSun", "PETG", "Blau", 0xFF1E88E5, 905.0),
        sp(11, "eSun", "PETG", "Schwarz", 0xFF212121),
        sp(12, "Prusament", "PLA", "Orange", 0xFFFB8C00, 700.0),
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

    // ---------------- Entwurf A: Leiste unten mit zwei Bereichen ----------------
    @Composable
    private fun BottomBar(selected: Int) {
        NavigationBar {
            NavigationBarItem(selected = selected == 0, onClick = {}, icon = { Icon(Icons.Default.Inventory2, null) }, label = { Text("Rollen") })
            NavigationBarItem(selected = selected == 1, onClick = {}, icon = { Icon(Icons.Default.Palette, null) }, label = { Text("Marken & Farben") })
        }
    }

    @Test fun a1_unten_rollen() = paparazzi.snapshot {
        Wrap { Scaffold(bottomBar = { BottomBar(0) }) { p -> Box(Modifier.padding(p)) { ListScreen(spools, {}, {}, { _, _, _ -> }) } } }
    }
    @Test fun a2_unten_marken() = paparazzi.snapshot {
        Wrap { Scaffold(bottomBar = { BottomBar(1) }) { p -> Box(Modifier.padding(p)) { BrandScreen(spools, {}, showBack = false) } } }
    }

    // ---------------- Entwurf B: Marken-Leiste in der Übersicht ----------------
    @Composable
    private fun BrandStrip() {
        val stats = groupStats(spools, StatsGroup.BRAND)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Marken", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("Alle anzeigen ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stats) { g ->
                    Card(Modifier.width(132.dp)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(g.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text("${g.rolls} Rollen · ${g.colors.size} Farben", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(5.dp))) {
                                g.colors.forEach { c -> Box(Modifier.weight(c.rolls.toFloat()).fillMaxHeight().background(Color(c.argb))) }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test fun b_leiste() = paparazzi.snapshot {
        Wrap { ListScreen(spools, {}, {}, { _, _, _ -> }, layout = ListLayout.TILES, header = { BrandStrip() }) }
    }

    // ---------------- Entwurf C: Übersicht nach Marken gegliedert ----------------
    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Test fun c_abschnitte() = paparazzi.snapshot {
        Wrap {
            Scaffold(topBar = { TopAppBar(title = { Text("Meine Filamente") }) }) { p ->
                LazyColumn(Modifier.padding(p), contentPadding = PaddingValues(16.dp, 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            listOf("Alle", "Nach Marke", "Nach Material").forEachIndexed { i, t ->
                                SegmentedButton(selected = i == 1, onClick = {}, shape = SegmentedButtonDefaults.itemShape(i, 3), label = { Text(t) })
                            }
                        }
                    }
                    groupStats(spools, StatsGroup.BRAND).forEach { g ->
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text("${g.rolls} Rollen · ${g.colors.size} Farben · ${fmtGrams(g.remaining)}",
                                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))) {
                                    g.colors.forEach { c -> Box(Modifier.weight(c.rolls.toFloat()).fillMaxHeight().background(Color(c.argb))) }
                                }
                            }
                        }
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                g.spools.groupBy { it.groupKey }.values.forEach { grp ->
                                    Box(Modifier.width(112.dp)) { SpoolTile(grp, onClick = {}) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ---------------- Spulen ganz in Farbe: vorher / nachher ----------------
    @Test fun d1_spulen_bisher() = paparazzi.snapshot {
        Wrap { ListScreen(spools.take(5) + spools[9], {}, {}, { _, _, _ -> }, groupSame = false) }
    }
    @Test fun d2_spulen_ganz_farbig() = paparazzi.snapshot {
        Wrap {
            CompositionLocalProvider(LocalFullColorSpools provides true) {
                ListScreen(spools.take(5) + spools[9], {}, {}, { _, _, _ -> }, groupSame = false)
            }
        }
    }
}
