// Verktøyene nissene i forberedelsesverkstedet har. Et verktøy er en
// definisjon (det modellen ser) og en kjør-funksjon (det som faktisk skjer).
// Kjor == nil betyr stub, og da sendes verktøyet ikke til modellen.
package main

import (
	"context"
	"fmt"
	"os"
	"path/filepath"
	"regexp"
	"sort"
	"strings"

	"nisseverksted/agent"
)

var (
	data      = filepath.Join(agent.Rot, "data")
	referater = filepath.Join(data, "referater")
)

var frontmatter = regexp.MustCompile(`(?s)\A---\n(.*?)\n---\n(.*)\z`)

// Et referat er markdown med frontmatter øverst: nøkkel: verdi mellom to ---.
func lesReferat(fil string) (*agent.Obj, error) {
	b, err := os.ReadFile(filepath.Join(referater, fil))
	if err != nil {
		return nil, err
	}
	rå := strings.ReplaceAll(string(b), "\r\n", "\n")
	m := frontmatter.FindStringSubmatch(rå)
	if m == nil {
		return nil, fmt.Errorf("%s mangler frontmatter.", fil)
	}
	felt := map[string]string{}
	for _, linje := range strings.Split(m[1], "\n") {
		if i := strings.Index(linje, ":"); i > 0 {
			felt[strings.TrimSpace(linje[:i])] = strings.TrimSpace(linje[i+1:])
		}
	}
	r := agent.NyObj()
	// Felt som mangler, blir borte, som undefined i JSON.stringify.
	for _, n := range []string{"id", "dato", "kunde", "type", "tittel"} {
		if v, ok := felt[n]; ok {
			r.Sett(n, v)
		}
	}
	deltakere := []any{}
	for _, d := range strings.Split(felt["deltakere"], ",") {
		if d = strings.TrimSpace(d); d != "" {
			deltakere = append(deltakere, d)
		}
	}
	r.Sett("deltakere", deltakere)
	r.Sett("tekst", strings.TrimSpace(m[2]))
	return r, nil
}

// Alle referatene, eldste først.
func alleReferater() ([]*agent.Obj, error) {
	filer, err := os.ReadDir(referater)
	if err != nil {
		return nil, err
	}
	alle := []*agent.Obj{}
	for _, f := range filer {
		if !strings.HasSuffix(f.Name(), ".md") {
			continue
		}
		r, err := lesReferat(f.Name())
		if err != nil {
			return nil, err
		}
		alle = append(alle, r)
	}
	sort.SliceStable(alle, func(i, j int) bool {
		a, b := alle[i], alle[j]
		if a.Tekst("dato") != b.Tekst("dato") {
			return a.Tekst("dato") < b.Tekst("dato")
		}
		return a.Tekst("id") < b.Tekst("id")
	})
	return alle, nil
}

// Godtar hele kundenavnet eller en del av det (Fjellbekk). Uten kunde: alle referatene.
func forKunde(alle []*agent.Obj, kunde string) ([]*agent.Obj, error) {
	s := strings.ToLower(strings.TrimSpace(kunde))
	if s == "" {
		return alle, nil
	}
	treff := []*agent.Obj{}
	for _, r := range alle {
		if strings.Contains(strings.ToLower(r.Tekst("kunde")), s) {
			treff = append(treff, r)
		}
	}
	if len(treff) == 0 {
		var kunder []string
		sett := map[string]bool{}
		for _, r := range alle {
			if k := r.Tekst("kunde"); !sett[k] {
				sett[k] = true
				kunder = append(kunder, k)
			}
		}
		return nil, fmt.Errorf("Fant ingen referater for kunden «%s». Kundene i referatene er: %s", kunde, strings.Join(kunder, ", "))
	}
	return treff, nil
}

var lesReferater = agent.Verktoy{
	Navn: "les_referater",
	Beskrivelse: "Leser møtereferatene, fra kundemøter og interne møter, for alle kundene våre. " +
		"Uten referat: en liste med id, dato, kunde, type, tittel og deltakere, eldste først. " +
		"Med referat (id eller dato): hele referatet med teksten. Med kunde: bare referatene for den kunden.",
	Skjema: `{
  "type": "object",
  "properties": {
    "referat": { "type": "string", "description": "Id (R03) eller dato (2026-05-07)." },
    "kunde": { "type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle kundene." }
  }
}`,
	Kjor: func(ctx context.Context, inn agent.Inndata) (any, error) {
		alle, err := alleReferater()
		if err != nil {
			return nil, err
		}
		alle, err = forKunde(alle, inn.Tekst("kunde"))
		if err != nil {
			return nil, err
		}
		referat := inn.Tekst("referat")
		if referat == "" {
			liste := []*agent.Obj{}
			for _, r := range alle {
				uten := r.Kopi()
				uten.Fjern("tekst")
				liste = append(liste, uten)
			}
			return liste, nil
		}
		s := strings.ToLower(strings.TrimSpace(referat))
		var navn []string
		for _, r := range alle {
			if strings.ToLower(r.Tekst("id")) == s || r.Tekst("dato") == s {
				return r, nil
			}
			navn = append(navn, fmt.Sprintf("%s (%s)", r.Tekst("id"), r.Tekst("dato")))
		}
		return nil, fmt.Errorf("Fant ikke referatet «%s». Referatene er: %s", referat, strings.Join(navn, ", "))
	},
}

