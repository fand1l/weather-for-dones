#!/usr/bin/env python3
"""Збирає app/src/main/assets/settlements-ua.tsv із даних GeoNames (CC BY 4.0).

Потрібні файли з https://download.geonames.org/export/dump/ :
  UA.zip -> UA.txt, alternatenames/UA.zip -> UA.txt

  python3 tools/build_settlements.py <UA.txt> <alternatenames UA.txt> [--report]
"""
import collections
import difflib
import re
import sys

OUT = "app/src/main/assets/settlements-ua.tsv"
SKIP = {"PPLQ", "PPLH", "PPLCH"}  # покинуті та історичні
IMPORTANCE = {"PPLC": 5, "PPLA": 4, "PPLA2": 3, "PPLA3": 2, "PPLX": 0}
CYRILLIC = re.compile(r"[А-ЯІЇЄҐа-яіїєґ'’ʼ\- .()\d]+")
RUSSIAN_ONLY = re.compile(r"[ыэъё]", re.I)
REGIONS = {"11": "АР Крим", "12": "Київ", "20": "Севастополь"}
# Чого бракує в GeoNames: українські назви районів і більших населених пунктів.
RAIONS = {
    ("07", "6310"): "Лозівський", ("07", "6314"): "Чугуївський", ("24", "0702"): "Володимирський",
    ("24", "0706"): "Ковельський", ("16", "4806"): "Миколаївський", ("14", "4406"): "Луганський",
}
NAMES = {
    ("Pivnichna Saltivka", "07"): "Північна Салтівка", ("Liubotyn", "07"): "Люботин",
    ("Novoazovs'k", "05"): "Новоазовськ", ("Bilovods'k", "14"): "Біловодськ", ("Yampil’", "21"): "Ямпіль",
    ("Sofiyivska Borschagivka", "13"): "Софіївська Борщагівка", ("Shyryayeve", "17"): "Ширяєве",
    ("Yerky", "01"): "Єрки", ("Drobysheve", "05"): "Дробишеве", ("Bila", "22"): "Біла",
    ("Murafa", "23"): "Мурафа", ("Koty", "02"): "Коти", ("Kotlyareve", "16"): "Котляреве",
    ("Novoselivka", "05"): "Новоселівка", ("Synevyrska Poliana", "25"): "Синевирська Поляна",
    ("Novopokrovka", "11"): "Новопокровка", ("Vasyliv", "03"): "Василів",
    ("Verkhniy Yasenov", "06"): "Верхній Ясенів", ("Kozyrka", "16"): "Козирка",
    ("Krasnen’koye", "16"): "Красненьке", ("Chernyakhivka", "13"): "Черняхівка",
    ("Zarudyntsi", "27"): "Зарудинці", ("Golubivka", "27"): "Голубівка", ("Olenevka", "11"): "Оленівка",
    # Перейменовані: у GeoNames латинська назва вже нова, а українська ще стара.
    ("Kadiyivka", "14"): "Кадіївка", ("Sonyachnyi", "05"): "Сонячний", ("Kal'mius'ke", "05"): "Кальміуське",
    ("Dianivka", "05"): "Діанівка", ("Verezams'ke", "05"): "Верезамське", ("Kalynove", "05"): "Калинове",
    ("Ukrayinka", "05"): "Українка", ("Tatarshchyna", "18"): "Татарщина", ("Berehove", "11"): "Берегове",
}

LETTERS = dict(zip(
    "абвгґдежзийіїклмнопрстуфхцчшщьєюя",
    "a b v h g d e zh z y i i i k l m n o p r s t u f kh ts ch sh shch . ie iu ia".split()))
INITIAL = {"є": "ye", "ї": "yi", "й": "y", "ю": "yu", "я": "ya"}
VOWELS = {"o": "о", "e": "е", "a": "а", "y": "и", "i": "і"}


def latin(name):
    """Транслітерація за постановою КМУ № 55 — так записані сучасні назви в GeoNames."""
    out, start = [], True
    text = name.lower().replace("зг", "zgh")
    for c in text:
        if c in LETTERS:
            out.append(INITIAL.get(c, LETTERS[c]) if start else LETTERS[c].replace(".", ""))
            start = False
        elif c.isalpha():
            out.append(c)
            start = False
        else:
            start = c not in "'’ʼ"
    return "".join(out)


def key(name):
    return re.sub(r"[^a-z]", "", name.lower())


def similarity(name, target):
    return difflib.SequenceMatcher(None, latin(name), key(target)).ratio()


def clean(name):
    return re.sub(r"\s+", " ", re.sub("[’ʼ`́]", lambda m: "" if m[0] == "́" else "'", name)).strip()


