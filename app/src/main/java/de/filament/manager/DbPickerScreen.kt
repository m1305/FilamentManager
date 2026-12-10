package de.filament.manager

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Ein konkreter Eintrag zum Übernehmen: Linie + Farbe (+ Gewicht). */
data class DbPick(val line: DbLine, val color: DbColor, val weight: DbWeight?)

private data class ColorHit(val line: DbLine, val color: DbColor, val title: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DbPickerScreen(
    db: FilamentDb?,
    filter: AppSettings? = null,
    onCancel: () -> Unit,
    onPick: (DbPick) -> Unit,
    initialManufacturer: String? = null,
) {
    // Datenbank auf die in den Einstellungen gewählten Materialien/Durchmesser einschränken
    val db = remember(db, filter) {
        if (db == null || filter == null) db else db.copy(
            manufacturers = db.manufacturers.mapNotNull { m ->
                val lines = m.lines.filter { filter.allowsLine(it) }
                if (lines.isEmpty()) null else m.copy(lines = lines)
            }
        )
    }
    var manufacturer by rememberSaveable { mutableStateOf(initialManufacturer) }
    var query by rememberSaveable { mutableStateOf("") }
    var weightChoice by remember { mutableStateOf<ColorHit?>(null) }

    BackHandler { if (manufacturer != null) { manufacturer = null; query = "" } else onCancel() }

    fun choose(hit: ColorHit) {
        if (hit.line.weights.size > 1) weightChoice = hit
        else onPick(DbPick(hit.line, hit.color, hit.line.weights.firstOrNull()))
    }

    val m = db?.manufacturers?.firstOrNull { it.name == manufacturer }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(m?.name ?: "Hersteller wählen")
                        Text(
                            if (m != null) "${m.lines.size} Produktlinien · ${m.colorCount} Farben"
                            else db?.let { "${it.manufacturers.size} Hersteller · ${fmt(it.colorCount.toDouble())} Farben" } ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (manufacturer != null) { manufacturer = null; query = "" } else onCancel() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück")
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text(if (m == null) "Hersteller oder Farbe suchen" else "Farbe oder Linie suchen (z. B. Matte)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (db == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Column
            }
            val q = query.trim().lowercase()
            if (m == null) ManufacturerList(db, q, onSelect = { manufacturer = it; query = "" }, onColor = ::choose)
            else ColorList(m, q, onColor = ::choose)
        }
    }

    weightChoice?.let { hit ->
        AlertDialog(
            onDismissRequest = { weightChoice = null },
            title = { Text("Rollengröße") },
            text = {
                Column {
                    hit.line.weights.forEach { w ->
                        ListItem(
                            headlineContent = { Text(fmtGrams(w.weight)) },
                            supportingContent = { w.spoolWeight?.let { Text("Leere Spule: ${fmtGrams(it)}") } },
                            modifier = Modifier.clickable { weightChoice = null; onPick(DbPick(hit.line, hit.color, w)) },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { weightChoice = null }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun ManufacturerList(db: FilamentDb, q: String, onSelect: (String) -> Unit, onColor: (ColorHit) -> Unit) {
    val makers = db.manufacturers.filter { q.isEmpty() || it.name.lowercase().contains(q) }
    // Bei längerer Eingabe zusätzlich direkt passende Farben über alle Hersteller anzeigen
    val hits = if (q.length < 3) emptyList() else {
        val words = q.split(" ").filter { it.isNotBlank() }
        db.manufacturers.asSequence().flatMap { mf ->
            mf.lines.asSequence().flatMap { l ->
                l.colors.asSequence().map { c -> ColorHit(l, c, l.colorTitle(c)) }
            }
        }.filter { h ->
            val hay = "${h.line.manufacturer} ${h.title} ${h.line.material}".lowercase()
            words.all { hay.contains(it) }
        }.take(60).toList()
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        items(makers, key = { "m_" + it.name }) { mf ->
            ListItem(
                headlineContent = { Text(mf.name, fontWeight = FontWeight.Medium) },
                supportingContent = { Text("${mf.lines.size} Produktlinien · ${mf.colorCount} Farben") },
                leadingContent = {
                    Box(
                        Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium),
                        contentAlignment = Alignment.Center,
                    ) { Text(mf.name.take(1).uppercase(), fontWeight = FontWeight.Bold) }
                },
                modifier = Modifier.clickable { onSelect(mf.name) },
            )
        }
        if (hits.isNotEmpty()) {
            item { SectionHeader("Passende Farben") }
            items(hits) { h -> ColorRow(h, showMaker = true, onClick = { onColor(h) }) }
        }
        if (makers.isEmpty() && hits.isEmpty()) item {
            Text(
                "Nichts gefunden. Du kannst die Rolle auch ohne Datenbank manuell anlegen.",
                Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ColorList(m: DbManufacturer, q: String, onColor: (ColorHit) -> Unit) {
    val words = q.split(" ").filter { it.isNotBlank() }
    val groups = m.lines.mapNotNull { l ->
        val hits = l.colors.map { ColorHit(l, it, l.colorTitle(it)) }.filter { h ->
            val hay = "${h.title} ${l.material} ${l.lineName}".lowercase()
            words.all { hay.contains(it) }
        }
        if (hits.isEmpty()) null else l to hits
    }.sortedWith(compareBy({ materialRank(it.first.material) }, { it.first.material }, { -it.first.colors.size }))
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        groups.forEach { (line, hits) ->
            item {
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) {
                    Text(line.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    val info = listOfNotNull(
                        line.weights.joinToString(" / ") { fmtGrams(it.weight) }.ifBlank { null },
                        line.tempText,
                    ).joinToString(" · ")
                    if (info.isNotBlank()) Text(info, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(hits) { h -> ColorRow(h, showMaker = false, onClick = { onColor(h) }) }
        }
        if (groups.isEmpty()) item {
            Text("Keine passende Farbe.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun ColorRow(h: ColorHit, showMaker: Boolean, onClick: () -> Unit) {
    ListItem(
        leadingContent = { ColorDot(Color(hexToArgb(h.color.hex) ?: 0xFF9E9E9E), size = 32) },
        headlineContent = { Text(h.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = if (showMaker) ({ Text("${h.line.manufacturer} · ${h.line.material}") }) else null,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Auswahl eines Druckprofils (oder "Automatisch"). */
@Composable
fun ProfilePickerDialog(
    set: ProfileSet,
    current: String?,
    autoProfile: PrintProfile?,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.85f),
        ) {
            Column(Modifier.padding(top = 20.dp)) {
                Text("Druckprofil wählen", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
                Text(set.printer, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    placeholder = { Text("z. B. PETG, eSUN, Matte") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
                val words = query.trim().lowercase().split(" ").filter { it.isNotBlank() }
                val list = set.profiles.filter { p ->
                    val hay = "${p.name} ${p.vendor} ${p.type}".lowercase()
                    words.all { hay.contains(it) }
                }
                LazyColumn(Modifier.weight(1f)) {
                    if (words.isEmpty()) item {
                        ListItem(
                            headlineContent = { Text("Automatisch (empfohlen)", fontWeight = if (current == null) FontWeight.Bold else null) },
                            supportingContent = { Text(autoProfile?.let { "Aktuell: ${it.name}" } ?: "Kein passendes Profil gefunden") },
                            modifier = Modifier.clickable { onPick(null) },
                        )
                        HorizontalDivider()
                    }
                    items(list, key = { it.name }) { p ->
                        ListItem(
                            headlineContent = { Text(p.name, fontWeight = if (p.name == current) FontWeight.Bold else null) },
                            supportingContent = {
                                Text(
                                    listOfNotNull(
                                        p.type,
                                        p.nozzle?.let { "$it °C" },
                                        p.textured?.takeIf { it > 0 }?.let { "Bett $it °C" },
                                        if (p.source == "bambu") "Bambu Studio" else "OrcaSlicer",
                                    ).joinToString(" · ")
                                )
                            },
                            modifier = Modifier.clickable { onPick(p.name) },
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Abbrechen") }
                }
            }
        }
    }
}

private val COMMON = listOf("PLA", "PETG", "ABS", "ASA", "TPU")
private fun materialRank(m: String) = COMMON.indexOf(materialFamily(m)).let { if (it < 0) COMMON.size else it }
