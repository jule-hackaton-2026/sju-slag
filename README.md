# 🍪 Sju slag

![Megakart over oppgaven](kart.jpg)

Det er torsdag 10. desember, og om en time skal du i møte med Glitreheim Fjernvarme. Sist du snakket med dem var i august. Det kunden husker, er hva vi lovet. Det sakene viser, er hva som faktisk er levert. Bygg verkstedet som leser referatene, sakene og leveranseplanen og setter sammen én side før møtet: bakgrunn, åpne punkter, lovet mot levert og forslag til agenda. Sju slag er tradisjon, tre holder.

Hele oppgaveteksten, med de tre nivåene, står på infosiden.

## Kom i gang

```bash
cp .env.example .env        # lim inn API-nøkkelen fra Nisserådet
```

```bash
cd node
npm install
npm run sjekk
npm start
npm start -- "Møte med Glitreheim Fjernvarme om fakturaarkivet"
```

```bash
cd python
pip install -r requirements.txt     # eller bruk uv run
python -m sjekk
python main.py
python main.py "Møte med Glitreheim Fjernvarme om fakturaarkivet"
```

Node 20.12 eller nyere, eller Python 3.10 eller nyere. Node og Python har samme navn på alt og leser de samme dataene, så et team kan ha nisser i hvert sitt språk.

## Hva ligger her

```
data/referater/          møtereferater fra mars til november, kundemøter og interne (alt oppdiktet)
data/saker.json          sakene fra saksverktøyet, med status og kommentarer
data/leveranseplan.json  milepælene i leveranseplanen
node/src/verksted.js     verksmesteren og nissene
node/src/verktoy.js      verktøyene på dataene
node/src/agent.js        agentløkken, nisse.js og sjekk.js som i verkstedet
python/                  det samme i Python
```

## Hva er ferdig

| | Ferdig | Stub |
|---|---|---|
| Nisser | 🎅 verksmesteren, 📜 historikknissen | 🔨 saksnissen |
| Verktøy | `les_referater`, `sok_i_referater` | `hent_saker`, `les_leveranseplan` |

Kjør det som det er, og verksmesteren bruker historikknissen alene. Det er under nivå 1: dere trenger minst to nisser med hver sin jobb. Første steg er saksnissen. Gi den en system-prompt og implementer `hent_saker`, så blir den med til verksmesteren av seg selv.

Leveransenissen og advokatnissen finnes ikke ennå. Dem bygger dere. `les_leveranseplan` er tenkt for leveransenissen.

## Lag en nisse

```js
const leveransenissen = {
  navn: 'leveransenissen',
  ikon: '🛷',
  system: 'Du er leveransenissen. Du leser leveranseplanen og ...',
  verktøy: [lesLeveranseplan],
};

// Legg den i verksmesterens verktøy:
nisse('spor_leveransenissen', 'Leser leveranseplanen: milepæler, datoer og hva som inngår. Gi den det du vil ha sjekket.', leveransenissen),
```

```python
nisse("spor_leveransenissen", "Leser leveranseplanen: milepæler, datoer og hva som inngår. Gi den det du vil ha sjekket.", **leveransenissen)
```

Nissen ser bare oppdraget. Skal den sjekke tre løfter, må de tre løftene stå i oppdraget.

## Tips

- Gi nissene hver sin kilde. Har alle alle verktøyene, har dere én agent med fire luer.
- Les hele svaret fra hver nisse i loggen før dere skylder på verksmesteren. Ofte var oppdraget for tynt.
- En påstand uten kilde er en påstand kunden kan ta deg på. Be nissene om id og dato.
- Hver agent stopper etter `MAX_ITERASJONER` runder (standard 10). `.env` committes aldri.
