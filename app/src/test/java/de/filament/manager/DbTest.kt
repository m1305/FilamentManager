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
}
