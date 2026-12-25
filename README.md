# FilamentManager

Android-App zur Verwaltung von 3D-Druck-Filament: Rollen, Verbrauch und Restmenge, Filament-Datenbank (SpoolmanDB) und Druckeinstellungen für den Bambu Lab A1.

Kotlin + Jetpack Compose, Daten lokal in `spools.json` (App-Speicher, Android-Backup aktiv).

## Bauen
    ./gradlew assembleRelease      # -> app/build/outputs/apk/release/app-release.apk
    ./gradlew testDebug            # Rechentests
    ./gradlew recordPaparazziDebug # Screenshots -> app/src/test/snapshots/images

Signiert wird mit `filament-release.jks` / `keystore.properties`.
Diese beiden Dateien aufbewahren: Updates der App lassen sich nur mit demselben Schlüssel installieren.

## Filament-Datenbank & Druckprofile (ab Version 1.1)
- `app/src/main/assets/spoolmandb.json`: SpoolmanDB (https://github.com/Donkie/SpoolmanDB, MIT).
  In der App über ⋮ → „Filament-Datenbank“ → „Jetzt aktualisieren“ neu ladbar (lädt das GitHub-ZIP).
- `app/src/main/assets/profiles_a1.json`: Filamentprofile für Bambu Lab A1 / 0,4 mm Düse aus
  Bambu Studio und der OrcaSlicer Filament Library (beide AGPL-3.0), Vererbung aufgelöst.

Neu erzeugen (Checkouts von SpoolmanDB, BambuStudio, OrcaSlicer vorausgesetzt):

    python3 tools/build_data.py <SpoolmanDB> <BambuStudio> <OrcaSlicer> app/src/main/assets

Für einen anderen Drucker `PRINTER` in `tools/build_data.py` anpassen (z. B. "Bambu Lab P1S 0.4 nozzle").
Die Zuordnung Rolle → Profil steht in `FilamentDb.kt` (`matchProfile`), Tests in `DbTest.kt`.

## Automatischer Build (GitHub Actions)
Bei jedem Push auf `main` baut `.github/workflows/build.yml` die signierte APK, führt die Tests aus
und veröffentlicht sie unter **Releases** als `Filament-<version>.apk` (Tag `v<versionName>`).
Bei gleicher `versionName` wird die APK im bestehenden Release ersetzt – für ein neues Release
`versionCode` und `versionName` in `app/build.gradle.kts` erhöhen.

Benötigte Repository-Secrets: `KEYSTORE_BASE64` (`base64 -w0 filament-release.jks`),
`KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Funktionen (Stand 2.1)
- Rollen mit Verbrauch in Gramm, Metern oder per Waage; berechnete Restmenge und Restlänge
- Restmenge korrigieren (Detailseite → ⋮): Differenz wird als „Korrektur“ im Verlauf eingetragen
- Filament-Datenbank (Hersteller/Farbe auswählen) und Druckeinstellungen für den Bambu Lab A1
- Gleiche Rollen werden in der Übersicht zusammengefasst (aufklappbar, jede Rolle einzeln sichtbar)
- Übersicht als große Karten oder kompakte Kacheln (Symbol oben in der Übersicht oder Einstellungen → Übersicht)
- Übersicht mit Marken-Leiste (antippen filtert) und Gliederung „Alle / Marke / Material“; Spulen immer ganz in Filamentfarbe
- Seite „Über die App“ (Menü ⋮ oder Einstellungen): Lizenz, Quellcode, Datenschutz, Fremdlizenzen
- Seite „Marken & Farben“ (in der Übersicht über „Alle anzeigen ›“ bei den Marken): Rollen und Farben je Marke oder je Material, Farbe antippen öffnet die Rolle
- Archiv für leere Rollen inkl. „Nachkaufen“
- Eigene Farben: Farbwähler mit Farbcode, „Meine Farben“ (gespeichert, auch in Einstellungen verwaltbar) und „Zuletzt verwendet“
- Datensicherung: Export/Import als JSON-Datei (Einstellungen → Datensicherung)
- Update-Hinweis: Die App prüft beim Start das neueste GitHub-Release (`UPDATE_REPO` in `UpdateCheck.kt`).
  Funktioniert nur, solange das Repository öffentlich ist.

## Ideen für später
- **AMS lite / Drucker-Anbindung:** Belegung der AMS-Slots anzeigen und Verbrauch eines Drucks automatisch
  abbuchen – direkt über den Drucker (LAN/MQTT, abhängig von der A1-Firmware) oder über die
  Bambu-Lab-Integration in Home Assistant. Vor der Umsetzung den aktuellen Stand prüfen.

## Lizenz
Copyright © 2026 m1305

Dieses Programm ist freie Software unter der **GNU Affero General Public License 3.0** (siehe `LICENSE`).
Die AGPL-3.0 ist nötig, weil die App Druckprofile aus Bambu Studio und OrcaSlicer (beide AGPL-3.0) mitliefert.

Mitgelieferte Fremdbestandteile (Lizenztexte auch in der App unter „Über die App“ und in `app/src/main/assets/licenses/`):
- SpoolmanDB – MIT, Copyright (c) 2024 Donkie – https://github.com/Donkie/SpoolmanDB
- Bambu Studio – AGPL-3.0 – https://github.com/bambulab/BambuStudio
- OrcaSlicer Filament Library – AGPL-3.0 – https://github.com/SoftFever/OrcaSlicer
- Android Jetpack (AndroidX, Compose, Material) – Apache-2.0

Diese App ist ein privates Projekt ohne Verbindung zu Bambu Lab oder den genannten Herstellern.
Markennamen gehören ihren Inhabern. Alle Angaben ohne Gewähr.
