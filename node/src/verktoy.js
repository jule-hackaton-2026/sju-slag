// Verktøyene nissene i forberedelsesverkstedet har. Et verktøy er en
// definisjon (det modellen ser) og en kjør-funksjon (det som faktisk skjer).
// kjør: null betyr stub, og da sendes verktøyet ikke til modellen.
import fs from 'node:fs';
import path from 'node:path';

const DATA = path.join(import.meta.dirname, '..', '..', 'data');
const REFERATER = path.join(DATA, 'referater');

// Et referat er markdown med frontmatter øverst: nøkkel: verdi mellom to ---.
function lesReferat(fil) {
  const rå = fs.readFileSync(path.join(REFERATER, fil), 'utf8').replace(/\r\n/g, '\n');
  const m = rå.match(/^---\n([\s\S]*?)\n---\n([\s\S]*)$/);
  if (!m) throw new Error(`${fil} mangler frontmatter.`);
  const felt = {};
  for (const linje of m[1].split('\n')) {
    const i = linje.indexOf(':');
    if (i > 0) felt[linje.slice(0, i).trim()] = linje.slice(i + 1).trim();
  }
  return {
    id: felt.id,
    dato: felt.dato,
    kunde: felt.kunde,
    type: felt.type,
    tittel: felt.tittel,
    deltakere: (felt.deltakere ?? '').split(',').map((d) => d.trim()).filter(Boolean),
    tekst: m[2].trim(),
  };
}

// Alle referatene, eldste først.
function alleReferater() {
  return fs
    .readdirSync(REFERATER)
    .filter((f) => f.endsWith('.md'))
    .map(lesReferat)
    .sort((a, b) => (a.dato < b.dato ? -1 : a.dato > b.dato ? 1 : a.id < b.id ? -1 : 1));
}

// Godtar hele kundenavnet eller en del av det (Fjellbekk). Uten kunde: alle referatene.
function forKunde(alle, kunde) {
  const s = String(kunde ?? '').trim().toLowerCase();
  if (!s) return alle;
  const treff = alle.filter((r) => r.kunde.toLowerCase().includes(s));
  if (!treff.length) {
    const kunder = [...new Set(alle.map((r) => r.kunde))].join(', ');
    throw new Error(`Fant ingen referater for kunden «${kunde}». Kundene i referatene er: ${kunder}`);
  }
  return treff;
}

export const lesReferater = {
  definisjon: {
    name: 'les_referater',
    description:
      'Leser møtereferatene, fra kundemøter og interne møter, for alle kundene våre. ' +
      'Uten referat: en liste med id, dato, kunde, type, tittel og deltakere, eldste først. ' +
      'Med referat (id eller dato): hele referatet med teksten. Med kunde: bare referatene for den kunden.',
    input_schema: {
      type: 'object',
      properties: {
        referat: { type: 'string', description: 'Id (R03) eller dato (2026-05-07).' },
        kunde: { type: 'string', description: 'Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle kundene.' },
      },
    },
  },
  kjør: async ({ referat, kunde } = {}) => {
    const alle = forKunde(alleReferater(), kunde);
    if (!referat) return alle.map(({ tekst, ...resten }) => resten);
    const s = String(referat).trim().toLowerCase();
    const treff = alle.find((r) => r.id.toLowerCase() === s || r.dato === s);
    if (!treff) {
      const liste = alle.map((r) => `${r.id} (${r.dato})`).join(', ');
      throw new Error(`Fant ikke referatet «${referat}». Referatene er: ${liste}`);
    }
    return treff;
  },
};

export const sokIReferater = {
  definisjon: {
    name: 'sok_i_referater',
    description:
      'Søker etter ord i alle møtereferatene. Gir avsnittene der alle ordene finnes, med id, dato, kunde og type på referatet. ' +
      'Med kunde: bare den kundens referater. Søket ser ikke sammenhengen rundt, så les referatet med les_referater når du har funnet det.',
    input_schema: {
      type: 'object',
      properties: {
        sok: { type: 'string', description: 'Ett eller flere ord, f.eks. «budsjett» eller «go-live dato».' },
        kunde: { type: 'string', description: 'Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle kundene.' },
      },
      required: ['sok'],
    },
  },
  kjør: async ({ sok, kunde } = {}) => {
    const ordene = String(sok ?? '').trim().toLowerCase().split(/\s+/).filter(Boolean);
    if (!ordene.length) throw new Error('Si hva du vil søke etter, f.eks. «budsjett».');
    const resultat = [];
    for (const r of forKunde(alleReferater(), kunde)) {
      const avsnitt = r.tekst
        .split('\n')
        .map((l) => l.trim())
        .filter((l) => l && ordene.every((o) => l.toLowerCase().includes(o)));
      if (avsnitt.length) resultat.push({ id: r.id, dato: r.dato, kunde: r.kunde, type: r.type, tittel: r.tittel, treff: avsnitt });
    }
    if (!resultat.length) {
      return `Ingen treff på «${sok}» i referatene. Prøv et annet ord, eller les_referater for å se alle.`;
    }
    return resultat;
  },
};

export const hentSaker = {
  definisjon: {
    name: 'hent_saker',
    description:
      'Henter saker fra saksverktøyet, med status, datoer, ansvarlig og kommentarer. ' +
      'Filtrer på kunde og status. Status er en av: åpen, i arbeid, venter på kunde, løst, avvist.',
    input_schema: {
      type: 'object',
      properties: {
        kunde: { type: 'string', description: 'Kundens navn, f.eks. «Glitreheim Fjernvarme AS».' },
        status: { type: 'string', description: 'En av: åpen, i arbeid, venter på kunde, løst, avvist.' },
      },
    },
  },
  // TODO: Les data/saker.json og returner sakene som passer kunde og status.
  // Begge er valgfrie. Ukjent status: kast en Error med de gyldige verdiene,
  // så modellen kan prøve igjen.
  kjør: null,
};

export const lesLeveranseplan = {
  definisjon: {
    name: 'les_leveranseplan',
    description:
      'Leser leveranseplanene: milepælene med planlagt dato, status og hva som inngår. Det finnes én plan per kunde. ' +
      'Uten kunde: alle planene. Med kunde: bare den kundens plan. Milepælene er nummerert per plan (M1, M2 ...), ' +
      'så send med kunde når du spør etter en milepæl.',
    input_schema: {
      type: 'object',
      properties: {
        kunde: { type: 'string', description: 'Kundens navn eller en del av det, f.eks. «Glitreheim». Utelat for alle planene.' },
        milepael: { type: 'string', description: 'Id på milepælen, f.eks. M2.' },
      },
    },
  },
  // TODO: Les data/leveranseplan.json, som er en liste med én plan per kunde.
  // Uten kunde: alle planene. Med kunde: planen der kunden matcher (hele navnet
  // eller en del av det), ellers en Error med kundene som finnes. Med milepael:
  // milepælen med den id-en. Uten kunde kan samme id finnes i flere planer, og
  // da skal feilen be om kunde. Finnes den ikke, en Error med gyldige id-er.
  kjør: null,
};
