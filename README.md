# Tesla Charge Cost (titolo nell'app: Tesla Stats)

App Android nativa (Kotlin + Jetpack Compose) che calcola quanto è costato un viaggio in
Tesla Model 3 Standard a partire dai punti percentuale di batteria consumati.

## Come funziona

Si inserisce la percentuale consumata in un campo grande, leggibile a colpo d'occhio, e si sceglie la modalità:

- **Ricarica a casa**: `percentuale / 100 × capacità batteria (kWh) × tariffa (€/kWh)`.
  Restituisce energia consumata e costo del viaggio.
- **Colonnina pubblica**: si inserisce l'importo pagato e i punti percentuale usati; l'app calcola
  il costo effettivo al kWh e il costo per punto percentuale.

Batteria consumata e **km percorsi** sono obbligatori e stanno affiancati in due caselle LCD. Il costo del viaggio compare a rulli, come la pompa di benzina, in basso a destra sotto l'immagine, e scorre con la pagina; l'app calcola anche il consumo
medio (Wh/km e kWh/100 km) e il costo al km e ogni 100 km.

## Storico

Il pulsante **Salva consumo** registra il calcolo corrente (data e ora, modalità, percentuale, kWh, costo,
km). La schermata **Storico** mostra un riepilogo (totali e medie) e l'elenco dei viaggi, dal più recente,
con la possibilità di eliminarli. I dati restano solo sul dispositivo. Ogni record conserva la capacità batteria
e il prezzo dell'energia usati, quindi non cambia se modifichi poi le impostazioni.

## Impostazioni

Modificabili dall'app e salvate in locale sul dispositivo (DataStore, nessun backend):

| Parametro | Predefinito |
|---|---|
| Tariffa ricarica a casa | 0,25 €/kWh |
| Capacità utile batteria | 60,5 kWh (Model 3 Standard) |
| Immagine di sfondo | immagine inclusa nell'app, sostituibile con una foto a scelta |

La capacità è una stima: Tesla non pubblica ufficialmente il dato, quindi è modificabile.

## Aspetto

Interfaccia futuristica a tema scuro con accento grigio chiaro. L'auto è l'immagine di sfondo della schermata principale
(sostituibile dalle impostazioni). Solo il titolo è rosso, nel font TESLA, con un leggero bagliore e adattato alla larghezza
dello schermo; tutto il testo usa Exo 2. I pulsanti sono icone con leggero effetto 3D (faccia sfumata, spessore,
abbassamento al tocco) e il selettore casa/colonnina ha un cursore che scorre da un lato all'altro. I punti percentuale
sono mostrati in una casella 3D con alone luminoso, con font LCD a 7 segmenti e segmenti spenti sullo sfondo.

## Crediti

- Font **Orbitron** (Matt McInerney) e **Rajdhani** (Indian Type Foundry), licenza SIL OFL 1.1 (`licenses/Orbitron-OFL.txt`, `licenses/Rajdhani-OFL.txt`).
- Font **Exo 2** (Natanael Gama), licenza SIL Open Font License 1.1 (vedi `licenses/Exo2-OFL.txt`).
- Font del titolo **TESLA**, licenza Creative Commons BY-NC-SA: solo uso non commerciale.
- Font LCD **DSEG7 Classic** di keshikan, licenza SIL Open Font License 1.1 (vedi `licenses/DSEG-LICENSE.txt`).
- L'immagine di intestazione è stata fornita dall'autore dell'app. Se non è tua, sostituiscila prima di
  rendere pubblico il repository.

## Build

Servono Android Studio (o JDK 17 + Android SDK) e Gradle 8.7 o superiore.

```bash
gradle assembleDebug          # genera l'APK debug
gradle testDebugUnitTest      # esegue i test
```

Aprendo la cartella con Android Studio, il wrapper Gradle viene generato automaticamente.
Il workflow `.github/workflows/android.yml` compila e testa a ogni push, pubblica l'APK nella Release `latest`
e lo carica come artefatto.

## Widget del fotovoltaico

Oltre ai widget della Tesla, in Home › Widget › Tesla Charge Cost ci sono due widget per gli impianti **CASA 22** e **CASA M&G**
(stessa chiave e stesso indirizzo del sito, nessuna impostazione in più):

- **Fotovoltaico · Batteria e produzione** (4 x 2): carica della batteria e produzione attuale dei due impianti.
- **Fotovoltaico · Dettaglio impianti** (4 x 4): per impianto batteria, solare, casa, rete (prelievo o immissione), batteria in carica o scarica,
  produzione di oggi, curva della giornata, produzione di ieri e del mese.

