"""Erzeugt die in der App mitgelieferten Daten.

  python3 tools/build_data.py <SpoolmanDB-Checkout> <BambuStudio-Checkout> <OrcaSlicer-Checkout> <assets-Ordner>

- spoolmandb.json : alle Herstellerdateien aus SpoolmanDB/filaments zusammengefasst (MIT-Lizenz)
- profiles_a1.json: Filamentprofile für Bambu Lab A1 mit 0,4-mm-Düse, Vererbung aufgelöst
                    (Bambu Studio + OrcaSlicer Filament Library, AGPL-3.0)
"""
import glob
import json
import os
import re
import sys
import datetime

PRINTER = "Bambu Lab A1 0.4 nozzle"

FIELDS = {
    "nozzle_temperature": "nozzle",
    "nozzle_temperature_initial_layer": "nozzleFirst",
    "nozzle_temperature_range_low": "nozzleLow",
    "nozzle_temperature_range_high": "nozzleHigh",
    "textured_plate_temp": "textured",
    "hot_plate_temp": "smooth",
    "cool_plate_temp": "cool",
    "eng_plate_temp": "eng",
    "supertack_plate_temp": "supertack",
    "filament_max_volumetric_speed": "maxVol",
    "filament_flow_ratio": "flow",
    "fan_min_speed": "fanMin",
    "fan_max_speed": "fanMax",
    "filament_density": "density",
    "filament_type": "type",
    "filament_vendor": "vendor",
    "filament_id": "id",
}
NUMERIC = {"nozzle", "nozzleFirst", "nozzleLow", "nozzleHigh", "textured", "smooth", "cool", "eng",
           "supertack", "maxVol", "flow", "fanMin", "fanMax", "density"}


def load_dir(paths):
    by_name = {}
    for p in paths:
        try:
            d = json.load(open(p, encoding="utf-8"))
        except Exception:
            continue
        if isinstance(d, dict) and "name" in d:
            by_name.setdefault(d["name"], d)
    return by_name


def resolve(name, by_name, depth=0):
    d = by_name.get(name)
    if d is None or depth > 20:
        return {}
    base = resolve(d["inherits"], by_name, depth + 1) if d.get("inherits") else {}
    merged = dict(base)
    merged.update(d)
    return merged


def first(v):
    if isinstance(v, list):
        v = v[0] if v else None
    return v


def extract(merged, clean, source):
    out = {"name": clean, "source": source}
    for k, short in FIELDS.items():
        v = first(merged.get(k))
        if v in (None, "", "nil"):
            continue
        if short in NUMERIC:
            try:
                v = float(v)
            except ValueError:
                continue
            if v == int(v):
                v = int(v)
        out[short] = v
    return out


def clean_name(n):
    n = re.sub(r"\s*@(BBL|System).*$", "", n)
    return n.strip()


def main(spoolman, bambu, orca, assets):
    os.makedirs(assets, exist_ok=True)

    # --- SpoolmanDB ---
    db = []
    for f in sorted(glob.glob(os.path.join(spoolman, "filaments", "*.json"))):
        db.append(json.load(open(f, encoding="utf-8")))
    with open(os.path.join(assets, "spoolmandb.json"), "w", encoding="utf-8") as fh:
        json.dump({"generated": datetime.date.today().isoformat(), "manufacturers": db}, fh, ensure_ascii=False, separators=(",", ":"))
    print("SpoolmanDB:", len(db), "Hersteller,", sum(len(m["filaments"]) for m in db), "Linien")

    profiles = {}

    # --- Bambu Studio (offizielle Profile, haben Vorrang) ---
    bdir = glob.glob(os.path.join(bambu, "resources/profiles/BBL/filament/**/*.json"), recursive=True)
    bmap = load_dir(bdir)
    for name, d in bmap.items():
        if d.get("instantiation") == "true" and PRINTER in d.get("compatible_printers", []):
            m = resolve(name, bmap)
            c = clean_name(name)
            profiles[c] = extract(m, c, "bambu")

    # --- OrcaSlicer Filament Library ---
    odir = glob.glob(os.path.join(orca, "resources/profiles/OrcaFilamentLibrary/filament/**/*.json"), recursive=True)
    omap = load_dir(odir)
    specific, generic = {}, {}
    for name, d in omap.items():
        if d.get("instantiation") != "true":
            continue
        cp = d.get("compatible_printers", [])
        c = clean_name(name)
        if PRINTER in cp:
            specific[c] = name
        elif not cp:
            generic.setdefault(c, name)
    for c, name in list(generic.items()) + list(specific.items()):  # spezifische überschreiben generische
        if c in profiles and profiles[c]["source"] == "bambu":
            continue
        m = resolve(name, omap)
        p = extract(m, c, "orca")
        if "nozzle" in p:
            profiles[c] = p

    out = {
        "printer": "Bambu Lab A1 · 0,4 mm Düse",
        "generated": datetime.date.today().isoformat(),
        "profiles": sorted(profiles.values(), key=lambda p: p["name"].lower()),
    }
    with open(os.path.join(assets, "profiles_a1.json"), "w", encoding="utf-8") as fh:
        json.dump(out, fh, ensure_ascii=False, separators=(",", ":"))
    src = {}
    for p in profiles.values():
        src[p["source"]] = src.get(p["source"], 0) + 1
    print("Profile:", len(profiles), src)


if __name__ == "__main__":
    main(*sys.argv[1:5])
