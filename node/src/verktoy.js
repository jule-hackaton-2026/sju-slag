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

export const lesReferater = {
  definisjon: {
    name: 'les_referater',
    description:
      'Leser møtereferatene, fra kundemøter og interne møter. ' +
      'Uten referat: en liste med id, dato, type, tittel og deltakere, eldste først. ' +
      'Med referat (id eller dato): hele referatet med teksten.',
    input_schema: {
      type: 'object',
      properties: {
        referat: { type: 'string', description: 'Id (R03) eller dato (2026-05-07).' },
      },
    },
  },
  kjør: async ({ referat } = {}) => {
    const alle = alleReferater();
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
      'Søker etter ord i alle møtereferatene. Gir avsnittene der alle ordene finnes, med id, dato og type på referatet. ' +
      'Søket ser ikke sammenhengen rundt, så les referatet med les_referater når du har funnet det.',
    input_schema: {
      type: 'object',
      properties: {
        sok: { type: 'string', description: 'Ett eller flere ord, f.eks. «budsjett» eller «go-live dato».' },
      },
      required: ['sok'],
    },
  },
  kjør: async ({ sok } = {}) => {
    const ordene = String(sok ?? '').trim().toLowerCase().split(/\s+/).filter(Boolean);
    if (!ordene.length) throw new Error('Si hva du vil søke etter, f.eks. «budsjett».');
    const resultat = [];
    for (const r of alleReferater()) {
      const avsnitt = r.tekst
        .split('\n')
        .map((l) => l.trim())
        .filter((l) => l && ordene.every((o) => l.toLowerCase().includes(o)));
      if (avsnitt.length) resultat.push({ id: r.id, dato: r.dato, type: r.type, tittel: r.tittel, treff: avsnitt });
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
      'Leser leveranseplanen for prosjektet: milepælene med planlagt dato, status og hva som inngår. ' +
      'Uten milepæl: hele planen.',
    input_schema: {
      type: 'object',
      properties: {
        milepael: { type: 'string', description: 'Id på milepælen, f.eks. M2.' },
      },
    },
  },
  // TODO: Les data/leveranseplan.json. Uten milepael: returner hele planen.
  // Med milepael: finn den med samme id, og kast en Error med gyldige id-er
  // hvis den ikke finnes.
  kjør: null,
};