var sokIReferater = agent.Verktoy{
	Navn: "sok_i_referater",
	Beskrivelse: "Søker etter ord i alle møtereferatene. Gir avsnittene der alle ordene finnes, med id, dato, kunde og type på referatet. " +
		"Med kunde: bare den kundens referater. Søket ser ikke sammenhengen rundt, så les referatet med les_referater når du har funnet det.",
	Skjema: `{
  "type": "object",
  "properties": {
    "sok": { "type": "string", "description": "Ett eller flere ord, f.eks. «budsjett» eller «go-live dato»." },
    "kunde": { "type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle kundene." }
  },
  "required": ["sok"]
}`,
	Kjor: func(ctx context.Context, inn agent.Inndata) (any, error) {
		sok := inn.Tekst("sok")
		ordene := strings.Fields(strings.ToLower(strings.TrimSpace(sok)))
		if len(ordene) == 0 {
			return nil, fmt.Errorf("Si hva du vil søke etter, f.eks. «budsjett».")
		}
		alle, err := alleReferater()
		if err != nil {
			return nil, err
		}
		alle, err = forKunde(alle, inn.Tekst("kunde"))
		if err != nil {
			return nil, err
		}
		resultat := []*agent.Obj{}
		for _, r := range alle {
			avsnitt := []any{}
			for _, l := range strings.Split(r.Tekst("tekst"), "\n") {
				l = strings.TrimSpace(l)
				if l == "" {
					continue
				}
				alleFinnes := true
				for _, o := range ordene {
					if !strings.Contains(strings.ToLower(l), o) {
						alleFinnes = false
						break
					}
				}
				if alleFinnes {
					avsnitt = append(avsnitt, l)
				}
			}
			if len(avsnitt) > 0 {
				resultat = append(resultat, agent.NyObj("id", r.Hent("id"), "dato", r.Hent("dato"), "kunde", r.Hent("kunde"), "type", r.Hent("type"), "tittel", r.Hent("tittel"), "treff", avsnitt))
			}
		}
		if len(resultat) == 0 {
			return fmt.Sprintf("Ingen treff på «%s» i referatene. Prøv et annet ord, eller les_referater for å se alle.", sok), nil
		}
		return resultat, nil
	},
}

var hentSaker = agent.Verktoy{
	Navn: "hent_saker",
	Beskrivelse: "Henter saker fra saksverktøyet, med status, datoer, ansvarlig og kommentarer. " +
		"Filtrer på kunde og status. Status er en av: åpen, i arbeid, venter på kunde, løst, avvist.",
	Skjema: `{
  "type": "object",
  "properties": {
    "kunde": { "type": "string", "description": "Kundens navn, f.eks. «Glitreheim Fjernvarme AS»." },
    "status": { "type": "string", "description": "En av: åpen, i arbeid, venter på kunde, løst, avvist." }
  }
}`,
	// TODO: Les data/saker.json (agent.LesListe) og returner sakene som passer
	// kunde og status. Begge er valgfrie. Ukjent status: returner en error med de
	// gyldige verdiene, så modellen kan prøve igjen.
	Kjor: nil,
}

var lesLeveranseplan = agent.Verktoy{
	Navn: "les_leveranseplan",
	Beskrivelse: "Leser leveranseplanene: milepælene med planlagt dato, status og hva som inngår. Det finnes én plan per kunde. " +
		"Uten kunde: alle planene. Med kunde: bare den kundens plan. Milepælene er nummerert per plan (M1, M2 ...), " +
		"så send med kunde når du spør etter en milepæl.",
	Skjema: `{
  "type": "object",
  "properties": {
    "kunde": { "type": "string", "description": "Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle planene." },
    "milepael": { "type": "string", "description": "Id på milepælen, f.eks. M2." }
  }
}`,
	// TODO: Les data/leveranseplan.json (agent.LesListe), som er en liste med én
	// plan per kunde. Uten kunde: alle planene. Med kunde: planen der kunden
	// matcher (hele navnet eller en del av det), ellers en error med kundene som
	// finnes. Med milepael: milepælen med den id-en. Uten kunde kan samme id
	// finnes i flere planer, og da skal feilen be om kunde. Finnes den ikke, en
	// error med gyldige id-er.
	Kjor: nil,
}
