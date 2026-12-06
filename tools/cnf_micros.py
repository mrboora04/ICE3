#!/usr/bin/env python3
"""
Adds vitamins and minerals to app/src/main/assets/cnf_foods.csv from Health Canada's
Canadian Nutrient File (CSV download), as the optional 9th column the app reads
("fibre=2.4;vitC=53.2", per 100 g, keys as in Micronutrients.kt).

    python tools/cnf_micros.py [CNF zip or folder] [--dry-run]

With no argument it downloads the CNF CSV zip from canada.ca. Foods are matched by their
exact English description. Calories, macros and servings in the file are not changed.
Contains information licensed under the Open Government Licence - Canada.
"""
import csv, io, os, re, sys, urllib.request, zipfile

CNF_ZIP = "https://www.canada.ca/content/dam/hc-sc/migration/hc-sc/fn-an/alt_formats/zip/nutrition/fiche-nutri-data/cnf-fcen-csv.zip"
ASSET = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "cnf_foods.csv")

# key -> (unit the app uses, patterns tried in order against the CNF nutrient name).
WANTED = {
    "fibre":     ("g",  [r"^FIBRE, TOTAL DIETARY"]),
    "sugars":    ("g",  [r"^SUGARS, TOTAL"]),
    "satfat":    ("g",  [r"^FATTY ACIDS, SATURATED, TOTAL"]),
    "sodium":    ("mg", [r"^SODIUM"]),
    "potassium": ("mg", [r"^POTASSIUM"]),
    "calcium":   ("mg", [r"^CALCIUM"]),
    "iron":      ("mg", [r"^IRON"]),
    "magnesium": ("mg", [r"^MAGNESIUM"]),
    "zinc":      ("mg", [r"^ZINC"]),
    "vitA":      ("µg", [r"RETINOL ACTIVITY EQUIVALENTS", r"^VITAMIN A, RAE"]),
    "vitC":      ("mg", [r"^VITAMIN C"]),
    "vitD":      ("µg", [r"^VITAMIN D \(D2 ?\+ ?D3\)", r"^VITAMIN D \(INTERNATIONAL UNITS\)"]),
    "vitE":      ("mg", [r"ALPHA-TOCOPHEROL"]),
    "vitK":      ("µg", [r"^VITAMIN K"]),
    "vitB6":     ("mg", [r"^VITAMIN B-?6"]),
    "vitB12":    ("µg", [r"^VITAMIN B-?12$", r"^VITAMIN B-?12\b"]),
    "folate":    ("µg", [r"DIETARY FOLATE EQUIVALENTS", r"^FOLATE, TOTAL"]),
}
TO_GRAMS = {"g": 1.0, "mg": 1e-3, "µg": 1e-6, "ug": 1e-6, "mcg": 1e-6}


def open_cnf(src):
    """Returns a function name -> csv rows (dicts) for the CNF files."""
    if src is None:
        print("Downloading", CNF_ZIP)
        data = urllib.request.urlopen(CNF_ZIP, timeout=120).read()
        src = io.BytesIO(data)
    if isinstance(src, str) and os.path.isdir(src):
        files = {f.upper(): os.path.join(src, f) for f in os.listdir(src)}
        read = lambda n: open(files[n], "rb").read()
    else:
        z = zipfile.ZipFile(src)
        files = {os.path.basename(n).upper(): n for n in z.namelist()}
        read = lambda n: z.read(files[n])

    def rows(name):
        raw = read(name.upper())
        for enc in ("utf-8-sig", "cp1252", "latin-1"):
            try:
                text = raw.decode(enc)
                break
            except UnicodeDecodeError:
                continue
        return list(csv.DictReader(io.StringIO(text)))
    return rows


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    dry = "--dry-run" in sys.argv
    rows = open_cnf(args[0] if args else None)

    names = rows("NUTRIENT NAME.csv")
    nid_to_key = {}
    for key, (_, pats) in WANTED.items():
        for pat in pats:
            hit = next((n for n in names if re.search(pat, n["NutrientName"].strip().upper())), None)
            if hit:
                unit = hit["NutrientUnit"].strip().replace("Âµ", "µ").lower().replace("μ", "µ")
                if unit not in TO_GRAMS:
                    print(f"  {key}: skipped {hit['NutrientName']} (unit {unit})")
                    continue
                nid_to_key[hit["NutrientID"].strip()] = (key, unit)
                print(f"  {key:10} <- {hit['NutrientName'].strip()} [{unit}]")
                break
        else:
            print(f"  {key:10} <- NOT FOUND")

    food_by_name = {r["FoodDescription"].strip(): r["FoodID"].strip() for r in rows("FOOD NAME.csv")}
    micros = {}
    for r in rows("NUTRIENT AMOUNT.csv"):
        k = nid_to_key.get(r["NutrientID"].strip())
        if not k:
            continue
        try:
            v = float(r["NutrientValue"])
        except ValueError:
            continue
        key, unit = k
        app_unit = WANTED[key][0]
        micros.setdefault(r["FoodID"].strip(), {})[key] = v * TO_GRAMS[unit] / TO_GRAMS[app_unit]

    out, matched = [], 0
    with open(ASSET, encoding="utf-8", newline="") as f:
        for cols in csv.reader(f):
            while len(cols) < 8:
                cols.append("")
            cols = cols[:8]
            m = micros.get(food_by_name.get(cols[0], ""), {})
            if m:
                matched += 1
            cols.append(";".join(f"{k}={float(f'{v:.4g}'):g}" for k, v in sorted(m.items()) if v >= 0))
            out.append(cols)
    print(f"{matched} of {len(out)} foods got vitamins and minerals")
    if matched < len(out) * 0.8:
        sys.exit("Fewer than 80% matched: names may have changed. Nothing written.")
    if dry:
        return
    with open(ASSET, "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        for cols in out:
            w.writerow(cols if cols[8] else cols[:8])
    print("Wrote", os.path.normpath(ASSET))


if __name__ == "__main__":
    main()
