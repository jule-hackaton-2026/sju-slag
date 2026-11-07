package nisseverksted;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Verktøyene nissene i forberedelsesverkstedet har. Et verktøy er en
 * definisjon (det modellen ser) og en kjør-funksjon (det som faktisk skjer).
 * kjør = null betyr stub, og da sendes verktøyet ikke til modellen.
 */
final class Verktoyene {
    private Verktoyene() {}

    static final Path DATA = Miljo.ROT.resolve("data");
    static final Path REFERATER = DATA.resolve("referater");

    private static final Pattern FRONTMATTER = Pattern.compile("^---\n(.*?)\n---\n(.*)$", Pattern.DOTALL);

    // Et referat er markdown med frontmatter øverst: nøkkel: verdi mellom to ---.
    static Map<String, Object> lesReferat(Path fil) {
        String rå;
        try {
            rå = Files.readString(fil).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Matcher m = FRONTMATTER.matcher(rå);
        if (!m.matches()) throw new IllegalStateException(fil.getFileName() + " mangler frontmatter.");
        Map<String, String> felt = new LinkedHashMap<>();
        for (String linje : m.group(1).split("\n", -1)) {
            int i = linje.indexOf(':');
            if (i > 0) felt.put(linje.substring(0, i).strip(), linje.substring(i + 1).strip());
        }
        return Json.obj(
                "id", felt.get("id"),
                "dato", felt.get("dato"),
                "kunde", felt.get("kunde"),
                "type", felt.get("type"),
                "tittel", felt.get("tittel"),
                "deltakere", Arrays.stream(felt.getOrDefault("deltakere", "").split(",")).map(String::strip).filter(d -> !d.isEmpty()).toList(),
                "tekst", m.group(2).strip());
    }

    // Alle referatene, eldste først.
    static List<Map<String, Object>> alleReferater() {
        try (Stream<Path> filer = Files.list(REFERATER)) {
            return filer.filter(f -> f.getFileName().toString().endsWith(".md"))
                    .map(Verktoyene::lesReferat)
                    .sorted(Comparator.comparing((Map<String, Object> r) -> (String) r.get("dato")).thenComparing(r -> (String) r.get("id")))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Godtar hele kundenavnet eller en del av det (Fjellbekk). Uten kunde: alle referatene.
    static List<Map<String, Object>> forKunde(List<Map<String, Object>> alle, String kunde) {
        String s = kunde == null ? "" : kunde.strip().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return alle;
        List<Map<String, Object>> treff = alle.stream()
                .filter(r -> ((String) r.get("kunde")).toLowerCase(Locale.ROOT).contains(s))
                .toList();
        if (treff.isEmpty()) {
            String kunder = String.join(", ", alle.stream().map(r -> (String) r.get("kunde")).distinct().toList());
            throw new IllegalArgumentException("Fant ingen referater for kunden «" + kunde + "». Kundene i referatene er: " + kunder);
        }
        return treff;
    }

    static final Verktoy lesReferater = new Verktoy(
            "les_referater",
            "Leser møtereferatene, fra kundemøter og interne møter, for alle kundene våre. "
                    + "Uten referat: en liste med id, dato, kunde, type, tittel og deltakere, eldste først. "
                    + "Med referat (id eller dato): hele referatet med teksten. Med kunde: bare referatene for den kunden.",
            """
            {
              "type": "object",
              "properties": {
                "referat": { "type": "string", "description": "Id (R03) eller dato (2026-05-07)." },
                "kunde": { "type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle kundene." }
              }
            }""",
            inn -> {
                List<Map<String, Object>> alle = forKunde(alleReferater(), inn.tekst("kunde"));
                String referat = inn.tekst("referat");
                if (referat == null || referat.isEmpty()) {
                    return alle.stream().map(r -> {
                        Map<String, Object> utenTekst = new LinkedHashMap<>(r);
                        utenTekst.remove("tekst");
                        return utenTekst;
                    }).toList();
                }
                String s = referat.strip().toLowerCase(Locale.ROOT);
                return alle.stream()
                        .filter(r -> ((String) r.get("id")).toLowerCase(Locale.ROOT).equals(s) || r.get("dato").equals(s))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Fant ikke referatet «" + referat + "». Referatene er: "
                                + String.join(", ", alle.stream().map(r -> r.get("id") + " (" + r.get("dato") + ")").toList())));
            });

    static final Verktoy sokIReferater = new Verktoy(
            "sok_i_referater",
            "Søker etter ord i alle møtereferatene. Gir avsnittene der alle ordene finnes, med id, dato, kunde og type på referatet. "
                    + "Med kunde: bare den kundens referater. Søket ser ikke sammenhengen rundt, så les referatet med les_referater når du har funnet det.",
            """
            {
              "type": "object",
              "properties": {
                "sok": { "type": "string", "description": "Ett eller flere ord, f.eks. «budsjett» eller «go-live dato»." },
                "kunde": { "type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle kundene." }
              },
              "required": ["sok"]
            }""",
            inn -> {
                String sok = inn.tekst("sok", "");
                List<String> ordene = Arrays.stream(sok.strip().toLowerCase(Locale.ROOT).split("\\s+")).filter(o -> !o.isEmpty()).toList();
                if (ordene.isEmpty()) throw new IllegalArgumentException("Si hva du vil søke etter, f.eks. «budsjett».");
                List<Map<String, Object>> resultat = new ArrayList<>();
                for (Map<String, Object> r : forKunde(alleReferater(), inn.tekst("kunde"))) {
                    List<String> avsnitt = Arrays.stream(((String) r.get("tekst")).split("\n", -1))
                            .map(String::strip)
                            .filter(l -> !l.isEmpty() && ordene.stream().allMatch(o -> l.toLowerCase(Locale.ROOT).contains(o)))
                            .toList();
                    if (!avsnitt.isEmpty()) {
                        resultat.add(Json.obj("id", r.get("id"), "dato", r.get("dato"), "kunde", r.get("kunde"), "type", r.get("type"), "tittel", r.get("tittel"), "treff", avsnitt));
                    }
                }
                if (resultat.isEmpty()) {
                    return "Ingen treff på «" + sok + "» i referatene. Prøv et annet ord, eller les_referater for å se alle.";
                }
                return resultat;
            });

    static final Verktoy hentSaker = new Verktoy(
            "hent_saker",
            "Henter saker fra saksverktøyet, med status, datoer, ansvarlig og kommentarer. "
                    + "Filtrer på kunde og status. Status er en av: åpen, i arbeid, venter på kunde, løst, avvist.",
            """
            {
              "type": "object",
              "properties": {
                "kunde": { "type": "string", "description": "Kundens navn, f.eks. «Glitreheim Fjernvarme AS»." },
                "status": { "type": "string", "description": "En av: åpen, i arbeid, venter på kunde, løst, avvist." }
              }
            }""",
            // TODO: Les data/saker.json og returner sakene som passer kunde og status.
            // Begge er valgfrie. Ukjent status: kast en IllegalArgumentException med de
            // gyldige verdiene, så modellen kan prøve igjen.
            null);

    static final Verktoy lesLeveranseplan = new Verktoy(
            "les_leveranseplan",
            "Leser leveranseplanene: milepælene med planlagt dato, status og hva som inngår. Det finnes én plan per kunde. "
                    + "Uten kunde: alle planene. Med kunde: bare den kundens plan. Milepælene er nummerert per plan (M1, M2 ...), "
                    + "så send med kunde når du spør etter en milepæl.",
            """
            {
              "type": "object",
              "properties": {
                "kunde": { "type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle planene." },
                "milepael": { "type": "string", "description": "Id på milepælen, f.eks. M2." }
              }
            }""",
            // TODO: Les data/leveranseplan.json, som er en liste med én plan per kunde.
            // Uten kunde: alle planene. Med kunde: planen der kunden matcher (hele navnet
            // eller en del av det), ellers en IllegalArgumentException med kundene som
            // finnes. Med milepael: milepælen med den id-en. Uten kunde kan samme id finnes
            // i flere planer, og da skal feilen be om kunde. Finnes den ikke, en feil med
            // gyldige id-er.
            null);
}
