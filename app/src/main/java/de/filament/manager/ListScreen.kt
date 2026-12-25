package de.filament.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

enum class SortMode(val label: String) { REMAINING("Restmenge"), NAME("Name"), MATERIAL("Material"), NEWEST("Neueste") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    spools: List<Spool>,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    onAddUsage: (Long, Double, String) -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenDb: () -> Unit = {},
    groupSame: Boolean = true,
    layout: ListLayout = ListLayout.CARDS,
    onLayoutChange: (ListLayout) -> Unit = {},
    archivedCount: Int = 0,
    onOpenArchive: () -> Unit = {},
    onOpenBrands: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    grouping: ListGrouping = ListGrouping.NONE,
    onGroupingChange: (ListGrouping) -> Unit = {},
    update: UpdateInfo? = null,
    onDownloadUpdate: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
) {
    var expanded by rememberSaveable { mutableStateOf(listOf<String>()) }
    var moreMenu by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(SortMode.REMAINING) }
    var sortMenu by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var usageFor by remember { mutableStateOf<Spool?>(null) }
    var groupDialog by remember { mutableStateOf<String?>(null) }
    var brandFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val materials = spools.map { it.material }.distinct().sorted()
    val brandStats = remember(spools) { groupStats(spools, StatsGroup.BRAND) }
    if (brandFilter != null && brandStats.none { it.title == brandFilter }) brandFilter = null
    val filtered = spools
        .filter { filter == null || it.material == filter }
        .filter { brandFilter == null || it.brandLabel == brandFilter }
        .filter { q -> query.isBlank() || listOf(q.brand, q.line, q.colorName, q.material).any { it.contains(query.trim(), true) } }
    // Gleiche Rollen zu Gruppen zusammenfassen; innerhalb der Gruppe die angebrochene Rolle zuerst
    val shown: List<List<Spool>> = (if (groupSame) filtered.groupBy { it.groupKey }.values.toList() else filtered.map { listOf(it) })
        .map { g -> g.sortedBy { it.fraction } }
        .let { list ->
            when (sort) {
                SortMode.REMAINING -> list.sortedBy { groupFraction(it) }
                SortMode.NAME -> list.sortedBy { it[0].title.lowercase() }
                SortMode.MATERIAL -> list.sortedWith(compareBy({ it[0].material }, { it[0].title.lowercase() }))
                SortMode.NEWEST -> list.sortedByDescending { g -> g.maxOf { it.created } }
            }
        }
    // Abschnitte je Marke/Material (Reihenfolge: meiste Rollen zuerst); ohne Gliederung ein Abschnitt ohne Kopf
    val sections: List<Pair<StatGroup?, List<List<Spool>>>> = when (grouping) {
        ListGrouping.NONE -> listOf(null to shown)
        else -> {
            val by = if (grouping == ListGrouping.BRAND) StatsGroup.BRAND else StatsGroup.MATERIAL
            val keyOf: (Spool) -> String = if (by == StatsGroup.BRAND) { s -> s.brandLabel } else { s -> s.material }
            groupStats(filtered, by).map { st -> st to shown.filter { keyOf(it[0]) == st.title } }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        TextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            placeholder = { Text("Suchen…") },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else Text("Meine Filamente", fontWeight = FontWeight.SemiBold)
                },
                actions = {
                    // Umschalten zwischen großen Karten und kleinen Kacheln
                    IconButton(onClick = {
                        onLayoutChange(if (layout == ListLayout.TILES) ListLayout.CARDS else ListLayout.TILES)
                    }) {
                        if (layout == ListLayout.TILES) Icon(Icons.Default.ViewAgenda, "Als Karten anzeigen")
                        else Icon(Icons.Default.GridView, "Als Kacheln anzeigen")
                    }
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        Icon(if (searching) Icons.Default.Close else Icons.Default.Search, "Suchen")
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Sortieren") }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortMode.entries.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.label, fontWeight = if (m == sort) FontWeight.Bold else null) },
                                    onClick = { sort = m; sortMenu = false },
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { moreMenu = true }) { Icon(Icons.Default.MoreVert, "Mehr") }
                        DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Einstellungen") },
                                leadingIcon = { Icon(Icons.Default.Settings, null) },
                                onClick = { moreMenu = false; onOpenSettings() },
                            )
                            DropdownMenuItem(
                                text = { Text("Marken & Farben") },
                                leadingIcon = { Icon(Icons.Default.Palette, null) },
                                onClick = { moreMenu = false; onOpenBrands() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (archivedCount > 0) "Archiv ($archivedCount)" else "Archiv") },
                                leadingIcon = { Icon(Icons.Default.Archive, null) },
                                onClick = { moreMenu = false; onOpenArchive() },
                            )
                            DropdownMenuItem(
                                text = { Text("Filament-Datenbank") },
                                leadingIcon = { Icon(Icons.Default.Storage, null) },
                                onClick = { moreMenu = false; onOpenDb() },
                            )
                            DropdownMenuItem(
                                text = { Text("Über die App") },
                                leadingIcon = { Icon(Icons.Default.Info, null) },
                                onClick = { moreMenu = false; onOpenAbout() },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onAdd, icon = { Icon(Icons.Default.Add, null) }, text = { Text("Neue Rolle") })
        },
    ) { pad ->
        if (spools.isEmpty() && update == null) {
            EmptyState(Modifier.padding(pad), archivedCount, onOpenArchive)
            return@Scaffold
        }
        val tiles = layout == ListLayout.TILES
        LazyVerticalGrid(
            columns = if (tiles) GridCells.Adaptive(104.dp) else GridCells.Fixed(1),
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
            if (update != null) item(span = full) { UpdateBanner(update, onDownloadUpdate, onDismissUpdate) }
            item(span = full) { SummaryCard(spools) }
            if (brandStats.size > 1) item(span = full) {
                BrandStrip(brandStats, brandFilter, onSelect = { brandFilter = if (brandFilter == it) null else it }, onShowAll = onOpenBrands)
            }
            item(span = full) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ListGrouping.entries.forEachIndexed { i, g ->
                        SegmentedButton(
                            selected = grouping == g,
                            onClick = { onGroupingChange(g) },
                            shape = SegmentedButtonDefaults.itemShape(i, ListGrouping.entries.size),
                            icon = {},
                            label = {
                                Text(g.label, maxLines = 1, fontWeight = if (grouping == g) FontWeight.Bold else null)
                            },
                        )
                    }
                }
            }
            if (materials.size > 1) item(span = full) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("Alle") }) }
                    items(materials) { m ->
                        FilterChip(selected = filter == m, onClick = { filter = if (filter == m) null else m }, label = { Text(m) })
                    }
                }
            }
            sections.forEach { (head, groups) ->
                if (head != null) item(span = full, key = "h:${head.title}") { SectionHeader(head) }
                items(groups, key = { g -> if (g.size == 1) "s${g[0].id}" else "g${g[0].groupKey}" }) { g ->
                    if (tiles) {
                        SpoolTile(g, onClick = { if (g.size == 1) onOpen(g[0].id) else groupDialog = g[0].groupKey })
                    } else if (g.size == 1) {
                        SpoolCard(g[0], onClick = { onOpen(g[0].id) }, onQuickUse = { usageFor = g[0] })
                    } else {
                        val key = g[0].groupKey
                        GroupCard(
                            g,
                            expanded = key in expanded,
                            onToggle = { expanded = if (key in expanded) expanded - key else expanded + key },
                            onOpen = onOpen,
                            onQuickUse = { usageFor = it },
                        )
                    }
                }
            }
            if (shown.isEmpty()) item(span = full) {
                Text("Keine passenden Rollen.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    // Kachel-Ansicht: zusammengefasste Rollen in einem Fenster aufklappen
    groupDialog?.let { key ->
        val g = shown.firstOrNull { it.size > 1 && it[0].groupKey == key }
        if (g == null) groupDialog = null else Dialog(onDismissRequest = { groupDialog = null }) {
            GroupCard(
                g, expanded = true, onToggle = { groupDialog = null },
                onOpen = { groupDialog = null; onOpen(it) },
                onQuickUse = { groupDialog = null; usageFor = it },
            )
        }
    }

    usageFor?.let { s ->
        UsageDialog(s, onDismiss = { usageFor = null }, onConfirm = { g, note -> onAddUsage(s.id, g, note); usageFor = null })
    }
}

@Composable
private fun EmptyState(modifier: Modifier, archivedCount: Int = 0, onOpenArchive: () -> Unit = {}) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SpoolGraphic(Color(0xFFFF7043), 1f, Modifier.size(96.dp))
        Spacer(Modifier.height(20.dp))
        Text("Noch keine Rollen", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Tippe auf „Neue Rolle“, um dein erstes Filament anzulegen.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (archivedCount > 0) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onOpenArchive) { Text("Archiv öffnen ($archivedCount)") }
        }
    }
}

