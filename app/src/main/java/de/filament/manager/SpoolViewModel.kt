package de.filament.manager

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Running : UpdateState
    data class Done(val message: String) : UpdateState
    data class Failed(val message: String) : UpdateState
}

class SpoolViewModel(app: Application) : AndroidViewModel(app) {
    private val file = File(app.filesDir, "spools.json")

    var spools by mutableStateOf(load())
        private set

    var db by mutableStateOf<FilamentDb?>(null)
        private set
    var profiles by mutableStateOf<ProfileSet?>(null)
        private set
    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    private val dbFile = File(app.filesDir, "spoolmandb.json")

    var settings by mutableStateOf(AppSettings.load(app))
        private set

    fun updateSettings(s: AppSettings) {
        settings = s
        AppSettings.save(getApplication(), s)
    }

    /** Installierte Version, z. B. "1.4" */
    val appVersion: String = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "?"

    /** Gefundenes, neueres Release (null = keins oder ausgeblendet) */
    var update by mutableStateOf<UpdateInfo?>(null)
        private set
    var updateCheck by mutableStateOf<UpdateCheckState>(UpdateCheckState.Idle)
        private set

    fun checkForUpdate(manual: Boolean) {
        if (updateCheck == UpdateCheckState.Running) return
        updateCheck = UpdateCheckState.Running
        viewModelScope.launch(Dispatchers.IO) {
            val r = runCatching { fetchLatestRelease() }
            withContext(Dispatchers.Main) {
                r.onSuccess { info ->
                    val newer = isNewerVersion(info.version, appVersion)
                    update = if (newer) info else null
                    updateCheck = UpdateCheckState.Result(
                        if (newer) "Version ${info.version} ist verfügbar." else "Du hast die neueste Version ($appVersion)."
                    )
                }.onFailure {
                    // Automatische Prüfung schlägt still fehl (z. B. offline); nur bei manueller Prüfung melden
                    updateCheck = if (manual) UpdateCheckState.Result("Prüfung fehlgeschlagen: ${it.message ?: "keine Verbindung"}")
                    else UpdateCheckState.Idle
                }
            }
        }
    }

    fun dismissUpdate() { update = null }

    init {
        if (settings.checkUpdates) checkForUpdate(manual = false)
        viewModelScope.launch(Dispatchers.IO) {
            val p = runCatching { parseProfiles(app.assets.open("profiles_a1.json").bufferedReader().readText()) }.getOrNull()
            val d = loadDb()
            withContext(Dispatchers.Main) { profiles = p; db = d }
        }
    }

    private fun loadDb(): FilamentDb? {
        if (dbFile.exists()) runCatching { return parseDb(dbFile.readText(), downloaded = true) }
        return runCatching {
            parseDb(getApplication<Application>().assets.open("spoolmandb.json").bufferedReader().readText(), downloaded = false)
        }.getOrNull()
    }

