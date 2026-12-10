package de.filament.manager

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.IOException
import java.util.zip.ZipInputStream

// ---------------------------------------------------------------------------
// Filament-Datenbank (SpoolmanDB, MIT-Lizenz)
// ---------------------------------------------------------------------------

const val DB_ZIP_URL = "https://github.com/Donkie/SpoolmanDB/archive/refs/heads/main.zip"

data class DbWeight(val weight: Double, val spoolWeight: Double?)
data class DbColor(val name: String, val hex: String?)

data class DbLine(
    val manufacturer: String,
    val template: String,
    val material: String,
    val density: Double,
    val weights: List<DbWeight>,
    val diameters: List<Double>,
    val colors: List<DbColor>,
    val extruderTemp: Int?,
    val extruderRange: List<Int>?,
    val bedTemp: Int?,
    val bedRange: List<Int>?,
) {
    /** Name der Produktlinie ohne Farbe, z. B. "Matte" oder "PolyTerra" */
    val lineName: String
        get() = template.replace("{color_name}", "").replace("™", "").replace("®", "")
            .replace(Regex("\\s+"), " ").trim()

    val label: String get() = listOf(lineName, material).filter { it.isNotBlank() }.joinToString(" · ")

    fun colorTitle(c: DbColor) = template.replace("{color_name}", c.name).replace("™", "").replace("®", "").trim()

    val tempText: String?
        get() {
            val e = extruderTemp?.let { "$it °C" } ?: extruderRange?.let { "${it[0]}–${it[1]} °C" }
            val b = bedTemp?.let { "$it °C" } ?: bedRange?.let { "${it[0]}–${it[1]} °C" }
            return listOfNotNull(e?.let { "Düse $it" }, b?.let { "Bett $it" }).joinToString(" · ").ifBlank { null }
        }
}

data class DbManufacturer(val name: String, val lines: List<DbLine>) {
    val colorCount: Int get() = lines.sumOf { it.colors.size }
}

data class FilamentDb(val date: String, val downloaded: Boolean, val manufacturers: List<DbManufacturer>) {
    val colorCount: Int get() = manufacturers.sumOf { it.colorCount }
}

fun hexToArgb(hex: String?): Long? {
    val h = hex?.trim()?.removePrefix("#") ?: return null
    if (h.length != 6) return null
    return h.toLongOrNull(16)?.let { 0xFF000000 or it }
}

private fun JSONArray?.doubles(): List<Double> =
    if (this == null) emptyList() else (0 until length()).map { getDouble(it) }

private fun JSONArray?.ints(): List<Int>? =
    if (this == null || length() < 2) null else (0 until length()).map { getInt(it) }

private fun parseManufacturer(m: JSONObject): DbManufacturer {
    val name = m.getString("manufacturer")
    val arr = m.getJSONArray("filaments")
    val lines = (0 until arr.length()).mapNotNull { i ->
        val f = arr.getJSONObject(i)
        try {
            val weights = f.optJSONArray("weights")?.let { w ->
                (0 until w.length()).map {
                    val o = w.getJSONObject(it)
                    DbWeight(o.getDouble("weight"), if (o.has("spool_weight") && !o.isNull("spool_weight")) o.getDouble("spool_weight") else null)
                }
            } ?: emptyList()
            val colors = f.optJSONArray("colors")?.let { c ->
                (0 until c.length()).map {
                    val o = c.getJSONObject(it)
                    val hex = o.optString("hex").ifBlank { o.optJSONArray("hexes")?.optString(0) }
                    DbColor(o.getString("name"), hex)
                }
            } ?: emptyList()
            DbLine(
                manufacturer = name,
                template = f.optString("name", "{color_name}"),
                material = f.optString("material", "PLA"),
                density = f.optDouble("density", 1.24),
                weights = weights,
                diameters = f.optJSONArray("diameters").doubles(),
                colors = colors,
                extruderTemp = if (f.has("extruder_temp")) f.getInt("extruder_temp") else null,
                extruderRange = f.optJSONArray("extruder_temp_range").ints(),
                bedTemp = if (f.has("bed_temp")) f.getInt("bed_temp") else null,
                bedRange = f.optJSONArray("bed_temp_range").ints(),
            )
        } catch (e: Exception) {
            null // einzelne fehlerhafte Einträge überspringen
        }
    }
    return DbManufacturer(name, lines)
}

