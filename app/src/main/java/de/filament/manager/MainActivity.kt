package de.filament.manager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FilamentTheme { App() } }
    }
}

private val Teal = Color(0xFF00695C)

@Composable
fun FilamentTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xFF4DB6AC), secondary = Color(0xFFFF8A65),
        primaryContainer = Color(0xFF004D40), onPrimaryContainer = Color(0xFFB2DFDB),
    ) else lightColorScheme(
        primary = Teal, secondary = Color(0xFFF4511E),
        primaryContainer = Color(0xFFB2DFDB), onPrimaryContainer = Color(0xFF00251F),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

/** Einfache Navigation: Liste -> Detail -> Bearbeiten */
@Composable
fun App(vm: SpoolViewModel = viewModel()) {
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }   // -1 = neue Rolle
    var editing by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var dbDialog by rememberSaveable { mutableStateOf(false) }

    if (dbDialog) DbInfoDialog(vm.db, vm.profiles, vm.updateState, vm::updateDb, onDismiss = { dbDialog = false; vm.resetUpdateState() })

    when {
        showSettings && !editing -> {
            BackHandler { showSettings = false }
            SettingsScreen(
                settings = vm.settings,
                onChange = vm::updateSettings,
                onBack = { showSettings = false },
                onOpenDb = { dbDialog = true },
                profiles = vm.profiles,
            )
        }
        editing -> {
            BackHandler { editing = false }
            EditSpoolScreen(
                spool = editId?.let { vm.get(it) },
                db = vm.db,
                profiles = vm.profiles,
                settings = vm.settings,
                onCancel = { editing = false },
                onSave = { spool, start ->
                    val id = vm.upsert(spool, start)
                    editing = false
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
                onEdit = { editId = detailId; editing = true },
                onDelete = { vm.delete(detailId!!); detailId = null },
                onAddUsage = { g, note -> vm.addUsage(detailId!!, g, note) },
                onDeleteUsage = { vm.deleteUsage(detailId!!, it) },
            )
        }
        else -> ListScreen(
            spools = vm.spools,
            onOpen = { detailId = it },
            onAdd = { editId = null; editing = true },
            onAddUsage = { id, g, note -> vm.addUsage(id, g, note) },
            onOpenSettings = { showSettings = true },
            onOpenDb = { dbDialog = true },
        )
    }
}
