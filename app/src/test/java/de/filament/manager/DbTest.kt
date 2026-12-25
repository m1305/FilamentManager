package de.filament.manager

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DbTest {
    private val dbJson = File("src/main/assets/spoolmandb.json").readText()
    private val db = parseDb(dbJson, downloaded = false)
    private val profiles = parseProfiles(File("src/main/assets/profiles_a1.json").readText())

    @Test fun parsesBundledDb() {
        assertEquals(87, db.manufacturers.size)
        assertTrue(db.colorCount > 6000)
        assertTrue(profiles.profiles.size > 400)
    }

    @Test fun parsesGithubZip() {
        // ZIP im Aufbau des GitHub-Archivs nachbauen: <repo>-main/filaments/*.json + andere Dateien
        val arr = JSONObject(dbJson).getJSONArray("manufacturers")
        val bytes = ByteArrayOutputStream().also { bos ->
            ZipOutputStream(bos).use { z ->
                z.putNextEntry(ZipEntry("SpoolmanDB-main/README.md")); z.write("x".toByteArray()); z.closeEntry()
                z.putNextEntry(ZipEntry("SpoolmanDB-main/filaments/")); z.closeEntry()
                for (i in 0 until arr.length()) {
                    z.putNextEntry(ZipEntry("SpoolmanDB-main/filaments/m$i.json"))
                    z.write(arr.getJSONObject(i).toString().toByteArray()); z.closeEntry()
                }
                z.putNextEntry(ZipEntry("SpoolmanDB-main/materials.json")); z.write("[]".toByteArray()); z.closeEntry()
            }
        }.toByteArray()
        val parsed = parseDb(zipToDbJson(ByteArrayInputStream(bytes), "2026-12-10"), downloaded = true)
        assertEquals(db.manufacturers.size, parsed.manufacturers.size)
        assertEquals(db.colorCount, parsed.colorCount)
        assertEquals("2026-12-10", parsed.date)
    }

    @Test fun settingsFilter() {
        val s = AppSettings(materials = setOf("PLA", "PETG"), diameters = setOf(1.75))
        assertTrue(s.allowsMaterial("PLA+"))
        assertTrue(s.allowsMaterial("PETG"))
        assertTrue(!s.allowsMaterial("PLA-CF"))
        assertTrue(!s.allowsMaterial("ASA"))
        assertTrue(!s.allowsMaterial("PVA"))
        assertTrue(AppSettings(materials = setOf("Andere")).allowsMaterial("PVA"))
        assertTrue(AppSettings(materials = setOf("PA/Nylon")).allowsMaterial("PA12"))
        val lines = db.manufacturers.flatMap { it.lines }
        val kept = lines.filter { s.allowsLine(it) }
        assertTrue(kept.isNotEmpty() && kept.size < lines.size)
        assertTrue(kept.all { l -> l.diameters.isEmpty() || 1.75 in l.diameters })
        assertEquals(s, AppSettings.fromJson(s.toJson()))
        val t = s.copy(theme = ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, AppSettings.fromJson(t.toJson()).theme)
        assertEquals(ThemeMode.SYSTEM, AppSettings.fromJson("""{"materials":["PLA"]}""").theme)
    }

    @Test fun backupRoundtrip() {
        val now = 1_765_000_000_000L
        val spools = listOf(
            Spool(1, "Bambu Lab", "PLA", "Charcoal", 0xFF000000, 1.75, 1000.0, 250.0, 22.99, now,
                listOf(Usage(11, 312.5, "Halter", now)), line = "Matte", density = 1.32, profile = "Bambu PLA Matte"),
            Spool(2, "eSun", "PETG", "Blau", 0xFF1E88E5, 1.75, 1000.0, 0.0, null, now,
                listOf(Usage(21, 1000.0, "", now)), archived = true),
        )
        val settings = AppSettings(materials = setOf("PLA"), diameters = setOf(1.75), theme = ThemeMode.DARK, groupSame = false)
        val b = parseBackupText(backupJson(spools, settings))
        assertEquals(spools, b.spools)
        assertEquals(settings, b.settings)
        assertTrue(b.exported != null)
        // reine Rollenliste wird ebenfalls akzeptiert
        val plain = org.json.JSONArray().apply { spools.forEach { put(it.toJson()) } }.toString()
        assertEquals(spools, parseBackupText(plain).spools)
        // fremde JSON-Datei wird abgelehnt
        assertTrue(runCatching { parseBackupText("{\"foo\":1}") }.isFailure)
    }

    @Test fun grouping() {
        val now = 1L
        val a = Spool(1, "Bambu Lab", "PLA", "Black", 0, 1.75, 1000.0, 0.0, null, now, line = "Basic")
        val b = a.copy(id = 2, usages = listOf(Usage(1, 600.0, "", now)))
        val c = a.copy(id = 3, colorName = "White")
        assertEquals(a.groupKey, b.groupKey)
        assertTrue(a.groupKey != c.groupKey)
        assertEquals(0.7f, groupFraction(listOf(a, b)), 0.001f)
    }

    @Test fun updateVersionCompare() {
        assertTrue(isNewerVersion("1.4", "1.3"))
        assertTrue(isNewerVersion("v1.10", "1.9.2"))
        assertTrue(isNewerVersion("1.3.1", "1.3"))
        assertTrue(!isNewerVersion("1.3", "1.3"))
        assertTrue(!isNewerVersion("1.2.1", "1.3"))
        assertTrue(!isNewerVersion("1.3", "1.3.0"))
    }

    @Test fun updateParse() {
        // Ausschnitt einer echten Antwort von api.github.com/repos/m1305/FilamentManager/releases/latest
        val json = """{"tag_name":"v1.3","html_url":"https://github.com/m1305/FilamentManager/releases/tag/v1.3",
            "assets":[{"name":"Filament-1.3.apk","browser_download_url":"https://github.com/m1305/FilamentManager/releases/download/v1.3/Filament-1.3.apk"}]}"""
        val u = parseLatestRelease(json)
        assertEquals("1.3", u.version)
        assertEquals("https://github.com/m1305/FilamentManager/releases/download/v1.3/Filament-1.3.apk", u.apkUrl)
        assertEquals(null, parseLatestRelease("""{"tag_name":"v2.0","html_url":"x","assets":[]}""").apkUrl)
    }

    private fun match(brand: String, line: String, material: String) =
        matchProfile(profiles.profiles, brand, line, material)?.name

    @Test fun matching() {
        assertEquals("Bambu PLA Basic", match("Bambu Lab", "", "PLA"))
        assertEquals("Bambu PLA Matte", match("Bambu Lab", "Matte", "PLA"))
        assertEquals("Bambu PLA Silk+", match("Bambu Lab", "Silk+", "PLA"))
        assertEquals("Bambu PETG HF", match("Bambu Lab", "HF", "PETG"))
        assertEquals("PolyTerra PLA", match("Polymaker", "PolyTerra", "PLA"))
        assertEquals("Generic PLA", match("Prusament", "", "PLA"))
        assertEquals("Generic PETG", match("", "", "PETG"))
        assertEquals("SUNLU PLA+", match("Sunlu", "", "PLA+"))
        assertTrue(match("eSun", "", "PETG")!!.startsWith("eSUN"))
        assertEquals("Generic TPU", match("Prusament", "", "TPU-95A"))
        assertEquals("Generic PLA Silk", match("eSun", "ePLA-Silk", "PLA"))
        assertEquals("Bambu PLA Metal", match("Bambu Lab", "Metallic", "PLA"))
        assertEquals("Bambu PLA Wood", match("Bambu Lab", "", "PLA+WOOD"))
        assertEquals("eSUN PLA-Matte", match("eSun", "Matte", "PLA"))
        assertEquals("Overture Matte PLA", match("Overture", "Matte", "PLA"))
        assertEquals("Bambu ASA-CF", match("Prusament", "", "ASA-CF"))
        assertEquals("Generic PETG", match("Fiberlogy", "", "PETG-GF"))
    }

    /** Gibt eine Übersicht aller Zuordnungen aus (zur Kontrolle, kein Assert). */
    @Test fun matchReport() {
        val out = StringBuilder()
        var generic = 0; var vendor = 0; var none = 0
        db.manufacturers.forEach { m ->
            m.lines.forEach { l ->
                val p = matchProfile(profiles.profiles, l.manufacturer, l.lineName, l.material)
                when {
                    p == null -> none++
                    p.isGeneric -> generic++
                    else -> vendor++
                }
                out.append("${l.manufacturer} | ${l.label} -> ${p?.name ?: "-"}\n")
            }
        }
        out.insert(0, "Herstellerprofil: $vendor, generisch: $generic, keins: $none\n")
        File("build/match_report.txt").writeText(out.toString())
    }

    @Test fun colorsHsvRoundtrip() {
        for (c in listOf(0xFFFF0000, 0xFF1E88E5, 0xFF000000, 0xFFFFFFFF, 0xFF7B3F00, 0xFF00FF80)) {
            val (h, sat, v) = argbToHsv(c)
            assertEquals(argbToHex(c), argbToHex(hsvToArgb(h, sat, v)))
        }
        assertEquals("#1E88E5", argbToHex(0xFF1E88E5))
    }

    @Test fun customColorsJson() {
        val s = AppSettings(customColors = listOf(PresetColor("Galaxy Blue", 0xFF1A2B6D), PresetColor("", 0xFF00FF00)))
        val back = AppSettings.fromJson(s.toJson())
        assertEquals(s.customColors, back.customColors)
        assertEquals(emptyList<PresetColor>(), AppSettings.fromJson("{}").customColors)
        assertEquals(ListLayout.CARDS, AppSettings.fromJson("{}").listLayout)
        assertEquals(ListGrouping.NONE, AppSettings.fromJson("{}").listGrouping)
        assertEquals(ListGrouping.MATERIAL, AppSettings.fromJson(AppSettings(listGrouping = ListGrouping.MATERIAL).toJson()).listGrouping)
        assertEquals(ListLayout.TILES, AppSettings.fromJson(AppSettings(listLayout = ListLayout.TILES).toJson()).listLayout)
    }

    @Test fun brandStats() {
        fun sp(id: Long, brand: String, mat: String, name: String, argb: Long) =
            Spool(id, brand, mat, name, argb, 1.75, 1000.0, 0.0, null, 0L, emptyList())
        val list = listOf(
            sp(1, "A", "PLA", "Schwarz", 0xFF000000), sp(2, "A", "PLA", "Weiß", 0xFFFFFFFF),
            sp(3, "A", "PLA", "Rot", 0xFFE53935), sp(4, "A", "PLA", "Rot", 0xFFE53935),
            sp(5, "B", "PETG", "Grau", 0xFF888888),
        )
        val st = groupStats(list, StatsGroup.BRAND)
        assertEquals(listOf("A", "B"), st.map { it.title })
        // meiste Rollen zuerst, dann hell -> dunkel
        assertEquals(listOf("Rot", "Weiß", "Schwarz"), st[0].colors.map { it.name })
        assertEquals(2, st[0].colors[0].rolls)
        val m = groupStats(list, StatsGroup.MATERIAL)
        assertEquals(listOf("PLA", "PETG"), m.map { it.title })
        assertEquals("A", m[0].colors[0].detail)
    }

    @Test fun correction() {
        val s = Spool(1, "A", "PLA", "Rot", 0xFFFF0000, 1.75, 1000.0, 0.0, null, 0L,
            listOf(Usage(1, 300.0, "", 0L)))
        // 700 g berechnet, tatsächlich 800 g -> 100 g gutschreiben
        val up = correctionGrams(s, 800.0)
        assertEquals(-100.0, up, 0.001)
        assertEquals(800.0, s.copy(usages = s.usages + Usage(2, up, "Korrektur", 0L)).remaining, 0.001)
        // tatsächlich nur 500 g -> 200 g zusätzlich verbraucht
        assertEquals(200.0, correctionGrams(s, 500.0), 0.001)
        // auch wenn mehr verbraucht als vorhanden eingetragen war
        val over = s.copy(usages = listOf(Usage(1, 1200.0, "", 0L)))
        assertEquals(300.0, over.copy(usages = over.usages + Usage(2, correctionGrams(over, 300.0), "", 0L)).remaining, 0.001)
    }
}
