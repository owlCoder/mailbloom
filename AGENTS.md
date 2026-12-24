# Mailbloom — pravila za agente

Ovo je merodavan fajl za ovaj repo. Mapa koda je u [MAP.md](MAP.md).

Mailbloom je Android email klijent bez ikakvog backend-a: telefon se povezuje direktno na IMAP i
SMTP server korisnika. Kotlin, Jetpack Compose (Material3), Hilt, Room, WorkManager, DataStore,
JavaMail. Package i `applicationId`: `com.stative.mailbloom`, minSdk 26, targetSdk 36.
Izdavač: Stative Software Solution (stative.nl, support@stative.nl).

## Git

- Commit poruke i PR opisi nemaju `Co-Authored-By`, "Generated with …" niti bilo kakav drugi trag
  AI alata.
- Jedini autor i committer je owlCoder (iz globalne git konfiguracije). Ne dodavati koautore.
- Commit i push samo kad se to traži.
- Repo je javan: bez ključeva, lozinki, `keystore.properties` i ličnih podataka.

## Build

Gradle 8.13 ne radi sa JDK 25; koristiti JDK 17 ili 21.

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
./gradlew -q --no-daemon --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process :app:assembleDebug
./gradlew -q --no-daemon --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest
```

Razvojna mašina ima 12 GB RAM-a: jedan Gradle zadatak po pozivu i nikad dok radi emulator.

`mailbloom.msClientId` (Gradle property) je ID Entra aplikacije za Microsoft prijavu. Bez njega
build prolazi, ali se Outlook/Microsoft nalozi ne mogu dodati.

## Izdanje

- `versionName` je `M.DDMMYY[.N]-a` (`.N` samo za drugo izdanje istog dana), `versionCode` +1.
- Potpisivanje čita `keystore.properties` (gitignored). Bez njega release izlazi nepotpisan.
- **Pre svakog `bundleRelease` za Play instalirati i probati sam release build** (`assembleRelease`):
  dodavanje naloga sa IMAP i SMTP test konekcijom. R8 briše sve što vidi samo kroz reflection, pa
  nešto može raditi u debug-u i pucati u release-u (JavaMail provajderi). Nova biblioteka sa
  reflection-om odmah dobija `-keep` pravilo u `app/proguard-rules.pro`.
- Privremeni test CA u `network_security_config.xml` i `res/raw` mora biti uklonjen pre builda koji
  se objavljuje.
- AAB: `app/build/outputs/bundle/release/app-release.aab`.

## Arhitektura

Ekran → ViewModel → Repository → Room DAO ili `mail/` klase. Ekrani ne zovu DAO ni IMAP/SMTP direktno.

## UI

- Izgled prati iOS: plutajuće staklene trake, grupisane kartice, plavi akcenat i prekidači, akcije
  poruke u donjoj traci, prelazi ekrana guranjem sa strane. Nema tema boja ni SVG pozadina
  (izbačene na zahtev).
- Boje samo kroz `MailTheme.colors`, tipografija kroz `MailType`. Bez hex vrednosti u ekranima.
- Koristiti postojeće komponente iz `ui/components` (`MailButton`, `ListGroup`, `ListRow`,
  `MailSheet`, `MailDialog`, `MailScreen`, `SegmentedTabs`, `CollapsingHeader`, `MailSwitch`).
- Folderi se otvaraju dodirom na naslov u Inbox-u. Ispod naslova su tabovi (`SegmentedTabs`);
  zaglavlje i tabovi ne učestvuju u animaciji liste.
- Animacije ne smeju da trepere: odlazeći sadržaj se ne zamenjuje skeletonom, a svaki ekran ima
  neprovidnu pozadinu tokom prelaza.

## Tekstovi

Svaki tekst koji korisnik vidi, i `contentDescription`, ide kroz `Strings` (sr, en, nl, de, es, fr).
`ui/i18n/Strings*.kt` se **generišu** iz tabele koja je van repoa
(`~/Documents/mailbloom-alati/i18n/table.py`, pa `python3 -I gen.py` u tom folderu). Ne menjati ih
ručno. U srpskom se korisniku obraća sa "ti".

## Pošta, podaci i bezbednost

- JavaMail je `com.sun.mail:android-mail:1.6.6`: import je `javax.mail.*`, **ne** `jakarta.mail.*`.
- Lozinke i tokeni samo kroz `security/CredentialStore` (Keystore). Nikad u Room-u ni u logu.
- HTML poruka se prikazuje u WebView-u sa isključenim JavaScript-om; spoljni sadržaj se blokira
  kad to podešavanje kaže, a link se otvara tek posle potvrde.
- Autodiscovery šalje samo domen adrese, nikad kredencijale.
- Room šema ima migracije (`MailDatabase.MIGRATION_*`). Svaka promena šeme dobija migraciju;
  destruktivna migracija nije dozvoljena.
- Lokalni Drafts i Trash su pseudo-folderi `local-drafts-<accountId>` i `local-trash-<accountId>`
  i nikad se ne sinhronizuju. Sinhronizuju se Inbox, Sent, Archive i korisnički folderi.
- Read i star idu samo kroz `MailSyncGateway.setRead` / `setStarred`.
- Liste čitaju projekciju `MessageListRow` (bez tela poruke), nikad `SELECT *`.
- Posao koji mora da preživi zatvaranje ekrana ide na `@ApplicationScope` scope.
- Sinhronizacija: `ForegroundPush` (IMAP IDLE samo dok je aplikacija na ekranu),
  `MailSyncWorker` (periodično) i `MailSyncAlarmReceiver` (tačni alarmi). Nema foreground servisa.
- Dozvola za alarme je `SCHEDULE_EXACT_ALARM`. `USE_EXACT_ALARM` je namerno izbačena; ne vraćati.