fun parseDb(json: String, downloaded: Boolean): FilamentDb {
    val root = JSONObject(json)
    val arr = root.getJSONArray("manufacturers")
    val list = (0 until arr.length()).map { parseManufacturer(arr.getJSONObject(it)) }
        .filter { it.lines.isNotEmpty() }
        .sortedBy { it.name.lowercase() }
    return FilamentDb(root.optString("generated"), downloaded, list)
}

/** Liest das ZIP-Archiv des SpoolmanDB-Repos und baut daraus das kompakte App-Format. */
fun zipToDbJson(input: InputStream, date: String): String {
    val pattern = Regex(".*/filaments/[^/]+\\.json$")
    val manufacturers = JSONArray()
    ZipInputStream(input).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            if (!entry.isDirectory && pattern.matches(entry.name)) {
                val text = zip.readBytes().toString(Charsets.UTF_8)
                try {
                    val o = JSONObject(text)
                    if (o.has("manufacturer") && o.has("filaments")) manufacturers.put(o)
                } catch (_: Exception) {
                }
            }
        }
    }
    if (manufacturers.length() < 10) throw IOException("Archiv enthält keine gültige Filament-Datenbank")
    return JSONObject().put("generated", date).put("manufacturers", manufacturers).toString()
}

// ---------------------------------------------------------------------------
// Druckprofile (Bambu Studio / OrcaSlicer, für Bambu Lab A1 0,4 mm)
// ---------------------------------------------------------------------------

data class PrintProfile(
    val name: String,
    val source: String,          // "bambu" oder "orca"
    val vendor: String,
    val type: String,
    val nozzle: Int?,
    val nozzleFirst: Int?,
    val nozzleLow: Int?,
    val nozzleHigh: Int?,
    val textured: Int?,
    val smooth: Int?,
    val cool: Int?,
    val eng: Int?,
    val supertack: Int?,
    val maxVol: Double?,
    val flow: Double?,
    val fanMin: Int?,
    val fanMax: Int?,
    val density: Double?,
) {
    val isGeneric get() = vendor.equals("Generic", true)
}

data class ProfileSet(val printer: String, val generated: String, val profiles: List<PrintProfile>) {
    private val byName = profiles.associateBy { it.name }
    fun get(name: String?) = name?.let { byName[it] }
}

fun parseProfiles(json: String): ProfileSet {
    val root = JSONObject(json)
    val arr = root.getJSONArray("profiles")
    fun JSONObject.int(k: String) = if (has(k)) getDouble(k).toInt() else null
    fun JSONObject.dbl(k: String) = if (has(k)) getDouble(k) else null
    val list = (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        PrintProfile(
            name = o.getString("name"), source = o.optString("source"), vendor = o.optString("vendor"),
            type = o.optString("type"), nozzle = o.int("nozzle"), nozzleFirst = o.int("nozzleFirst"),
            nozzleLow = o.int("nozzleLow"), nozzleHigh = o.int("nozzleHigh"), textured = o.int("textured"),
            smooth = o.int("smooth"), cool = o.int("cool"), eng = o.int("eng"), supertack = o.int("supertack"),
            maxVol = o.dbl("maxVol"), flow = o.dbl("flow"), fanMin = o.int("fanMin"), fanMax = o.int("fanMax"),
            density = o.dbl("density"),
        )
    }
    return ProfileSet(root.optString("printer"), root.optString("generated"), list)
}

private val FAMILIES = listOf(
    "PETG", "PCTG", "PET", "PLA", "ABS", "ASA", "TPU", "TPE", "PEEK", "PEKK", "PEI", "PPA", "PPS", "PP",
    "PA", "PC", "PVA", "PVB", "HIPS", "PE", "BVOH", "PHA", "EVA",
)