    /** Lädt die aktuelle SpoolmanDB von GitHub und speichert sie lokal. */
    fun updateDb() {
        if (updateState == UpdateState.Running) return
        updateState = UpdateState.Running
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val conn = URL(DB_ZIP_URL).openConnection() as HttpURLConnection
                conn.connectTimeout = 15_000
                conn.readTimeout = 60_000
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("User-Agent", "FilamentApp")
                try {
                    if (conn.responseCode != 200) error("Server antwortet mit Fehler ${conn.responseCode}")
                    val json = conn.inputStream.use { zipToDbJson(it, LocalDate.now().toString()) }
                    val parsed = parseDb(json, downloaded = true)
                    val tmp = File(dbFile.parentFile, "spoolmandb.json.tmp")
                    tmp.writeText(json)
                    tmp.renameTo(dbFile)
                    parsed
                } finally {
                    conn.disconnect()
                }
            }
            withContext(Dispatchers.Main) {
                result.onSuccess {
                    db = it
                    updateState = UpdateState.Done("Aktualisiert: ${it.manufacturers.size} Hersteller, ${fmt(it.colorCount.toDouble())} Farben")
                }.onFailure {
                    updateState = UpdateState.Failed("Aktualisierung fehlgeschlagen: ${it.message ?: it.javaClass.simpleName}")
                }
            }
        }
    }

    fun resetUpdateState() { updateState = UpdateState.Idle }

    fun setArchived(spoolId: Long, archived: Boolean) {
        save(spools.map { if (it.id == spoolId) it.copy(archived = archived) else it })
    }

    // ---- Datensicherung ----

    fun exportJson(): String = backupJson(spools, settings)

    /** Liest eine Sicherung; wirft eine Exception, wenn die Datei keine gültige Sicherung ist. */
    fun parseBackup(text: String): Backup = parseBackupText(text)

    /** replace = alles ersetzen (inkl. Einstellungen); sonst nur Rollen hinzufügen, die noch nicht existieren. */
    fun applyBackup(b: Backup, replace: Boolean): Int {
        return if (replace) {
            save(b.spools)
            b.settings?.let { updateSettings(it) }
            b.spools.size
        } else {
            val ids = spools.map { it.id }.toSet()
            val added = b.spools.filter { it.id !in ids }
            save(spools + added)
            added.size
        }
    }

    fun setProfile(spoolId: Long, profile: String?) {
        save(spools.map { if (it.id == spoolId) it.copy(profile = profile) else it })
    }

    private fun load(): List<Spool> = try {
        if (!file.exists()) emptyList() else {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { Spool.fromJson(arr.getJSONObject(it)) }
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun save(list: List<Spool>) {
        spools = list
        val arr = JSONArray().apply { list.forEach { put(it.toJson()) } }
        val tmp = File(file.parentFile, "spools.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }

    private fun newId() = System.currentTimeMillis() * 1000 + (0..999).random()

    fun get(id: Long) = spools.firstOrNull { it.id == id }

    /** Speichert neue oder geänderte Rolle. startRemaining: optionaler Anfangsbestand bei bereits angebrochenen Rollen. */
    fun upsert(spool: Spool, startRemaining: Double? = null): Long {
        val existing = get(spool.id)
        return if (existing == null) {
            val id = newId()
            val usages = if (startRemaining != null && startRemaining < spool.netWeight) {
                listOf(Usage(newId(), spool.netWeight - startRemaining, "Bereits verbraucht (Startbestand)", System.currentTimeMillis()))
            } else emptyList()
            save(spools + spool.copy(id = id, created = System.currentTimeMillis(), usages = usages))
            id
        } else {
            save(spools.map { if (it.id == spool.id) spool.copy(usages = it.usages, created = it.created, archived = it.archived) else it })
            spool.id
        }
    }

    fun delete(id: Long) = save(spools.filterNot { it.id == id })

    fun addUsage(spoolId: Long, grams: Double, note: String) {
        if (grams == 0.0) return
        save(spools.map {
            if (it.id == spoolId) it.copy(usages = it.usages + Usage(newId(), grams, note.trim(), System.currentTimeMillis())) else it
        })
    }

    fun deleteUsage(spoolId: Long, usageId: Long) {
        save(spools.map { s -> if (s.id == spoolId) s.copy(usages = s.usages.filterNot { it.id == usageId }) else s })
    }
}

fun backupJson(spools: List<Spool>, settings: AppSettings): String = JSONObject()
    .put("format", "filament-backup")
    .put("version", 1)
    .put("exported", java.time.LocalDateTime.now().toString())
    .put("spools", JSONArray().apply { spools.forEach { put(it.toJson()) } })
    .put("settings", JSONObject(settings.toJson()))
    .toString(2)

data class Backup(val spools: List<Spool>, val settings: AppSettings?, val exported: String?)

fun parseBackupText(text: String): Backup {
    val t = text.trim()
    // Auch die reine Rollenliste (spools.json) wird akzeptiert
    if (t.startsWith("[")) {
        val arr = JSONArray(t)
        return Backup((0 until arr.length()).map { Spool.fromJson(arr.getJSONObject(it)) }, null, null)
    }
    val o = JSONObject(t)
    require(o.optString("format") == "filament-backup") { "Keine Filament-Sicherung" }
    val arr = o.getJSONArray("spools")
    return Backup(
        spools = (0 until arr.length()).map { Spool.fromJson(arr.getJSONObject(it)) },
        settings = o.optJSONObject("settings")?.let { AppSettings.fromJson(it.toString()) },
        exported = o.optString("exported").ifBlank { null },
    )
}
