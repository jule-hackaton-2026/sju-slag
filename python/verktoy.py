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
        "kunde": felt.get("kunde"),
        "type": felt.get("type"),
        "tittel": felt.get("tittel"),
        "deltakere": [d.strip() for d in felt.get("deltakere", "").split(",") if d.strip()],
        "tekst": m.group(2).strip(),
    }


def _alle_referater():
    """Alle referatene, eldste først."""
    return sorted((_les_referat(f) for f in REFERATER.glob("*.md")), key=lambda r: (r["dato"], r["id"]))


def _for_kunde(alle, kunde):
    """Godtar hele kundenavnet eller en del av det (Fjellbekk). Uten kunde: alle referatene."""
    s = str(kunde if kunde is not None else "").strip().lower()
    if not s:
        return alle
    treff = [r for r in alle if s in r["kunde"].lower()]
    if not treff:
        kunder = ", ".join(dict.fromkeys(r["kunde"] for r in alle))
        raise ValueError(f"Fant ingen referater for kunden «{kunde}». Kundene i referatene er: {kunder}")
    return treff


def _les_referater(referat=None, kunde=None):
    alle = _for_kunde(_alle_referater(), kunde)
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
            "Leser møtereferatene, fra kundemøter og interne møter, for alle kundene våre. "
            "Uten referat: en liste med id, dato, kunde, type, tittel og deltakere, eldste først. "
            "Med referat (id eller dato): hele referatet med teksten. Med kunde: bare referatene for den kunden."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "referat": {"type": "string", "description": "Id (R03) eller dato (2026-05-07)."},
                "kunde": {"type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle kundene."},
            },
        },
    },
    "kjør": _les_referater,
}


def _sok_i_referater(sok=None, kunde=None):
    ordene = str(sok if sok is not None else "").strip().lower().split()
    if not ordene:
        raise ValueError("Si hva du vil søke etter, f.eks. «budsjett».")
    resultat = []
    for r in _for_kunde(_alle_referater(), kunde):
        avsnitt = [
            linje.strip()
            for linje in r["tekst"].split("\n")
            if linje.strip() and all(o in linje.strip().lower() for o in ordene)
        ]
        if avsnitt:
            resultat.append({"id": r["id"], "dato": r["dato"], "kunde": r["kunde"], "type": r["type"], "tittel": r["tittel"], "treff": avsnitt})
    if not resultat:
        return f"Ingen treff på «{sok}» i referatene. Prøv et annet ord, eller les_referater for å se alle."
    return resultat


sok_i_referater = {
    "definisjon": {
        "name": "sok_i_referater",
        "description": (
            "Søker etter ord i alle møtereferatene. Gir avsnittene der alle ordene finnes, med id, dato, kunde og type på referatet. "
            "Med kunde: bare den kundens referater. Søket ser ikke sammenhengen rundt, så les referatet med les_referater når du har funnet det."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "sok": {"type": "string", "description": "Ett eller flere ord, f.eks. «budsjett» eller «go-live dato»."},
                "kunde": {"type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle kundene."},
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
            "Leser leveranseplanene: milepælene med planlagt dato, status og hva som inngår. Det finnes én plan per kunde. "
            "Uten kunde: alle planene. Med kunde: bare den kundens plan. Milepælene er nummerert per plan (M1, M2 ...), "
            "så send med kunde når du spør etter en milepæl."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "kunde": {"type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle planene."},
                "milepael": {"type": "string", "description": "Id på milepælen, f.eks. M2."},
            },
        },
    },
    # TODO: Les data/leveranseplan.json, som er en liste med én plan per kunde.
    # Uten kunde: alle planene. Med kunde: planen der kunden matcher (hele navnet
    # eller en del av det), ellers en feil (raise ValueError) med kundene som finnes.
    # Med milepael: milepælen med den id-en. Uten kunde kan samme id finnes i flere
    # planer, og da skal feilen be om kunde. Finnes den ikke, en feil med gyldige id-er.
    "kjør": None,
}
