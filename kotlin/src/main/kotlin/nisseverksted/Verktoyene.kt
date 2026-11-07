// Verktøyene nissene i forberedelsesverkstedet har. Et verktøy er en
// definisjon (det modellen ser) og en kjør-funksjon (det som faktisk skjer).
// kjør = null betyr stub, og da sendes verktøyet ikke til modellen.
package nisseverksted

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

val DATA = Miljo.ROT.resolve("data")
val REFERATER = DATA.resolve("referater")

private val FRONTMATTER = Regex("""^---\n(.*?)\n---\n(.*)$""", RegexOption.DOT_MATCHES_ALL)

// Et referat er markdown med frontmatter øverst: nøkkel: verdi mellom to ---.
fun lesReferat(fil: Path): Map<String, Any?> {
    val rå = Files.readString(fil).replace("\r\n", "\n")
    val m = FRONTMATTER.matchEntire(rå) ?: throw IllegalStateException("${fil.name} mangler frontmatter.")
    val felt = m.groupValues[1].split("\n")
        .filter { it.indexOf(':') > 0 }
        .associate { it.substringBefore(":").trim() to it.substringAfter(":").trim() }
    return mapOf(
        "id" to felt["id"],
        "dato" to felt["dato"],
        "kunde" to felt["kunde"],
        "type" to felt["type"],
        "tittel" to felt["tittel"],
        "deltakere" to (felt["deltakere"] ?: "").split(",").map { it.trim() }.filter { it.isNotEmpty() },
        "tekst" to m.groupValues[2].trim(),
    )
}

// Alle referatene, eldste først.
fun alleReferater(): List<Map<String, Any?>> =
    REFERATER.listDirectoryEntries("*.md")
        .map(::lesReferat)
        .sortedWith(compareBy({ it["dato"] as String }, { it["id"] as String }))

// Godtar hele kundenavnet eller en del av det (Fjellbekk). Uten kunde: alle referatene.
fun forKunde(alle: List<Map<String, Any?>>, kunde: String?): List<Map<String, Any?>> {
    val s = (kunde ?: "").trim().lowercase()
    if (s.isEmpty()) return alle
    return alle.filter { (it["kunde"] as String).lowercase().contains(s) }.ifEmpty {
        val kunder = alle.map { it["kunde"] }.distinct().joinToString(", ")
        throw IllegalArgumentException("Fant ingen referater for kunden «$kunde». Kundene i referatene er: $kunder")
    }
}

val lesReferater = Verktoy(
    navn = "les_referater",
    beskrivelse = "Leser møtereferatene, fra kundemøter og interne møter, for alle kundene våre. " +
        "Uten referat: en liste med id, dato, kunde, type, tittel og deltakere, eldste først. " +
        "Med referat (id eller dato): hele referatet med teksten. Med kunde: bare referatene for den kunden.",
    skjema = """
    {
      "type": "object",
      "properties": {
        "referat": { "type": "string", "description": "Id (R03) eller dato (2026-05-07)." },
        "kunde": { "type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle kundene." }
      }
    }""",
) { inn ->
    val alle = forKunde(alleReferater(), inn.tekst("kunde"))
    val referat = inn.tekst("referat")
    if (referat.isNullOrEmpty()) return@Verktoy alle.map { it - "tekst" }
    val s = referat.trim().lowercase()
    alle.find { (it["id"] as String).lowercase() == s || it["dato"] == s }
        ?: throw IllegalArgumentException("Fant ikke referatet «$referat». Referatene er: ${alle.joinToString(", ") { "${it["id"]} (${it["dato"]})" }}")
}

val sokIReferater = Verktoy(
    navn = "sok_i_referater",
    beskrivelse = "Søker etter ord i alle møtereferatene. Gir avsnittene der alle ordene finnes, med id, dato, kunde og type på referatet. " +
        "Med kunde: bare den kundens referater. Søket ser ikke sammenhengen rundt, så les referatet med les_referater når du har funnet det.",
    skjema = """
    {
      "type": "object",
      "properties": {
        "sok": { "type": "string", "description": "Ett eller flere ord, f.eks. «budsjett» eller «go-live dato»." },
        "kunde": { "type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle kundene." }
      },
      "required": ["sok"]
    }""",
) { inn ->
    val sok = inn.tekst("sok") ?: ""
    val ordene = sok.trim().lowercase().split(Regex("""\s+""")).filter { it.isNotEmpty() }
    if (ordene.isEmpty()) throw IllegalArgumentException("Si hva du vil søke etter, f.eks. «budsjett».")
    val resultat = forKunde(alleReferater(), inn.tekst("kunde")).mapNotNull { r ->
        val avsnitt = (r["tekst"] as String).split("\n")
            .map { it.trim() }
            .filter { l -> l.isNotEmpty() && ordene.all { l.lowercase().contains(it) } }
        if (avsnitt.isEmpty()) null
        else mapOf("id" to r["id"], "dato" to r["dato"], "kunde" to r["kunde"], "type" to r["type"], "tittel" to r["tittel"], "treff" to avsnitt)
    }
    resultat.ifEmpty { "Ingen treff på «$sok» i referatene. Prøv et annet ord, eller les_referater for å se alle." }
}

val hentSaker = Verktoy(
    navn = "hent_saker",
    beskrivelse = "Henter saker fra saksverktøyet, med status, datoer, ansvarlig og kommentarer. " +
        "Filtrer på kunde og status. Status er en av: åpen, i arbeid, venter på kunde, løst, avvist.",
    skjema = """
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
    kjør = null,
)

val lesLeveranseplan = Verktoy(
    navn = "les_leveranseplan",
    beskrivelse = "Leser leveranseplanene: milepælene med planlagt dato, status og hva som inngår. Det finnes én plan per kunde. " +
        "Uten kunde: alle planene. Med kunde: bare den kundens plan. Milepælene er nummerert per plan (M1, M2 ...), " +
        "så send med kunde når du spør etter en milepæl.",
    skjema = """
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
    kjør = null,
)
