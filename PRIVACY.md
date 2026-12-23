# Privacy Policy — WeBeep Android

<div align="center">
  <a href="#-english">🇬🇧 English</a> | <a href="#-italiano">🇮🇹 Italiano</a>
</div>

_Last updated: 2026-12-23_

---

## 🇬🇧 English

WeBeep Android is an **unofficial**, open-source client for the WeBeep (Moodle) platform of Politecnico di Milano. It is not affiliated with or endorsed by Politecnico di Milano. The app has no backend of its own: it talks only to `webeep.polimi.it`, and the developers never receive your data.

### What the app handles

| Data | Why | Where it lives |
|---|---|---|
| Moodle access token (`wstoken`) | Authenticate your requests to WeBeep | On the device only, encrypted with Tink; the key is held in the Android Keystore |
| Moodle user ID | Loading your enrolled courses | On the device only, stored encrypted together with the token |
| Your name | Greeting in the app | Fetched from WeBeep when needed and kept in memory only; not stored on the device |
| Course list, sections, file names and metadata, and when they were last updated | Offline access and change detection | Local Room database (app-private) |
| Files you open or download | Offline viewing | App-private internal storage (`files/downloads`) |
| Files found new or updated in your courses in the last two months, and when you saw them | The "What's new" list and its badges | Local Room database (app-private) |
| Deadlines of the last two weeks and the next six months (name, course, date, address without token) | The "Deadlines" list and its reminders, also offline | Local Room database; WorkManager queue for the time of the next reminder (app-private) |
| Record of downloaded and queued files (name, course, size, dates, address without token) | Resuming downloads and telling when a new version exists | Local Room database and WorkManager queue (app-private) |
| Last page read in each PDF (a hash of the file address, and the page number; at most 100 files) | Reopening a PDF where you left it | App-private storage (`reading_positions`); erased on logout |
| Settings (theme, language, sync frequency, deadline reminders, whether you answered the notification offer) | Your preferences | Local DataStore |

- **Login**: the Politecnico SSO page opens in your browser (an Auth Tab where the browser has it, otherwise a Custom Tab). The app never sees your password. The Moodle "private token" returned by SSO is discarded, not stored.
- **Network**: requests go only to `https://webeep.polimi.it` (HTTPS only). Files you choose to open with another app are shared with that app through a temporary `content://` link.
- **Fonts**: the Outfit and Inter fonts (SIL Open Font License 1.1) are bundled in the app. No font is downloaded at runtime.
- **No analytics, ads or crash reporting**: the app contains no tracking SDKs and sends nothing to the developers or other third parties.
- **Background sync**: WorkManager periodically checks your courses for new files and shows a local notification, and another reminds you of deadlines. Notifications are generated on the device; there is no push server.

### Retention and deletion

- Data is **excluded from cloud backup and device-to-device transfer**.
- **Downloaded files** stay until you delete them (Settings, "Downloaded files"); the app does not remove them on its own.
- **Logging out**, or signing in as a different user, wipes the database, downloaded files and caches; logging out also removes the token. If the session is revoked or expires on the server, only the token is removed: the data stays in app-private storage until you log out or another user signs in.
- Uninstalling the app removes everything it stored.

### Your rights

The data in WeBeep itself (courses, profile) is managed by Politecnico di Milano: exercise your GDPR rights on that data with the University. For questions about this app, open an issue on [GitHub](https://github.com/alethegoat/WeBeepAndroid/issues).

---

## 🇮🇹 Italiano

WeBeep Android è un client **non ufficiale** e open source per la piattaforma WeBeep (Moodle) del Politecnico di Milano. Non è affiliato né approvato dal Politecnico di Milano. L'app non ha un backend proprio: comunica solo con `webeep.polimi.it` e gli sviluppatori non ricevono mai i tuoi dati.

### Dati trattati dall'app

| Dato | Perché | Dove resta |
|---|---|---|
| Token di accesso Moodle (`wstoken`) | Autenticare le richieste a WeBeep | Solo sul dispositivo, cifrato con Tink; la chiave è custodita nell'Android Keystore |
| User ID Moodle | Caricamento dei corsi a cui sei iscritto | Solo sul dispositivo, salvato cifrato insieme al token |
| Il tuo nome | Saluto nell'app | Richiesto a WeBeep quando serve e tenuto solo in memoria; non salvato sul dispositivo |
| Elenco corsi, sezioni, nomi e metadati dei file, e quando sono stati aggiornati | Accesso offline e rilevamento delle novità | Database Room locale (privato dell'app) |
| File che apri o scarichi | Visualizzazione offline | Storage interno privato dell'app (`files/downloads`) |
| File risultati nuovi o aggiornati nei tuoi corsi negli ultimi due mesi, e quando li hai visti | L'elenco "Novità" e i suoi indicatori | Database Room locale (privato dell'app) |
| Scadenze delle ultime due settimane e dei prossimi sei mesi (nome, corso, data, indirizzo senza token) | L'elenco "Scadenze" e i suoi promemoria, anche offline | Database Room locale; coda di WorkManager per l'ora del prossimo promemoria (privati dell'app) |
| Registro dei file scaricati e in coda (nome, corso, dimensione, date, indirizzo senza token) | Riprendere i download e segnalare le nuove versioni | Database Room locale e coda di WorkManager (privati dell'app) |
| Ultima pagina letta di ogni PDF (un hash dell'indirizzo del file e il numero di pagina; al massimo 100 file) | Riaprire un PDF dove eri arrivato | Storage privato dell'app (`reading_positions`); cancellata al logout |
| Impostazioni (tema, lingua, frequenza di sync, promemoria delle scadenze, se hai risposto alla proposta di notifiche) | Le tue preferenze | DataStore locale |

- **Login**: la pagina SSO del Politecnico si apre nel browser (in un Auth Tab dove il browser lo offre, altrimenti in una Custom Tab). L'app non vede mai la tua password. Il "private token" Moodle restituito dall'SSO viene scartato, non salvato.
- **Rete**: le richieste vanno solo a `https://webeep.polimi.it` (solo HTTPS). I file che scegli di aprire con un'altra app le vengono passati tramite un link `content://` temporaneo.
- **Font**: i font Outfit e Inter (SIL Open Font License 1.1) sono inclusi nell'app. Nessun font viene scaricato durante l'uso.
- **Niente analytics, pubblicità o crash reporting**: l'app non contiene SDK di tracciamento e non invia nulla agli sviluppatori o ad altre terze parti.
- **Sync in background**: WorkManager controlla periodicamente i corsi e mostra una notifica locale per i file nuovi; un'altra ti ricorda le scadenze. Le notifiche sono generate sul dispositivo, senza server push.

### Conservazione e cancellazione

- I dati sono **esclusi dal backup cloud e dal trasferimento tra dispositivi**.
- I **file scaricati** restano finché non li elimini (Impostazioni, "File scaricati"); l'app non li rimuove da sola.
- Il **logout**, o l'accesso di un utente diverso, cancella database, file scaricati e cache; il logout rimuove anche il token. Se la sessione viene revocata o scade sul server, viene rimosso solo il token: i dati restano nello spazio privato dell'app finché non esci o non accede un altro utente.
- Disinstallando l'app viene rimosso tutto ciò che ha salvato.

### I tuoi diritti

I dati presenti su WeBeep (corsi, profilo) sono gestiti dal Politecnico di Milano: per esercitare i diritti GDPR su quei dati rivolgiti all'Ateneo. Per domande su questa app apri una issue su [GitHub](https://github.com/alethegoat/WeBeepAndroid/issues).
