package de.filament.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

/** Eine Farbe einer Marke: wie viele Rollen und wie viel Filament noch übrig ist. */
data class BrandColor(val name: String, val argb: Long, val material: String, val rolls: Int, val remaining: Double)

data class BrandStats(val brand: String, val rolls: Int, val remaining: Double, val materials: List<String>, val colors: List<BrandColor>)

/** Fasst die Rollen nach Marke zusammen; meiste Rollen zuerst. */
fun brandStats(spools: List<Spool>): List<BrandStats> =
    spools.groupBy { it.brand.trim().ifBlank { "Ohne Marke" } }.map { (brand, list) ->
        val colors = list.groupBy { Triple(it.colorName.trim().lowercase(), it.colorArgb, it.material) }.values.map { c ->
            BrandColor(c[0].colorName.trim().ifBlank { argbToHex(c[0].colorArgb) }, c[0].colorArgb, c[0].material, c.size, c.sumOf { it.remaining })
        }.sortedWith(compareByDescending<BrandColor> { it.rolls }.thenBy { it.name.lowercase() })
        BrandStats(brand, list.size, list.sumOf { it.remaining }, list.map { it.material }.distinct().sorted(), colors)
    }.sortedWith(compareByDescending<BrandStats> { it.rolls }.thenBy { it.brand.lowercase() })

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandScreen(spools: List<Spool>, onBack: () -> Unit) {
    val stats = remember(spools) { brandStats(spools) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Marken") },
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
                        BigStat("${stats.size}", "Marken", Modifier.weight(1f))
                        BigStat("${spools.size}", "Rollen", Modifier.weight(1f))
                        BigStat("${stats.sumOf { it.colors.size }}", "Farben", Modifier.weight(1f))
                    }
                }
            }
            items(stats, key = { it.brand }) { BrandCard(it) }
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
private fun BrandCard(b: BrandStats) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(b.brand, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${b.colors.size} ${if (b.colors.size == 1) "Farbe" else "Farben"} · ${b.materials.joinToString(", ")} · ${fmtGrams(b.remaining)} übrig",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${b.rolls}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary)
                    Text(if (b.rolls == 1) "Rolle" else "Rollen", style = MaterialTheme.typography.labelSmall)
                }
            }
            // Farbleiste: jede Farbe so breit wie ihr Anteil an den Rollen der Marke
            Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(7.dp))) {
                b.colors.forEach { c -> Box(Modifier.weight(c.rolls.toFloat()).fillMaxHeight().background(Color(c.argb))) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                b.colors.forEach { c -> ColorCountChip(c) }
            }
        }
    }
}

@Composable
private fun ColorCountChip(c: BrandColor) {
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(Color(c.argb))
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(c.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 140.dp))
        Text(" ${c.material}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (c.rolls > 1) Text("  ×${c.rolls}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
    }
}
