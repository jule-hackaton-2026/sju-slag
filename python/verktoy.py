"""Verktøyene nissene i forberedelsesverkstedet har. Et verktøy er en
definisjon (det modellen ser) og en kjør-funksjon (det som faktisk skjer).
"kjør": None betyr stub, og da sendes verktøyet ikke til modellen.
"""

import re
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "data"
REFERATER = DATA / "referater"


def _les_referat(fil):
    """Et referat er markdown med frontmatter øverst: nøkkel: verdi mellom to ---."""
    rå = fil.read_text(encoding="utf-8").replace("\r\n", "\n")
    m = re.match(r"^---\n(.*?)\n---\n(.*)$", rå, re.S)
    if not m:
        raise ValueError(f"{fil.name} mangler frontmatter.")
    felt = {}
    for linje in m.group(1).split("\n"):
        i = linje.find(":")
        if i > 0:
            felt[linje[:i].strip()] = linje[i + 1 :].strip()
    return {
        "id": felt.get("id"),
        "dato": felt.get("dato"),
        "type": felt.get("type"),
        "tittel": felt.get("tittel"),
        "deltakere": [d.strip() for d in felt.get("deltakere", "").split(",") if d.strip()],
        "tekst": m.group(2).strip(),
    }


def _alle_referater():
    """Alle referatene, eldste først."""
    return sorted((_les_referat(f) for f in REFERATER.glob("*.md")), key=lambda r: (r["dato"], r["id"]))


def _les_referater(referat=None):
    alle = _alle_referater()
    if not referat:
        return [{k: v for k, v in r.items() if k != "tekst"} for r in alle]
    s = str(referat).strip().lower()
    for r in alle:
        if r["id"].lower() == s or r["dato"] == s:
            return r
    liste = ", ".join(f"{r['id']} ({r['dato']})" for r in alle)
    raise ValueError(f"Fant ikke referatet «{referat}». Referatene er: {liste}")


les_referater = {
    "definisjon": {
        "name": "les_referater",
        "description": (
            "Leser møtereferatene, fra kundemøter og interne møter. "
            "Uten referat: en liste med id, dato, type, tittel og deltakere, eldste først. "
            "Med referat (id eller dato): hele referatet med teksten."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "referat": {"type": "string", "description": "Id (R03) eller dato (2026-05-07)."},
            },
        },
    },
    "kjør": _les_referater,
}


def _sok_i_referater(sok=None):
    ordene = str(sok if sok is not None else "").strip().lower().split()
    if not ordene:
        raise ValueError("Si hva du vil søke etter, f.eks. «budsjett».")
    resultat = []
    for r in _alle_referater():
        avsnitt = [
            linje.strip()
            for linje in r["tekst"].split("\n")
            if linje.strip() and all(o in linje.strip().lower() for o in ordene)
        ]
        if avsnitt:
            resultat.append({"id": r["id"], "dato": r["dato"], "type": r["type"], "tittel": r["tittel"], "treff": avsnitt})
    if not resultat:
        return f"Ingen treff på «{sok}» i referatene. Prøv et annet ord, eller les_referater for å se alle."
    return resultat


sok_i_referater = {
    "definisjon": {
        "name": "sok_i_referater",
        "description": (
            "Søker etter ord i alle møtereferatene. Gir avsnittene der alle ordene finnes, med id, dato og type på referatet. "
            "Søket ser ikke sammenhengen rundt, så les referatet med les_referater når du har funnet det."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "sok": {"type": "string", "description": "Ett eller flere ord, f.eks. «budsjett» eller «go-live dato»."},
            },
            "required": ["sok"],
        },
    },
    "kjør": _sok_i_referater,
}

hent_saker = {
    "definisjon": {
        "name": "hent_saker",
        "description": (
            "Henter saker fra saksverktøyet, med status, datoer, ansvarlig og kommentarer. "
            "Filtrer på kunde og status. Status er en av: åpen, i arbeid, venter på kunde, løst, avvist."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "kunde": {"type": "string", "description": "Kundens navn, f.eks. «Glitreheim Fjernvarme AS»."},
                "status": {"type": "string", "description": "En av: åpen, i arbeid, venter på kunde, løst, avvist."},
            },
        },
    },
    # TODO: Les data/saker.json og returner sakene som passer kunde og status.
    # Begge er valgfrie. Ukjent status: kast en feil (raise ValueError) med de
    # gyldige verdiene, så modellen kan prøve igjen.
    "kjør": None,
}

les_leveranseplan = {
    "definisjon": {
        "name": "les_leveranseplan",
        "description": (
            "Leser leveranseplanen for prosjektet: milepælene med planlagt dato, status og hva som inngår. "
            "Uten milepæl: hele planen."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "milepael": {"type": "string", "description": "Id på milepælen, f.eks. M2."},
            },
        },
    },
    # TODO: Les data/leveranseplan.json. Uten milepael: returner hele planen.
    # Med milepael: finn den med samme id, og kast en feil (raise ValueError)
    # med gyldige id-er hvis den ikke finnes.
    "kjør": None,
}