Per ciascun impianto ci sono anche due widget singoli, con una palazzina a tre piani che li rende riconoscibili anche nell'anteprima
(CASA M&G = secondo e terzo piano accesi, CASA 22 = primo piano acceso):

- **CASA M&G · Riga** e **CASA 22 · Riga** (4 x 1): nome e produzione di oggi, carica, solare, casa e rete.
- **CASA M&G · Compatto** e **CASA 22 · Compatto** (2 x 1): carica della batteria con freccia in carica/in scarica e produzione attuale.

I dati arrivano da `api/fv-widget.php` del sito (lettura ZCS al massimo una volta al minuto) e si aggiornano ogni 5 minuti insieme a quelli della Tesla.
Se i dati ZCS sul sito sono fermi da più di 15 minuti, il widget lo segnala in rosso.

## Aggiornare l'app sovrapponendo l'APK

Android accetta un aggiornamento solo se l'APK nuovo ha lo stesso nome pacchetto, la **stessa chiave di firma**
e un `versionCode` più alto. Il `versionCode` è il numero della build su GitHub Actions e cresce da solo.
La chiave di firma va impostata una volta nei secret del repository (Settings, Secrets and variables, Actions):

| Secret | Contenuto |
|---|---|
| `KEYSTORE_B64` | il file `.jks` codificato in base64 |
| `KEYSTORE_PASSWORD` | password del keystore (e della chiave) |

L'alias della chiave è `teslachargecost` e sta nel workflow. Conserva una copia della chiave: senza,
i nuovi APK non potranno aggiornare quelli già installati.

**Controllo degli aggiornamenti**: ogni volta che l'app si apre o torna in primo piano legge la Release `latest`
(build nel titolo, «ultima build N») e, se è più nuova di quella installata, propone *Aggiorna*: scarica l'APK e avvia
l'installazione di Android (la prima volta chiede il permesso di installare app). Con *Più tardi* la stessa build
non viene riproposta finché l'app resta aperta.

## Struttura

```
app/src/main/java/com/marcofabbrini/teslachargecost/
├── MainActivity.kt
├── data/   TripCalculator.kt, SettingsRepository.kt, TripRepository.kt, TripRecord.kt, HistoryStats.kt
└── ui/     HomeScreen.kt, HistoryScreen.kt, SettingsScreen.kt, Header.kt, Neon.kt, theme/
```

## Idee future

- Integrazione con il progetto 3DKnife
- Grafici dell'andamento dei consumi
- Esportazione dello storico (CSV)

## Widget per la schermata Home

Tre widget leggono lo stato della Tesla da marcofabbrini.com (dati inviati da Home Assistant):

- **Tesla · Batteria** (3×1): batteria con percentuale e limite sotto, autonomia, stato della ricarica, chiusura.
- **Tesla · Stato auto** (4×4): batteria a sinistra; Tesla, chiusura, temperature e ora a destra; auto al centro; pressioni delle gomme in fondo.

La grafica segue la sezione Auto di marcofabbrini.com (`MF.batteriaSvg`): batteria con involucro bianco (rosso sotto il 20%),
dieci tacche da 10% colorate per fascia (rosso fino al 20%, arancione fino al 50%, giallo fino all'80%, verde oltre), fulmine acceso
in ricarica, percentuale luminosa centrata sotto e didascalia in maiuscolo («limite 80%», «in carica · limite 80%»).
Font: Encode Sans Expanded, come sul sito. La stessa batteria si usa nei widget del fotovoltaico.

- **Tesla · Costo ricarica** (4×2, si può ridurre a 4×1): costo dell'ultima ricarica di casa, o di quella in corso («finora»), energia
  alla presa divisa tra **rete** (a prezzo della «quota consumi» dell'ultima bolletta della luce) e **sole/batteria di casa**
  (a 0,047 €/kWh, quanto pagherebbero quell'energia immessa in rete), con il totale del mese. Il calcolo lo fa il sito con i dati
  che Home Assistant misura minuto per minuto (pacchetto `tesla_costo_ricarica.yaml` di marcofabbrini.com).
  L'elenco delle ultime 30 ricariche è anche nella schermata **Storico** dell'app.

Collegamento: sul sito apri *Auto › Tesla › Tecnica › Collegamento › Chiave per l'app Android*, poi incolla la chiave in
*Impostazioni › Widget* nell'app. I widget si aggiornano da soli ogni 5 minuti (a schermo acceso) e quando li tocchi; in Impostazioni › Widget conviene togliere l'app dal risparmio batteria.
