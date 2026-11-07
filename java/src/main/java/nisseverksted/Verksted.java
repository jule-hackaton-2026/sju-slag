package nisseverksted;

import static nisseverksted.Nisse.nisse;
import static nisseverksted.Verktoyene.hentSaker;
import static nisseverksted.Verktoyene.lesReferater;
import static nisseverksted.Verktoyene.sokIReferater;

import java.util.List;

/**
 * Verkstedet: hvem som gjør hva. Verksmesteren fordeler jobben og setter
 * sammen forberedelsessiden. Hver nisse har sin egen kilde og sine egne
 * verktøy, og vet bare det som står i oppdraget fra verksmesteren.
 */
final class Verksted {
    private Verksted() {}

    static final Oppsett historikknissen = new Oppsett(
            "historikknissen",
            "📜",
            """
            Du er historikknissen. Du leser møtereferatene og finner det som er sagt om kunden og prosjektet.

            - Start med listen over referater, og les de som gjelder oppdraget i sin helhet. Søket gir bare enkeltavsnitt.
            - Finn hva som er diskutert, besluttet og lovet, av hvem og når. Et løfte står sjelden som et punkt. Det står i teksten, som «det fikser vi til neste sprint».
            - Oppgi hvert funn med referatets id og dato, og om det var et kundemøte eller et internt møte.
            - Du har bare referatene. Om noe faktisk er levert, er ikke din jobb å avgjøre, så ikke gjett.
            - Sier referatene ingenting om noe du blir spurt om, si det.""",
            List.of(lesReferater, sokIReferater));

    // TODO: Saksnissen finner sakene for kunden i saksverktøyet: hva som er åpent,
    // hva som er løst, og hva som har skjedd siden sist. Skriv system-prompten
    // (se historikknissen for mønsteret), og implementer hent_saker i Verktoyene.java.
    // Så lenge system er null, er nissen en stub og sendes ikke til verksmesteren.
    static final Oppsett saksnissen = new Oppsett(
            "saksnissen",
            "🔨",
            null,
            List.of(hentSaker));

    static final Oppsett verksmester = new Oppsett(
            "verksmesteren",
            "🎅",
            """
            Du er verksmester i forberedelsesverkstedet. I dag er torsdag 10. desember 2026. Brukeren skal snart i møte med en kunde og trenger én side å lese før møtet.

            - Gi nissene hver sin del av jobben. De har ikke sett noe av det du har sett, så oppdraget må si hvilken kunde, hvilket tema, hvilken periode og hva du vil ha tilbake.
            - Sett sammen én side: bakgrunn, åpne punkter og forslag til agenda for møtet.
            - Ta bare med det nissene faktisk fant, og si hvor det kommer fra. Er du usikker, si det.
            - Kort og konkret, på norsk. Siden skal kunne leses på fem minutter.""",
            List.of(
                    nisse(
                            "spor_historikknissen",
                            "Leser møtereferatene: hva som er diskutert, besluttet og lovet, og når. Gi den kunden, temaet og hva du vil ha tilbake.",
                            historikknissen),
                    nisse(
                            "spor_saksnissen",
                            "Finner sakene i saksverktøyet: hva som er åpent, i arbeid og løst. Gi den kunden og hva du lurer på.",
                            saksnissen)));

    static final String eksempelOppgave =
            "Jeg har møte med Glitreheim Fjernvarme klokken 14 i dag. Temaet er status på kundeportalen og planen for 2027. Lag forberedelsessiden.";
}
