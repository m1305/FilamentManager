package de.filament.manager

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** GitHub-Repository, aus dem die App ihre Updates bezieht (muss öffentlich sein). */
const val UPDATE_REPO = "m1305/FilamentManager"

data class UpdateInfo(val version: String, val apkUrl: String?, val pageUrl: String)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Running : UpdateCheckState
    data class Result(val message: String) : UpdateCheckState
}

/** Vergleicht Versionsnummern wie "1.10" und "1.9.2" zahlenweise. true, wenn remote neuer ist. */
fun isNewerVersion(remote: String, local: String): Boolean {
    fun parts(v: String) = v.trim().removePrefix("v").split('.', '-', ' ').map { it.toIntOrNull() ?: 0 }
    val r = parts(remote)
    val l = parts(local)
    for (i in 0 until maxOf(r.size, l.size)) {
        val a = r.getOrElse(i) { 0 }
        val b = l.getOrElse(i) { 0 }
        if (a != b) return a > b
    }
    return false
}

/** Liest die Antwort von GitHubs "releases/latest". */
fun parseLatestRelease(json: String): UpdateInfo {
    val o = JSONObject(json)
    val tag = o.getString("tag_name")
    val assets = o.optJSONArray("assets")
    val apk = assets?.let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".apk", true) }
            ?.optString("browser_download_url")
    }
    return UpdateInfo(tag.removePrefix("v"), apk, o.optString("html_url"))
}

/** Fragt GitHub nach dem neuesten Release. Blockierend – nur im Hintergrund aufrufen. */
fun fetchLatestRelease(): UpdateInfo {
    val conn = URL("https://api.github.com/repos/$UPDATE_REPO/releases/latest").openConnection() as HttpURLConnection
    conn.connectTimeout = 10_000
    conn.readTimeout = 15_000
    conn.setRequestProperty("Accept", "application/vnd.github+json")
    conn.setRequestProperty("User-Agent", "FilamentApp")
    try {
        when (conn.responseCode) {
            200 -> return parseLatestRelease(conn.inputStream.bufferedReader().readText())
            404 -> error("Kein Release gefunden (ist das Repository öffentlich?)")
            403, 429 -> error("GitHub-Abfragelimit erreicht, bitte später erneut versuchen")
            else -> error("GitHub antwortet mit Fehler ${conn.responseCode}")
        }
    } finally {
        conn.disconnect()
    }
}