/** Materialfamilie inkl. Faserzusatz, z. B. "TPU-95A" -> "TPU", "PA6-CF20" -> "PA-CF", "PLA+" -> "PLA" */
fun materialFamily(material: String): String {
    val u = material.uppercase().replace(" ", "")
    val fiber = when {
        "CF" in u -> "-CF"
        "GF" in u -> "-GF"
        else -> ""
    }
    val base = FAMILIES.firstOrNull { u.startsWith(it) } ?: if ("WOOD" in u) "PLA" else u
    return base + fiber
}

private fun normVendor(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")

private val SYNONYMS = mapOf("metallic" to "metal", "luminous" to "glow", "transparent" to "translucent")

private fun tokens(s: String): Set<String> {
    val raw = s.lowercase().replace("™", "").replace("®", "")
        .split(Regex("[^a-z0-9+]+")).filter { it.isNotBlank() }
    val out = mutableSetOf<String>()
    raw.forEach { r ->
        // "epla" (eSUN-Schreibweise) wie "pla" behandeln
        val t = if (r.startsWith("e") && r.drop(1) in setOf("pla", "petg", "abs")) r.drop(1) else r
        out += SYNONYMS[t] ?: t
        // "pla+wood" -> zusätzlich "pla", "wood"; "silk+" bleibt als eigenes Merkmal erhalten
        if ('+' in t.trimEnd('+')) t.split('+').filter { it.isNotBlank() }.forEach { out += SYNONYMS[it] ?: it }
    }
    return out
}

private val NEUTRAL = setOf("basic", "standard", "classic")

fun vendorMatches(brand: String, p: PrintProfile): Boolean {
    val vb = normVendor(brand)
    val v = normVendor(p.vendor)
    return vb.length >= 2 && v.isNotEmpty() && !p.isGeneric && (v == vb || v.startsWith(vb) || vb.startsWith(v))
}

/**
 * Sucht das passendste Druckprofil:
 * 1. Profil des Herstellers mit passendem Material (und passender Linie, z. B. "Matte")
 * 2. sonst generisches Profil ("Generic PLA Silk" usw.) – auch wenn es die Linie besser trifft
 * 3. sonst ein Profil anderer Hersteller für dasselbe Material (z. B. ASA-CF)
 * 4. sonst generisches Profil des Grundmaterials (PETG-GF -> Generic PETG)
 */
fun matchProfile(profiles: List<PrintProfile>, brand: String, line: String, material: String): PrintProfile? {
    val fam = materialFamily(material)
    val famBase = fam.substringBefore('-')
    val sameMaterial = profiles.filter { materialFamily(it.type) == fam }

    val lineTokens = tokens("$line $material") - famBase.lowercase() - NEUTRAL
    val want = lineTokens + famBase.lowercase()
    fun pTokens(p: PrintProfile) = tokens(p.name) - tokens(p.vendor) - setOf("bambu", "generic")
    fun lineHits(p: PrintProfile) = (pTokens(p) intersect lineTokens).size
    fun score(p: PrintProfile): Int {
        val pt = pTokens(p)
        return (pt intersect want).size * 2 - (pt - want - NEUTRAL).size
    }
    val order = compareBy<PrintProfile>({ score(it) }, { if (it.source == "bambu") 1 else 0 }, { -it.name.length })
    fun best(list: List<PrintProfile>) = list.maxWithOrNull(order)

    val vendorBest = best(sameMaterial.filter { vendorMatches(brand, it) })
    val genericBest = best(sameMaterial.filter { it.isGeneric })
    if (vendorBest != null) {
        return if (genericBest != null && lineHits(genericBest) > lineHits(vendorBest)) genericBest else vendorBest
    }
    genericBest?.let { return it }
    best(sameMaterial)?.let { return it }
    if (famBase != fam) return best(profiles.filter { it.isGeneric && materialFamily(it.type) == famBase })
    return null
}
fun Spool.effectiveProfile(set: ProfileSet?): Pair<PrintProfile?, Boolean> {
    if (set == null) return null to false
    set.get(profile)?.let { return it to true }
    return matchProfile(set.profiles, brand, line, material) to false
}
