"""Verkstedet: hvem som gjør hva. Verksmesteren fordeler jobben og setter
sammen forberedelsessiden. Hver nisse har sin egen kilde og sine egne
verktøy, og vet bare det som står i oppdraget fra verksmesteren.
"""

from nisse import nisse
from verktoy import hent_saker, les_referater, sok_i_referater

historikknissen = {
    "navn": "historikknissen",
    "ikon": "📜",
    "system": """Du er historikknissen. Du leser møtereferatene og finner det som er sagt om kunden og prosjektet.

- Start med listen over referater, og les de som gjelder oppdraget i sin helhet. Søket gir bare enkeltavsnitt.
- Finn hva som er diskutert, besluttet og lovet, av hvem og når. Et løfte står sjelden som et punkt. Det står i teksten, som «det fikser vi til neste sprint».
- Oppgi hvert funn med referatets id og dato, og om det var et kundemøte eller et internt møte.
- Du har bare referatene. Om noe faktisk er levert, er ikke din jobb å avgjøre, så ikke gjett.
- Sier referatene ingenting om noe du blir spurt om, si det.""",
    "verktøy": [les_referater, sok_i_referater],
}

# TODO: Saksnissen finner sakene for kunden i saksverktøyet: hva som er åpent,
# hva som er løst, og hva som har skjedd siden sist. Skriv system-prompten
# (se historikknissen for mønsteret), og implementer hent_saker i verktoy.py.
# Så lenge system er None, er nissen en stub og sendes ikke til verksmesteren.
saksnissen = {
    "navn": "saksnissen",
    "ikon": "🔨",
    "system": None,
    "verktøy": [hent_saker],
}

verksmester = {
    "navn": "verksmesteren",
    "ikon": "🎅",
    "system": """Du er verksmester i forberedelsesverkstedet. I dag er torsdag 10. desember 2026. Brukeren skal snart i møte med en kunde og trenger én side å lese før møtet.

- Gi nissene hver sin del av jobben. De har ikke sett noe av det du har sett, så oppdraget må si hvilken kunde, hvilket tema, hvilken periode og hva du vil ha tilbake.
- Sett sammen én side: bakgrunn, åpne punkter og forslag til agenda for møtet.
- Ta bare med det nissene faktisk fant, og si hvor det kommer fra. Er du usikker, si det.
- Kort og konkret, på norsk. Siden skal kunne leses på fem minutter.""",
    "verktøy": [
        nisse(
            "spor_historikknissen",
            "Leser møtereferatene: hva som er diskutert, besluttet og lovet, og når. Gi den kunden, temaet og hva du vil ha tilbake.",
            **historikknissen,
        ),
        nisse(
            "spor_saksnissen",
            "Finner sakene i saksverktøyet: hva som er åpent, i arbeid og løst. Gi den kunden og hva du lurer på.",
            **saksnissen,
        ),
    ],
}

eksempel_oppgave = (
    "Jeg har møte med Glitreheim Fjernvarme klokken 14 i dag. Temaet er status på kundeportalen og planen for 2027. "
    "Lag forberedelsessiden."
)
