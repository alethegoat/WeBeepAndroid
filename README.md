<div align="center">
  <img src="docs/icon.png" width="200" alt="WeBeep App Icon">
  
  # WeBeep Android
  
  **A native Android client for Politecnico di Milano's WeBeep (Moodle) platform.**
  
  [![CI](https://github.com/alethegoat/WeBeepAndroid/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/alethegoat/WeBeepAndroid/actions/workflows/ci.yml)
  [![Release](https://img.shields.io/github/v/release/alethegoat/WeBeepAndroid)](https://github.com/alethegoat/WeBeepAndroid/releases/latest)
  ![Kotlin](https://img.shields.io/badge/Kotlin-2.4-blue.svg?logo=kotlin)
  ![Android](https://img.shields.io/badge/Android-8.0+-green.svg?logo=android)
  ![Jetpack Compose](https://img.shields.io/badge/Compose-Material_3-4285F4.svg?logo=android)
  ![License](https://img.shields.io/github/license/alethegoat/WeBeepAndroid)
</div>

---

<div align="center">
  <a href="#-italiano">🇮🇹 Italiano</a> | <a href="#-english">🇬🇧 English</a> | <a href="PRIVACY.md">🔒 Privacy</a>
</div>

---

## 🇬🇧 English

WeBeep Android is a native application designed to make it easier for Politecnico di Milano students to access their courses on WeBeep. It's built with an **offline-first** approach, meaning you can open your study materials even when you don't have an internet connection.

<div align="center">
  <img src="docs/screenshots/dashboard-en.png" width="200" alt="Dashboard with the next deadline and the courses">
  <img src="docs/screenshots/course-en.png" width="200" alt="A course with its files and activities">
  <img src="docs/screenshots/deadlines-en.png" width="200" alt="Deadlines of every course">
  <img src="docs/screenshots/search-en.png" width="200" alt="Search in every course, dark theme">
  <br>
  <img src="docs/screenshots/tablet-en.png" width="800" alt="On a tablet, the course list beside the open course">
  <br>
  <sub>The names and courses in the screenshots are invented.</sub>
</div>

### Features

- **The whole course**: files, folders and links, and also assignments, quizzes, forums, pages and the other activities, which open in WeBeep. Subsections are shown where the teacher put them.
- **What's new**: one list of the files added or updated in every course in the last two months, day by day. A badge counts those you have not seen, on the dashboard, on each course and next to the file.
- **Deadlines**: the assignments and quizzes you still have to do in every course, the most urgent first, also offline. The dashboard shows what is due in the next two days, and a notification reminds you about a day before (you can choose three hours, both or none in Settings). Android can deliver a reminder some minutes late.
- **Favourites**: star a course and it comes first; the star is the same one you see on WeBeep.
- **Offline Support**: Courses, folders, and already-downloaded files (PDFs, images, audio and video included) stay on device for offline access, and PDFs reopen at the last page you read. The course list and each course say when they were last updated, tell you when a refresh fails or you are offline, and catch up when the connection returns.
- **Downloads**: they keep going when you close the app, resume after a lost connection, show their progress, can be cancelled and tell you when the teacher has published a new version. You can download a whole section or folder at once. Files stay until you delete them: Settings show the space they take, course by course, with a bar in the colours of the course covers.
- **Background Sync**: WorkManager periodically refreshes course contents (interval and a Wi-Fi-only option are in Settings). New files are indexed and notified, not auto-downloaded. Only courses with changes are downloaded again, with a full check every 12 hours, and opening the app does not check again within 30 minutes.
- **Notifications**: Alerts you only about files that were added or updated since the last sync (one notification per course, grouped). Files are notified even if you already opened the course in the app, and an unread notification accumulates new files instead of being replaced. Settings shows when the last check ran, has a "Check now" button that starts at once on any network, and says whether notifications are on. The app asks for the notification permission after sign-in, with an explanation. Tapping the notification opens the course.
- **In-app viewers**: PDF (`PdfRenderer`), video/audio (Media3), images, and code, plus open-with for other types. PDFs and images have a floating bar to zoom and, in PDFs, to go to a page.
- **Search**: Find files, folders, links and activities of every course by name, also offline, without minding accents or the order of the words. You can also filter the courses on the dashboard and the materials inside a course.
- **Tablets and foldables**: On a wide window the course list and the open course are side by side, and never under the hinge. Rotating or folding keeps the course open.
- **Polimi SSO**: Login on the official Politecnico page in your browser: in an Auth Tab where the browser has it, so that no other app can receive the answer, otherwise in a Custom Tab. The access token is stored encrypted (Tink AES-256-GCM, key wrapped by Android Keystore).
- **Bilingual Support**: Fully localized in English and Italian, including a per-app language setting.
- **Modern UI**: Jetpack Compose and Material 3, with dark mode and optional dynamic color.

---

### Install

Download `WeBeep-vX.Y.Z.apk` from the [latest Release](https://github.com/alethegoat/WeBeepAndroid/releases/latest). It is signed with the project's release key. Do not use `debug-latest`: it is a developer build signed with a publicly known debug key. The notes of each release include the signing certificate SHA-256, so you can check it before installing.

Releases after 1.2.0 also carry a signed proof of where they were built. With the [GitHub CLI](https://cli.github.com) you can check that the Release workflow of this repository produced the file you downloaded:

```bash
gh attestation verify WeBeep-vX.Y.Z.apk --repo alethegoat/WeBeepAndroid
```

Maintainers publish a release by pushing a tag `vX.Y.Z` that matches `versionName`, or by running the Release workflow manually for an existing tag. The workflow needs these repository secrets: `KEYSTORE_BASE64` (the keystore, base64-encoded), `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. It also needs the repository variable `RELEASE_CERT_SHA256`, the SHA-256 of the signing certificate: an APK signed with any other certificate is not published.

### Build it yourself

1. Clone the repository:
   ```bash
   git clone https://github.com/alethegoat/WeBeepAndroid.git
   ```
2. Open the project in Android Studio.
3. Sync the project and run it on an emulator or device.

The debug build is called "WeBeep Debug" and installs beside the released app (`io.github.alethegoat.webeep.debug`).

Release builds minify with R8 and fail fast if the release keystore is missing. This applies to every task that packages or signs the release (`assemble`, `build`, `bundle` included). If `KEYSTORE_FILE` is unset, set `ALLOW_DEBUG_RELEASE_SIGNING=true` for a debug-signed CI smoke build only. For Play, export:

```
KEYSTORE_FILE=/path/to/upload.jks
KEYSTORE_PASSWORD=...
KEY_ALIAS=...
KEY_PASSWORD=...
```

Keep a backup of the upload keystore. Losing it means you cannot update the app on Play.

---

### Tech Stack

This project follows Clean Architecture and MVVM (StateFlow + Compose). Version `2.0.0` (`versionCode` 5), `minSdk` 26. Layers, data flow and conventions are described in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md); how to contribute is in [CONTRIBUTING.md](CONTRIBUTING.md), with the [security policy](SECURITY.md) and the [code of conduct](CODE_OF_CONDUCT.md). CI enforces ktlint, detekt (with Compose rules) and a Kover line-coverage floor.

* **UI**: Jetpack Compose, Material 3; Outfit + Inter fonts bundled (SIL OFL 1.1, texts in `app/src/main/assets/licenses`)
* **State**: Kotlin Coroutines & StateFlow
* **DI**: Dagger Hilt
* **Storage**: Room, Preferences DataStore, Tink-encrypted secure store (Android Keystore)
* **Networking**: Ktor & OkHttp
* **Background**: WorkManager
* **Media**: Coil, Media3, Android `PdfRenderer`

---

### Security model

* **Tokens**: the `wstoken` is stored in a Tink AES-256-GCM `SecureStore` whose keyset is wrapped by an Android Keystore key, in a file excluded from cloud backup and device transfer. If Keystore is unusable, nothing is written in clear. The SSO `private_token` is discarded and your full name is not stored. Tokens never reach Room or navigation args (`stripAuthFromUrl`). API calls send the token in the POST body; Moodle requires it as a URL query param for file downloads, and responses carrying them are `no-store`, and logs redact `wstoken`/`token`/`private_token`/Bearer.
* **No WebView**: in-app viewers are native (PDF, Media3, images, code); web pages open in Custom Tabs.
* **Files**: downloads live in app-private internal storage (`files/downloads`) and are shared outward only via FileProvider.
* **Session**: if WeBeep rejects the token, cached courses and downloads stay on the device and a banner asks to sign in again. Logout, or a sign-in by a different user, wipes Room, downloads and caches.
* **Builds**: release packaging/signing fails fast without a keystore; R8 minifies and strips verbose logs. CI runs lint, detekt, ktlint, Kover and validates the Gradle wrapper; Dependabot tracks dependencies.

See [PRIVACY.md](PRIVACY.md) for the data the app handles.

---

## 🇮🇹 Italiano

WeBeep Android è un'app nativa che semplifica l'accesso ai corsi di WeBeep per gli studenti del Politecnico di Milano. È sviluppata con un approccio **offline-first**, per permetterti di aprire i tuoi materiali di studio anche quando non hai una connessione internet.

<div align="center">
  <img src="docs/screenshots/dashboard-it.png" width="200" alt="Dashboard con la prossima scadenza e i corsi">
  <img src="docs/screenshots/course-it.png" width="200" alt="Un corso con i suoi file e le sue attività">
  <img src="docs/screenshots/deadlines-it.png" width="200" alt="Scadenze di tutti i corsi">
  <img src="docs/screenshots/search-it.png" width="200" alt="Ricerca in tutti i corsi, tema scuro">
  <br>
  <img src="docs/screenshots/tablet-it.png" width="800" alt="Su tablet, l'elenco dei corsi accanto al corso aperto">
  <br>
  <sub>I nomi e i corsi nelle schermate sono inventati.</sub>
</div>

### Funzionalità

- **Il corso intero**: file, cartelle e link, e anche compiti, quiz, forum, pagine e le altre attività, che si aprono in WeBeep. Le sottosezioni stanno dove le ha messe il docente.
- **Novità**: un solo elenco dei file aggiunti o aggiornati in tutti i corsi negli ultimi due mesi, giorno per giorno. Un indicatore conta quelli che non hai ancora visto, nella dashboard, su ogni corso e accanto al file.
- **Scadenze**: consegne e quiz ancora da fare in tutti i corsi, dal più urgente, anche offline. La dashboard mostra che cosa scade nei prossimi due giorni e una notifica te lo ricorda circa un giorno prima (nelle Impostazioni puoi scegliere tre ore, entrambi o nessuno). Android può consegnare un promemoria con qualche minuto di ritardo.
- **Preferiti**: metti la stella a un corso e sale in cima; è la stessa stella che vedi su WeBeep.
- **Supporto Offline**: Corsi, cartelle e file già scaricati (PDF, immagini, audio e video compresi) restano sul telefono senza rete, e i PDF si riaprono all'ultima pagina letta. L'elenco dei corsi e ogni corso dicono quando sono stati aggiornati, avvisano se un aggiornamento non riesce o se sei offline, e si aggiornano quando torna la connessione.
- **Download**: continuano anche se chiudi l'app, riprendono dopo una connessione persa, mostrano l'avanzamento, si possono annullare e segnalano quando il docente ha pubblicato una nuova versione. Puoi scaricare un'intera sezione o cartella in una volta. I file restano finché non li elimini: le Impostazioni mostrano quanto spazio occupano, corso per corso, con una barra nei colori delle copertine dei corsi.
- **Sync in Background**: WorkManager aggiorna periodicamente i contenuti dei corsi (frequenza e opzione solo Wi-Fi nelle Impostazioni). I file nuovi vengono indicizzati e notificati, non scaricati in automatico. Vengono riscaricati solo i corsi con modifiche, con un controllo completo ogni 12 ore, e riaprendo l'app entro 30 minuti il controllo non viene ripetuto.
- **Notifiche**: Avviso solo per i file aggiunti o aggiornati dall'ultima sincronizzazione (una notifica per corso, raggruppate). I file vengono notificati anche se hai già aperto il corso nell'app, e una notifica non ancora letta accumula i nuovi file invece di essere sostituita. Nelle Impostazioni si vede quando è stato fatto l'ultimo controllo, c'è il pulsante "Controlla ora", che parte subito su qualunque rete, e si vede se le notifiche sono attive. Il permesso per le notifiche viene chiesto dopo l'accesso, con una spiegazione. Il tap apre il corso.
- **Viewer in-app**: PDF (`PdfRenderer`), video/audio (Media3), immagini e codice; il resto si apre con un'app esterna. PDF e immagini hanno una barra flottante per lo zoom e, nei PDF, per andare a una pagina.
- **Ricerca**: Trova per nome file, cartelle, link e attività di tutti i corsi, anche offline, senza badare agli accenti o all'ordine delle parole. Puoi anche filtrare i corsi in dashboard e i materiali dentro un corso.
- **Tablet e pieghevoli**: In una finestra larga l'elenco e il corso aperto stanno affiancati, mai sotto la cerniera. Se ruoti o pieghi il dispositivo il corso resta aperto.
- **Login ufficiale**: SSO Politecnico sulla pagina ufficiale, nel browser: in un Auth Tab dove il browser lo offre, così nessun'altra app può ricevere la risposta, altrimenti in una Custom Tab. Il token di accesso è salvato cifrato (Tink AES-256-GCM, chiave protetta da Android Keystore).
- **Multilingua**: Italiano e inglese, anche come lingua dell'app.
- **Interfaccia**: Jetpack Compose e Material 3, con Dark Mode e colori dinamici opzionali.

---

### Installazione

Scarica `WeBeep-vX.Y.Z.apk` dall'[ultima Release](https://github.com/alethegoat/WeBeepAndroid/releases/latest). È firmato con la chiave di release del progetto. Non usare `debug-latest`: è una build per sviluppatori firmata con una chiave debug pubblicamente nota. Le note di ogni release riportano lo SHA-256 del certificato di firma, da controllare prima di installare.

Le release successive alla 1.2.0 hanno anche una prova firmata di dove sono state compilate. Con la [GitHub CLI](https://cli.github.com) puoi verificare che il file scaricato sia stato prodotto dal workflow Release di questa repository:

```bash
gh attestation verify WeBeep-vX.Y.Z.apk --repo alethegoat/WeBeepAndroid
```

I maintainer pubblicano una release facendo il push di un tag `vX.Y.Z` uguale a `versionName`, oppure lanciando a mano il workflow Release per un tag esistente. Il workflow richiede questi secret del repository: `KEYSTORE_BASE64` (il keystore codificato in base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD`. Serve anche la variabile del repository `RELEASE_CERT_SHA256`, lo SHA-256 del certificato di firma: un APK firmato con un altro certificato non viene pubblicato.

### Compilazione manuale

1. Clona la repository:
   ```bash
   git clone https://github.com/alethegoat/WeBeepAndroid.git
   ```
2. Apri il progetto in Android Studio.
3. Fai la sync di Gradle e avvia l'app su un emulatore o un telefono fisico.

La build debug si chiama "WeBeep Debug" e si installa accanto all'app rilasciata (`io.github.alethegoat.webeep.debug`).

Le build release usano R8 e falliscono se il keystore release manca, con qualunque task che impacchetta o firma la release (anche `assemble`, `build`, `bundle`). Per uno smoke test CI firmato debug usa `ALLOW_DEBUG_RELEASE_SIGNING=true`. Per Play:

```
KEYSTORE_FILE=/path/to/upload.jks
KEYSTORE_PASSWORD=...
KEY_ALIAS=...
KEY_PASSWORD=...
```

Tieni un backup del keystore di upload. Senza quello non puoi aggiornare l'app sullo store.

---

### Tech Stack

Il progetto segue Clean Architecture e MVVM (StateFlow + Compose). Versione `2.0.0` (`versionCode` 5), `minSdk` 26. Livelli, flusso dei dati e convenzioni sono in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md); come contribuire è in [CONTRIBUTING.md](CONTRIBUTING.md), insieme alla [policy di sicurezza](SECURITY.md) e al [codice di condotta](CODE_OF_CONDUCT.md). La CI impone ktlint, detekt (con regole Compose) e una soglia minima di copertura Kover.

* **UI**: Jetpack Compose, Material 3; font Outfit + Inter inclusi (SIL OFL 1.1, testi in `app/src/main/assets/licenses`)
* **State**: Kotlin Coroutines & StateFlow
* **DI**: Dagger Hilt
* **Storage**: Room, Preferences DataStore, Tink-encrypted secure store (Android Keystore)
* **Rete**: Ktor & OkHttp
* **Background**: WorkManager
* **Media**: Coil, Media3, `PdfRenderer` di Android

---

### Modello di sicurezza

* **Token**: il `wstoken` sta in uno `SecureStore` cifrato con Tink AES-256-GCM, il cui keyset è protetto da una chiave Android Keystore, in un file escluso da backup cloud e trasferimento tra dispositivi. Se il Keystore non è utilizzabile non viene scritto nulla in chiaro. Il `private_token` dell'SSO viene scartato e il tuo nome completo non viene salvato. I token non finiscono mai in Room o negli args di navigazione (`stripAuthFromUrl`). Le chiamate API inviano il token nel body POST; Moodle lo richiede come query param per il download dei file, e le risposte che lo contengono sono `no-store` e i log oscurano `wstoken`/`token`/`private_token`/Bearer.
* **Niente WebView**: i viewer in-app sono nativi (PDF, Media3, immagini, codice); le pagine web si aprono in Custom Tabs.
* **File**: i download stanno nello storage interno privato dell'app (`files/downloads`) e sono condivisi solo via FileProvider.
* **Sessione**: se WeBeep rifiuta il token, i corsi in cache e i file scaricati restano sul dispositivo e un avviso chiede di accedere di nuovo. Il logout, o l'accesso di un utente diverso, cancellano Room, download e cache.
* **Build**: packaging e firma release falliscono senza keystore; R8 minifica e rimuove i log verbosi. La CI esegue lint, detekt, ktlint, Kover e valida il Gradle wrapper; Dependabot tiene d'occhio le dipendenze.

Vedi [PRIVACY.md](PRIVACY.md) per i dati trattati dall'app.

---

> **Disclaimer** <br>
> This is an unofficial application developed by students and is not affiliated with, maintained, or in any way endorsed by Politecnico di Milano. <br>
> *Questa è un'applicazione non ufficiale sviluppata da studenti e non è in alcun modo affiliata o approvata dal Politecnico di Milano.*