@Composable
private fun SummaryCard(spools: List<Spool>) {
    val total = spools.sumOf { it.remaining }
    val low = spools.count { it.fraction < LOW_THRESHOLD }
    val value = spools.mapNotNull { it.remainingValue }.sum()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("Rollen", spools.size.toString(), Modifier.weight(1f))
            Stat("Filament übrig", fmtGrams(total), Modifier.weight(1.3f))
            if (value > 0) Stat("Restwert", fmtMoney(value), Modifier.weight(1.2f))
            else Stat("Fast leer", low.toString(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

const val LOW_THRESHOLD = 0.15f

@Composable
fun levelColor(fraction: Float): Color = when {
    fraction < LOW_THRESHOLD -> Color(0xFFE53935)
    fraction < 0.35f -> Color(0xFFFB8C00)
    else -> Color(0xFF43A047)
}

@Composable
private fun SpoolCard(s: Spool, onClick: () -> Unit, onQuickUse: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SpoolGraphic(Color(s.colorArgb), s.fraction, Modifier.size(52.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${s.material} · ${fmt(s.diameter, 2)} mm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { s.fraction },
                    color = levelColor(s.fraction),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    drawStopIndicator = {},
                )
                Spacer(Modifier.height(4.dp))
                Row {
                    Text(fmtGrams(s.remaining), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "  von ${fmtGrams(s.netWeight)} · ${fmt(s.fraction * 100.0)} % · ≈ ${fmt(s.remainingMeters)} m",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onQuickUse) {
                Icon(Icons.Default.RemoveCircleOutline, "Verbrauch eintragen", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** Kleine Kachel: Farbfläche mit Material, Füllstand, Farbname und Restmenge. */
@Composable
internal fun SpoolTile(g: List<Spool>, onClick: () -> Unit) {
    val s = g[0]
    val frac = groupFraction(g)
    val color = Color(s.colorArgb)
    val onColor = if (color.luminance() > 0.5f) Color.Black else Color.White
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(64.dp).background(color)) {
            Text(
                s.material, color = onColor,
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            )
            if (g.size > 1) Text(
                "${g.size}×", color = onColor,
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    .clip(RoundedCornerShape(8.dp)).background(onColor.copy(alpha = 0.18f))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
        LinearProgressIndicator(
            progress = { frac },
            color = levelColor(frac),
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.fillMaxWidth().height(5.dp),
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                s.colorName.ifBlank { s.brand.ifBlank { s.material } },
                style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                s.brand.ifBlank { "–" },
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                fmtGrams(g.sumOf { it.remaining }),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                color = if (frac < LOW_THRESHOLD) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** Waagrechte Leiste mit einer kleinen Karte je Marke; Antippen filtert die Übersicht. */
@Composable
private fun BrandStrip(stats: List<StatGroup>, selected: String?, onSelect: (String) -> Unit, onShowAll: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Marken", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onShowAll, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Alle anzeigen ›") }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(stats, key = { it.title }) { g ->
                val sel = g.title == selected
                Card(
                    Modifier.width(132.dp).clickable { onSelect(g.title) },
                    colors = if (sel) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    else CardDefaults.cardColors(),
                    border = if (sel) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(g.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${rollsText(g.rolls)} · ${colorsText(g.colors.size)}", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        ColorBar(g, 10)
                    }
                }
            }
        }
    }
}

/** Überschrift eines Abschnitts (Marke oder Material) mit Kennzahlen und Farbbalken. */
@Composable
private fun SectionHeader(g: StatGroup) {
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 12.dp))
            Text("${rollsText(g.rolls)} · ${colorsText(g.colors.size)} · ${fmtGrams(g.remaining)}",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        ColorBar(g, 8)
    }
}

/** Farbbalken: jede Farbe so breit wie ihr Anteil an den Rollen. */
@Composable
private fun ColorBar(g: StatGroup, height: Int) {
    val shape = RoundedCornerShape((height / 2).dp)
    Row(Modifier.fillMaxWidth().height(height.dp).clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)) {
        g.colors.forEach { c -> Box(Modifier.weight(c.rolls.toFloat()).fillMaxHeight().background(Color(c.argb))) }
    }
}

/** Stilisierte Spule: Ring in Filamentfarbe, dessen Dicke die Restmenge zeigt. */
@Composable
fun SpoolGraphic(color: Color, fraction: Float, modifier: Modifier = Modifier) {
    val rim = MaterialTheme.colorScheme.outlineVariant
    androidx.compose.foundation.Canvas(modifier) {
        val r = size.minDimension / 2
        val hub = r * 0.32f
        drawCircle(rim, r)
        drawCircle(Color.White.copy(alpha = 0.15f), r * 0.92f)
        // Immer ganz in der Filamentfarbe – den Füllstand zeigt der Balken daneben
        val filR = r * 0.9f
        drawCircle(color, filR)
        drawCircle(Color.Black.copy(alpha = 0.18f), filR, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f))
        drawCircle(rim, hub)
        drawCircle(Color.Black.copy(alpha = 0.25f), hub * 0.45f)
    }
}

@Composable
fun ColorDot(color: Color, size: Int = 28, selected: Boolean = false, onClick: (() -> Unit)? = null) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                if (selected) 3.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                CircleShape,
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    )
}

val cardShape = RoundedCornerShape(16.dp)

@Composable
fun DbInfoDialog(
    db: FilamentDb?,
    profiles: ProfileSet?,
    state: UpdateState,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filament-Datenbank") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (db != null) {
                    Text("${db.manufacturers.size} Hersteller · ${fmt(db.colorCount.toDouble())} Farben", fontWeight = FontWeight.Medium)
                    Text(
                        "Stand: ${germanDate(db.date)} (" + (if (db.downloaded) "aus dem Internet geladen" else "mit der App geliefert") + ")",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else Text("Wird geladen…")
                if (profiles != null) {
                    HorizontalDivider()
                    Text("Druckprofile: ${profiles.printer}", fontWeight = FontWeight.Medium)
                    Text(
                        "${profiles.profiles.size} Profile aus Bambu Studio und OrcaSlicer, Stand ${germanDate(profiles.generated)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                HorizontalDivider()
                Text(
                    "Quelle: SpoolmanDB (Community-Datenbank, MIT-Lizenz). Druckprofile: Bambu Studio / OrcaSlicer (AGPL-3.0).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when (state) {
                    UpdateState.Running -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Lade aktuelle Datenbank…")
                    }
                    is UpdateState.Done -> Text(state.message, color = Color(0xFF43A047))
                    is UpdateState.Failed -> Text(state.message, color = MaterialTheme.colorScheme.error)
                    UpdateState.Idle -> {}
                }
            }
        },
        confirmButton = {
            TextButton(enabled = state != UpdateState.Running, onClick = onUpdate) { Text("Jetzt aktualisieren") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Schließen") } },
    )
}

private fun germanDate(iso: String): String =
    runCatching { java.time.LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")) }.getOrDefault(iso)

fun groupFraction(g: List<Spool>): Float {
    val net = g.sumOf { it.netWeight }
    return if (net <= 0) 0f else (g.sumOf { it.remaining } / net).toFloat().coerceIn(0f, 1f)
}

private val shortDate = java.text.SimpleDateFormat("dd.MM.yy", java.util.Locale.GERMANY)

/** Mehrere gleiche Rollen als eine Karte; aufgeklappt mit jeder einzelnen Rolle. */
@Composable
internal fun GroupCard(
    g: List<Spool>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpen: (Long) -> Unit,
    onQuickUse: (Spool) -> Unit,
) {
    val first = g[0]
    val frac = groupFraction(g)
    val remaining = g.sumOf { it.remaining }
    val net = g.sumOf { it.netWeight }
    Card(Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggle)
                    .padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    SpoolGraphic(Color(first.colorArgb), frac, Modifier.size(52.dp))
                    Badge(Modifier.align(Alignment.TopEnd)) { Text("${g.size}×") }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(first.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${first.material} · ${fmt(first.diameter, 2)} mm · ${g.size} Rollen",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { frac },
                        color = levelColor(frac),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        drawStopIndicator = {},
                    )
                    Spacer(Modifier.height(4.dp))
                    Row {
                        Text(fmtGrams(remaining), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "  gesamt von ${fmtGrams(net)} · ≈ ${fmt(g.sumOf { it.remainingMeters })} m",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    if (expanded) "Zuklappen" else "Einzelne Rollen anzeigen",
                    modifier = Modifier.padding(12.dp),
                )
            }
            if (expanded) {
                HorizontalDivider()
                g.forEachIndexed { i, s ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(s.id) }.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SpoolGraphic(Color(s.colorArgb), s.fraction, Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text("Rolle ${i + 1}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "  " + when {
                                        s.used <= 0 -> "voll"
                                        else -> "angebrochen"
                                    } + " · seit ${shortDate.format(java.util.Date(s.created))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { s.fraction },
                                color = levelColor(s.fraction),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                drawStopIndicator = {},
                            )
                            Text(
                                "${fmtGrams(s.remaining)} · ${fmt(s.fraction * 100.0)} %",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        IconButton(onClick = { onQuickUse(s) }) {
                            Icon(Icons.Default.RemoveCircleOutline, "Verbrauch eintragen", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun UpdateBanner(update: UpdateInfo, onDownload: () -> Unit, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 8.dp, bottom = 6.dp)) {
            Text("Neue Version ${update.version} verfügbar", style = MaterialTheme.typography.titleMedium)
            Text(
                "Lade die APK herunter und öffne sie, um die App zu aktualisieren. Deine Daten bleiben erhalten.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Später") }
                TextButton(onClick = onDownload) { Text("Herunterladen") }
            }
        }
    }
}
