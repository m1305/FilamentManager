package de.filament.manager

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

val ALL_DIAMETERS = listOf(1.75, 2.85)
const val OTHER_MATERIAL = "Andere"

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Hell"), DARK("Dunkel") }

/** Darstellung der Übersicht: große Karten (bisher) oder kleine Kacheln */
enum class ListLayout(val label: String) { CARDS("Karten"), TILES("Kacheln") }

/** Gliederung der Übersicht: alle Rollen in einer Liste oder in Abschnitten je Marke bzw. Material */
enum class ListGrouping(val label: String) { NONE("Alle"), BRAND("Nach Marke"), MATERIAL("Nach Material") }

data class AppSettings(
    /** Materialien, die beim Anlegen angeboten werden (Reihenfolge wie Materials.densities) */
    val materials: Set<String> = Materials.densities.keys.toSet(),
    val diameters: Set<Double> = ALL_DIAMETERS.toSet(),
    /** Datenbank-Auswahl auf die gewählten Materialien/Durchmesser beschränken */
    val filterDb: Boolean = true,
    /** Erscheinungsbild: wie System, immer hell oder immer dunkel */
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Gleiche Rollen (Hersteller, Linie, Farbe, Material) in der Übersicht zusammenfassen */
    val groupSame: Boolean = true,
    /** Beim Start auf GitHub nach einer neuen App-Version suchen */
    val checkUpdates: Boolean = true,
    /** Selbst angelegte Farben ("Meine Farben") */
    val customColors: List<PresetColor> = emptyList(),
    /** Darstellung der Rollen in der Übersicht */
    val listLayout: ListLayout = ListLayout.CARDS,
    /** Abschnitte in der Übersicht */
    val listGrouping: ListGrouping = ListGrouping.NONE,
) {
    val materialList: List<String> get() = Materials.densities.keys.filter { it in materials }
    val diameterList: List<Double> get() = ALL_DIAMETERS.filter { it in diameters }

    private val chipFamilies: Map<String, String> =
        Materials.densities.keys.filter { it != OTHER_MATERIAL }.associateWith { materialFamily(it) }

    /** Passt ein (Datenbank-)Material zu den gewählten Materialien? PLA+ zählt z. B. als PLA. */
    fun allowsMaterial(material: String): Boolean {
        val fam = materialFamily(material)
        val chip = chipFamilies.entries.firstOrNull { it.value == fam }?.key
        return if (chip != null) chip in materials else OTHER_MATERIAL in materials
    }

    fun allowsLine(line: DbLine): Boolean =
        allowsMaterial(line.material) &&
            (line.diameters.isEmpty() || line.diameters.any { d -> diameters.any { kotlin.math.abs(it - d) < 0.05 } })

    fun toJson(): String = JSONObject()
        .put("materials", JSONArray(materials.toList()))
        .put("diameters", JSONArray(diameters.toList()))
        .put("filterDb", filterDb)
        .put("theme", theme.name)
        .put("groupSame", groupSame)
        .put("checkUpdates", checkUpdates)
        .put("listLayout", listLayout.name)
        .put("listGrouping", listGrouping.name)
        .put("customColors", JSONArray(customColors.map { JSONObject().put("name", it.name).put("argb", it.argb) }))
        .toString()

    companion object {
        fun fromJson(s: String?): AppSettings {
            if (s.isNullOrBlank()) return AppSettings()
            return runCatching {
                val o = JSONObject(s)
                val m = o.optJSONArray("materials")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                val d = o.optJSONArray("diameters")?.let { a -> (0 until a.length()).map { a.getDouble(it) }.toSet() }
                AppSettings(
                    materials = m?.ifEmpty { null } ?: AppSettings().materials,
                    diameters = d?.ifEmpty { null } ?: AppSettings().diameters,
                    filterDb = o.optBoolean("filterDb", true),
                    groupSame = o.optBoolean("groupSame", true),
                    checkUpdates = o.optBoolean("checkUpdates", true),
                    customColors = o.optJSONArray("customColors")?.let { a ->
                        (0 until a.length()).map { a.getJSONObject(it) }
                            .map { PresetColor(it.optString("name"), it.getLong("argb")) }
                    } ?: emptyList(),
                    listGrouping = runCatching { ListGrouping.valueOf(o.optString("listGrouping")) }.getOrDefault(ListGrouping.NONE),
                    listLayout = runCatching { ListLayout.valueOf(o.optString("listLayout")) }.getOrDefault(ListLayout.CARDS),
                    theme = runCatching { ThemeMode.valueOf(o.optString("theme")) }.getOrDefault(ThemeMode.SYSTEM),
                )
            }.getOrDefault(AppSettings())
        }

        fun load(ctx: Context) = fromJson(ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("json", null))
        fun save(ctx: Context, s: AppSettings) =
            ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("json", s.toJson()).apply()
    }
}
