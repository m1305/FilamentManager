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

    init {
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
            save(spools.map { if (it.id == spool.id) spool.copy(usages = it.usages, created = it.created) else it })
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
