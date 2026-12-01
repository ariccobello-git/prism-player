# Scheda di stile cinematico

Applicazione del linguaggio `studio-cinematico` (repository claude-ui-ux-studio) a Prism Player. Il marchio esistente vince: Glass notturno, prisma, Via Lattea, Figtree, accento `#7C9CFF`, regole di `docs/DESIGN.md`. Dalla skill arrivano metodo, composizione, numeri protagonisti e movimento.

| Voce | Scelta per Prism Player |
|---|---|
| **Soggetto** | Il contenuto che l'utente ha scelto: il film, la serie, il canale. Non l'app. |
| **Materia** | La locandina del contenuto, ingrandita a tutto schermo dietro la pagina e scurita da veli a gradiente (niente sfocatura: sulla TV Stick è troppo pesante). Senza locandina, l'artwork del prisma. |
| **Colori** | Non generati: restano i token di `PrismColors`. Il soggetto entra come tinta: la luce ambientale della locandina (`AmbientColor`) e la locandina stessa come materia. Un solo elemento luminoso: quello con il fuoco. |
| **Caratteri** | Figtree, una sola famiglia: titolo protagonista 52 sp bold, numeri protagonisti 34 sp leggeri con etichetta 15 sp, corpo 18 sp. |
| **Immagine protagonista** | La locandina nitida che "entra" a destra mentre la pagina si apre, davanti alla stessa locandina ingrandita e scura. |
| **Movimento** | Racconta l'apertura del contenuto: la materia si accende (dissolvenza), la locandina si ingrandisce fino al suo posto, il cursore è già su Riproduci. Solo scala e opacità, con le molle di `PrismSprings`. |
| **Voce** | Titolo pulito (senza etichette tecniche), numeri con etichette brevi: Voto, Durata, Anno. Stato sempre in parole ("Non disponibile"), mai solo colore. |

## Pilota

Scheda del film (`MovieDetail` in `ui/LibraryScreen.kt`). Se approvato, la stessa composizione si estende a episodio e serie.

## Vincoli rispettati

- Tela 1280×720 dp, margini di sicurezza 64/36 dp.
- Al massimo due livelli di vetro; nessun `Modifier.blur`.
- Testo leggibile a 3 metri: nessun testo sotto 15 sp, testo primario sopra la materia sempre su velo scuro.
- Telecomando: il cursore parte su Riproduci, l'ordine del fuoco resta quello di prima.