def current_name(names, target):
    """Сучасна українська назва: найближча до офіційного латинського запису."""
    options = [(clean(n), pref, hist) for lang, n, pref, hist in names
               if lang == "uk" and CYRILLIC.fullmatch(clean(n)) and not RUSSIAN_ONLY.search(n)]
    if not options:
        # Назва без позначки мови, але з літерами, яких немає в російській; i часом набрана латинкою.
        untagged = [clean(n).translate(str.maketrans("iI", "іІ")) for lang, n, _, _ in names if lang in ("", "ru")]
        options = [(n, "", "") for n in untagged
                   if re.search("[іїєґІЇЄҐ]", n) and CYRILLIC.fullmatch(n) and not RUSSIAN_ONLY.search(n)]
    options = [o for o in options if not o[2]] or options
    if not options:
        return None
    best = max(options, key=lambda o: (similarity(o[0], target) + 0.05 * bool(o[1]), o[0]))[0]
    # Перейменування на кшталт Рудно -> Рудне, коли українську назву в базі ще не оновили.
    a, b = latin(best), key(target)
    if a != b and a[:-1] == b[:-1] and a[-1] in VOWELS and b[-1] in VOWELS and best[-1] in VOWELS.values():
        best = best[:-1] + VOWELS[b[-1]]
    return best


def main():
    report = "--report" in sys.argv
    places_file, names_file = [a for a in sys.argv[1:] if a != "--report"]
    names = collections.defaultdict(list)
    for line in open(names_file, encoding="utf-8"):
        f = line.rstrip("\n").split("\t")
        names[f[1]].append((f[2], f[3], f[4], f[7]))
    rows = [line.rstrip("\n").split("\t") for line in open(places_file, encoding="utf-8")]

    oblasts, raions = dict(REGIONS), {}
    for r in rows:
        if r[7] == "ADM1" and r[10] not in oblasts:
            name = current_name(names[r[0]], r[1]) or ""
            oblasts[r[10]] = re.sub(r"\s*область$", " обл.", name, flags=re.I)
        elif r[7] == "ADM2":
            name = current_name(names[r[0]], r[1]) or ""
            match = re.fullmatch(r"(.+?)(ий|ська міськрада|ський) ?район|(.+?)ська міськрада", name, re.I)
            stem = re.sub(r"\s*(район|міськрада)$", "", name, flags=re.I)
            stem = re.sub("ська$", "ський", stem)
            if match and stem:
                raions[r[10], r[11]] = stem + " р-н"
            if report:
                print("raion", r[10], r[11], r[1], "->", raions.get((r[10], r[11])))

    raions.update({code: name + " р-н" for code, name in RAIONS.items()})

    entries, dropped, doubtful = [], [], []
    for r in rows:
        if r[6] != "P" or r[7] in SKIP:
            continue
        name = NAMES.get((r[1], r[10])) or current_name(names[r[0]], r[1])
        if name and re.search(r"\bрайон$", name, re.I):
            continue
        if name is None:
            dropped.append(r)
            continue
        region = oblasts.get(r[10], "")
        if name == region:
            region = "Україна"
        raion = raions.get((r[10], r[11]))
        if raion and r[10] not in ("12", "20"):
            region += ", " + raion
        aliases, seen = [], {name.lower()}
        for alias in [r[1]] + [clean(n) for lang, n, _, _ in names[r[0]]
                               if lang in ("uk", "ru", "") and CYRILLIC.fullmatch(clean(n))]:
            if alias.lower() not in seen and "|" not in alias:
                seen.add(alias.lower())
                aliases.append(alias)
        population = int(r[14] or 0)
        if similarity(name, r[1]) < 0.6:
            doubtful.append((-population, name, r[1], region))
        entries.append((-population, -IMPORTANCE.get(r[7], 1), name, region,
                        f"{float(r[4]):.3f}", f"{float(r[5]):.3f}", "|".join(aliases)))
    entries = sorted(set(entries))
    with open(OUT, "w", encoding="utf-8") as out:
        out.write("# GeoNames (geonames.org), CC BY 4.0, відібрано й упорядковано tools/build_settlements.py\n")
        for e in entries:
            out.write("\t".join(e[2:]) + "\n")
    print(len(entries), "записано;", len(dropped), "без української назви, з них із населенням",
          sum(int(r[14] or 0) > 0 for r in dropped))
    if report:
        for d in sorted(doubtful)[:60]:
            print("doubtful", *d)
        for r in sorted(dropped, key=lambda r: -int(r[14] or 0))[:40]:
            print("dropped", r[1], r[10], r[14], r[3][:60])


if __name__ == "__main__":
    main()
