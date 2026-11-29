# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Chiunque scarichi l'app dalle Releases di GitHub: persone che hanno già le proprie playlist M3U/M3U8 o un pannello Xtream e vogliono guardarle sulla TV dal divano, usando solo il telecomando. Il riferimento hardware è la Xiaomi TV Stick, un dispositivo economico con poca memoria e un telecomando senza tasti di avanzamento veloce.

## Product Purpose

Prism Player è un lettore multimediale autonomo che apre le playlist dell'utente (live, film, serie) e le rende navigabili e piacevoli da guardare sulla TV. Non fornisce contenuti: legge solo le liste che l'utente aggiunge. Successo significa che anche una lista enorme si apre e si scorre in modo fluido su una TV Stick economica, e che ogni azione richiede poche pressioni del telecomando.

## Positioning

Secondo l'autore, rispetto ai lettori provati il vantaggio è l'insieme di queste cose:
- liste fino a 300.000 voci gestite con un database locale (lettura a pagine, ricerca indicizzata);
- un'esperienza curata in ogni dettaglio: interfaccia Glass, splash del prisma, suoni e transizioni;
- un uso facile col telecomando, con l'abbinamento dal telefono tramite QR;
- aggiornamenti firmati e verificati e nessun dato inviato al fornitore delle liste.

## Operating Context

- Uso in salotto, a distanza dalla TV, con il telecomando: frecce, OK e Indietro. Il cursore si muove tra le sezioni in modo naturale e torna dove era al rientro.
- Le playlist si aggiungono con la tastiera della TV o dal telefono, inquadrando un QR (server di abbinamento locale).
- Gli aggiornamenti arrivano dalle Releases di GitHub, verificati con SHA-256 e firma prima dell'installazione.
- Lingue dell'interfaccia: italiano, inglese, francese.

## Capabilities and Constraints

- Funzioni e comandi del telecomando sono descritti in `README.md`; il design attuale (Glass, splash, transizioni) è in `docs/DESIGN.md`.
- Stack: Kotlin, Jetpack Compose e Compose for TV (`tv-material`), AndroidX Media3, minSdk 23, targetSdk 35.
- Verifica: la CI esegue test unitari, lint e `assembleDebug`. Non esistono test strumentati né test dell'interfaccia: grafica, suoni, telecomando e fluidità si provano solo a mano sulla Xiaomi TV Stick.
- La versione è mostrata in basso su ogni pagina.
- Solo flussi http/https (niente RTSP né RTMP).
- Suoni d'interfaccia leggeri e disattivabili, mai durante la riproduzione.
- Aperto: l'autore vuole che l'app funzioni "ovunque", ma oggi il manifest richiede `android.software.leanback` (solo TV). Il supporto a telefoni e tablet (uso touch, layout dedicati) non è ancora deciso né progettato.
- Aperto: nel repository manca un file `LICENSE`, che va scelto prima della distribuzione pubblica.

## Brand Commitments

- Nome: Prism Player, firmato "Built by Red-74".
- Identità legata al prisma: il raggio bianco che si scompone nei colori dello spettro (splash d'apertura) e il buco nero all'uscita.
- Font Figtree e Noto Symbols (licenze OFL in `docs/licenses/`).
- Musica di apertura, chiusura e suoni dell'interfaccia originali, sintetizzati per il progetto.

## Evidence on Hand

- Foto della Via Lattea: ESO/S. Brunier, licenza CC BY 4.0 (`res/drawable-nodpi/galaxy_bg.jpg`), con attribuzione nel README.
- Test unitari in `app/src/test/`.
- Assenti: numero di utenti, recensioni, testimonianze, benchmark misurati sul dispositivo (i tempi con 250.000 voci sono ancora da misurare). Non vanno inventati.

## Product Principles

1. Il telecomando prima di tutto: ogni schermata si usa con frecce, OK e Indietro, con poche pressioni e un focus sempre chiaro.
2. Fluido anche su hardware economico: le liste enormi non devono mai bloccare l'interfaccia.
3. Cura dell'esperienza senza intralciare la visione: effetti e suoni restano fuori dal player.
4. Fiducia: aggiornamenti verificati, nessun dato al fornitore delle liste, dati di visione salvati solo sulla TV.
5. Solo i contenuti dell'utente: l'app non fornisce né suggerisce fonti.

## Accessibility & Inclusion

- Testo leggibile a distanza di 3 metri e focus visibile su ogni elemento selezionabile.
- Gli stati delle playlist sono indicati con colore e testo (numero di voci, motivo dell'errore), mai solo col colore.
- Suoni disattivabili; tre lingue dell'interfaccia (IT, EN, FR).
