package de.filament.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/** Wonach die Seite "Marken" gruppiert. */
enum class StatsGroup(val label: String) { BRAND("Marke"), MATERIAL("Material") }

/** Eine Farbe innerhalb einer Gruppe; [detail] ist das Material (bei Marken) bzw. die Marke (bei Materialien). */
data class StatColor(val name: String, val argb: Long, val detail: String, val spools: List<Spool>) {
    val rolls get() = spools.size
}

data class StatGroup(val title: String, val spools: List<Spool>, val details: List<String>, val colors: List<StatColor>) {
    val rolls get() = spools.size
    val remaining get() = spools.sumOf { it.remaining }
}

/** Marke für Gruppierung und Filter; leere Marke wird zu "Ohne Marke". */
val Spool.brandLabel: String get() = brand.trim().ifBlank { "Ohne Marke" }

fun rollsText(n: Int) = if (n == 1) "1 Rolle" else "$n Rollen"
fun colorsText(n: Int) = if (n == 1) "1 Farbe" else "$n Farben"

/** Wahrgenommene Helligkeit 0 (schwarz) .. 1 (weiß). */
fun brightness(argb: Long): Double {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
}

/**
 * Fasst Rollen nach Marke oder Material zusammen.
 * Gruppen: meiste Rollen zuerst. Farben: meiste Rollen zuerst, dann von hell nach dunkel.
 */
fun groupStats(spools: List<Spool>, by: StatsGroup): List<StatGroup> {
    val key: (Spool) -> String = if (by == StatsGroup.BRAND) { s -> s.brandLabel } else { s -> s.material }
    val detail: (Spool) -> String = if (by == StatsGroup.BRAND) { s -> s.material } else { s -> s.brandLabel }
    return spools.groupBy(key).map { (title, list) ->
        val colors = list.groupBy { Triple(it.colorName.trim().lowercase(), it.colorArgb, detail(it)) }.values.map { c ->
            StatColor(c[0].colorName.trim().ifBlank { argbToHex(c[0].colorArgb) }, c[0].colorArgb, detail(c[0]), c)
        }.sortedWith(
            compareByDescending<StatColor> { it.rolls }
                .thenByDescending { brightness(it.argb) }
                .thenBy { it.name.lowercase() }
        )
        StatGroup(title, list, list.map(detail).distinct().sorted(), colors)
    }.sortedWith(compareByDescending<StatGroup> { it.rolls }.thenBy { it.title.lowercase() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandScreen(
    spools: List<Spool>,
    onBack: () -> Unit,
    onOpen: (Long) -> Unit = {},
    by: StatsGroup = StatsGroup.BRAND,
    onByChange: (StatsGroup) -> Unit = {},
) {
    var pick by remember { mutableStateOf<StatColor?>(null) }
    val stats = remember(spools, by) { groupStats(spools, by) }
    val colorCount = remember(spools) { spools.map { it.colorName.trim().lowercase() to it.colorArgb }.distinct().size }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Marken & Farben") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp)) {
                        BigStat("${spools.map { it.brand.trim() }.distinct().size}", "Marken", Modifier.weight(1f))
                        BigStat("${spools.size}", "Rollen", Modifier.weight(1f))
                        BigStat("$colorCount", "Farben", Modifier.weight(1f))
                    }
                }
            }
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    StatsGroup.entries.forEachIndexed { i, g ->
                        SegmentedButton(
                            selected = by == g,
                            onClick = { onByChange(g) },
                            shape = SegmentedButtonDefaults.itemShape(i, StatsGroup.entries.size),
                            label = { Text("Nach ${g.label}") },
                        )
                    }
                }
            }
            if (stats.isEmpty()) item {
                Text("Noch keine Rollen.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(stats, key = { "${by.name}:${it.title}" }) { g ->
                GroupStatCard(g, by, onColor = { c -> if (c.rolls == 1) onOpen(c.spools[0].id) else pick = c })
            }
        }
    }

    // Mehrere Rollen derselben Farbe: Auswahl, welche geöffnet werden soll
    pick?.let { c ->
        Dialog(onDismissRequest = { pick = null }) {
            GroupCard(
                c.spools.sortedBy { it.fraction }, expanded = true, onToggle = { pick = null },
                onOpen = { pick = null; onOpen(it) }, onQuickUse = { pick = null; onOpen(it.id) },
            )
        }
    }
}

@Composable
private fun BigStat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupStatCard(g: StatGroup, by: StatsGroup, onColor: (StatColor) -> Unit) {
    val details = if (by == StatsGroup.BRAND) g.details.joinToString(", ")
    else "${g.details.size} ${if (g.details.size == 1) "Marke" else "Marken"}"
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${g.colors.size} ${if (g.colors.size == 1) "Farbe" else "Farben"} · $details · ${fmtGrams(g.remaining)} übrig",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${g.rolls}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary)
                    Text(if (g.rolls == 1) "Rolle" else "Rollen", style = MaterialTheme.typography.labelSmall)
                }
            }
            // Farbleiste: jede Farbe so breit wie ihr Anteil an den Rollen
            Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(7.dp))) {
                g.colors.forEach { c -> Box(Modifier.weight(c.rolls.toFloat()).fillMaxHeight().background(Color(c.argb))) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                g.colors.forEach { c -> ColorCountChip(c) { onColor(c) } }
            }
        }
    }
}

@Composable
private fun ColorCountChip(c: StatColor, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(Color(c.argb))
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(c.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 140.dp))
        Text(" ${c.detail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 90.dp))
        if (c.rolls > 1) Text("  ×${c.rolls}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
    }
}
