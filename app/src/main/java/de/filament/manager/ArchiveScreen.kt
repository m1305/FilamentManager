package de.filament.manager

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Archivierte (aufgebrauchte) Rollen: ansehen, zurückholen oder nachkaufen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(
    spools: List<Spool>,
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
    onRebuy: (Long) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Archiv") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
            )
        },
    ) { pad ->
        if (spools.isEmpty()) {
            Column(
                Modifier.padding(pad).fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Default.Archive, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text("Das Archiv ist leer", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Leere Rollen landen hier, statt gelöscht zu werden. Ihr Verlauf bleibt erhalten, " +
                        "und du kannst sie mit einem Tipp nachkaufen.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Text(
                    "${spools.size} Rollen · insgesamt ${fmtGrams(spools.sumOf { it.used })} verdruckt",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            items(spools.sortedByDescending { s -> s.usages.maxOfOrNull { it.timestamp } ?: s.created }, key = { it.id }) { s ->
                ListItem(
                    leadingContent = { SpoolGraphic(Color(s.colorArgb), s.fraction, Modifier.size(40.dp)) },
                    headlineContent = { Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        Text(
                            "${s.material} · ${fmtGrams(s.netWeight)}" +
                                (if (s.remaining > 0) " · Rest ${fmtGrams(s.remaining)}" else " · leer")
                        )
                    },
                    trailingContent = { TextButton(onClick = { onRebuy(s.id) }) { Text("Nachkaufen") } },
                    modifier = Modifier.clickable { onOpen(s.id) },
                )
            }
        }
    }
}
