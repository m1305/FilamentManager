package de.filament.manager

import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI

data class Usage(
    val id: Long,
    val grams: Double,
    val note: String,
    val timestamp: Long,
)

data class Spool(
    val id: Long,
    val brand: String,
    val material: String,
    val colorName: String,
    val colorArgb: Long,
    val diameter: Double,
    val netWeight: Double,
    val spoolWeight: Double,
    val price: Double?,
    val created: Long,
    val usages: List<Usage> = emptyList(),
    /** Produktlinie, z. B. "Matte" oder "PolyTerra" (für die Profilzuordnung) */
    val line: String = "",
    /** Dichte aus der Datenbank; null = Standardwert des Materials */
    val density: Double? = null,
    /** Manuell gewähltes Druckprofil; null = automatisch zuordnen */
    val profile: String? = null,
    /** Leere/aufgebrauchte Rolle, die nicht mehr in der Übersicht erscheint */
    val archived: Boolean = false,
) {
    /** Schlüssel für "gleiche Rolle": Hersteller, Linie, Farbe, Material, Durchmesser */
    val groupKey: String
        get() = listOf(brand, line, colorName, material).joinToString("|") { it.trim().lowercase() } + "|" + diameter

    val used: Double get() = usages.sumOf { it.grams }
    val remaining: Double get() = (netWeight - used).coerceAtLeast(0.0)
    val fraction: Float get() = if (netWeight <= 0) 0f else (remaining / netWeight).toFloat().coerceIn(0f, 1f)
    val gramsPerMeter: Double get() = Materials.gramsPerMeter(density ?: Materials.density(material), diameter)
    val remainingMeters: Double get() = remaining / gramsPerMeter
    val remainingValue: Double? get() = price?.let { if (netWeight > 0) it * remaining / netWeight else null }
    val title: String
        get() = listOf(brand, "$line $colorName".trim()).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { material }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("brand", brand)
        put("material", material)
        put("colorName", colorName)
        put("colorArgb", colorArgb)
        put("diameter", diameter)
        put("netWeight", netWeight)
        put("spoolWeight", spoolWeight)
        if (price != null) put("price", price)
        put("created", created)
        put("line", line)
        if (density != null) put("density", density)
        if (profile != null) put("profile", profile)
        if (archived) put("archived", true)
        put("usages", JSONArray().apply {
            usages.forEach { u ->
                put(JSONObject().apply {
                    put("id", u.id); put("grams", u.grams); put("note", u.note); put("timestamp", u.timestamp)
                })
            }
        })
    }

    companion object {
        fun fromJson(o: JSONObject): Spool {
            val arr = o.optJSONArray("usages") ?: JSONArray()
            val usages = (0 until arr.length()).map { i ->
                val u = arr.getJSONObject(i)
                Usage(u.getLong("id"), u.getDouble("grams"), u.optString("note"), u.getLong("timestamp"))
            }
            return Spool(
                id = o.getLong("id"),
                brand = o.optString("brand"),
                material = o.optString("material", "PLA"),
                colorName = o.optString("colorName"),
                colorArgb = o.optLong("colorArgb", 0xFF9E9E9E),
                diameter = o.optDouble("diameter", 1.75),
                netWeight = o.optDouble("netWeight", 1000.0),
                spoolWeight = o.optDouble("spoolWeight", 0.0),
                price = if (o.has("price")) o.getDouble("price") else null,
                created = o.optLong("created", System.currentTimeMillis()),
                usages = usages,
                line = o.optString("line"),
                density = if (o.has("density")) o.getDouble("density") else null,
                profile = if (o.has("profile")) o.getString("profile") else null,
                archived = o.optBoolean("archived", false),
            )
        }
    }
}

object Materials {
    /** Dichte in g/cm³ */
    val densities = linkedMapOf(
        "PLA" to 1.24,
        "PETG" to 1.27,
        "ABS" to 1.04,
        "ASA" to 1.07,
        "TPU" to 1.21,
        "PA/Nylon" to 1.14,
        "PC" to 1.20,
        "PLA-CF" to 1.29,
        "PETG-CF" to 1.30,
        "Andere" to 1.24,
    )

    fun density(material: String) = densities[material] ?: 1.24

    fun gramsPerMeter(density: Double, diameterMm: Double): Double {
        val rCm = diameterMm / 20.0
        return density * PI * rCm * rCm * 100.0
    }
}

data class PresetColor(val name: String, val argb: Long)

val presetColors = listOf(
    PresetColor("Schwarz", 0xFF212121),
    PresetColor("Weiß", 0xFFF5F5F5),
    PresetColor("Grau", 0xFF8D8D8D),
    PresetColor("Silber", 0xFFC0C0C0),
    PresetColor("Rot", 0xFFE53935),
    PresetColor("Orange", 0xFFFB8C00),
    PresetColor("Gelb", 0xFFFDD835),
    PresetColor("Gold", 0xFFC9A227),
    PresetColor("Grün", 0xFF43A047),
    PresetColor("Türkis", 0xFF00ACC1),
    PresetColor("Blau", 0xFF1E88E5),
    PresetColor("Dunkelblau", 0xFF283593),
    PresetColor("Lila", 0xFF8E24AA),
    PresetColor("Pink", 0xFFEC407A),
    PresetColor("Braun", 0xFF6D4C41),
    PresetColor("Natur", 0xFFE8E0C8),
)

private val de = Locale.GERMANY

fun fmt(v: Double, decimals: Int = 0, grouping: Boolean = true): String = NumberFormat.getNumberInstance(de).apply {
    isGroupingUsed = grouping
    maximumFractionDigits = decimals
    minimumFractionDigits = decimals
}.format(v)

fun fmtGrams(g: Double): String = if (g >= 10000) "${fmt(g / 1000, 1)} kg" else "${fmt(g)} g"

fun fmtMoney(v: Double): String = NumberFormat.getCurrencyInstance(de).format(v)

fun parseNum(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

/** Für Eingabefelder: ohne Tausenderpunkt, ohne überflüssige Nachkommastellen. */
fun fmtInput(v: Double): String = NumberFormat.getNumberInstance(de).apply {
    isGroupingUsed = false
    maximumFractionDigits = 2
}.format(v)
