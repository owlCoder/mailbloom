# Mailbloom — mapa koda

Pravila rada su u [AGENTS.md](AGENTS.md). Sve putanje su pod `app/src/main/java/com/stative/mailbloom/`.

## Folderi

| Folder | Šta je u njemu |
|---|---|
| `MailApp`, `MainActivity` | Hilt aplikacija i jedina aktivnost; `MailApp` drži `ForegroundPush` dok je aplikacija vidljiva |
| `auth/` | Microsoft prijava (OAuth) i `AccountCredentials` (lozinka ili token za nalog) |
| `core/` | DataStore podešavanja, ikonice aplikacije, mali modeli |
| `data/local/` | Room: entiteti, DAO, projekcije, konverteri, `MailDatabase`, `CategoryMatcher` |
| `data/repository/` | Nalozi, čitanje pošte, sinhronizacija, red za slanje i premeštanje, razgovori, kontakti, "kasnije" |
| `di/` | Hilt moduli |
| `discovery/` | Pronalaženje IMAP/SMTP podešavanja: poznati domeni, MX, autoconfig, probanje hostova |
| `mail/` | IMAP, SMTP, MIME, sesije, keš priloga |
| `security/` | `CredentialStore`, zaključavanje aplikacije |
| `sync/` | IDLE, WorkManager, alarmi, "pošalji kasnije" i podsetnici, obaveštenja |
| `ui/` | Ekrani po funkciji, `components/`, `theme/`, `i18n/`, `navigation/` |

Unit testovi: `app/src/test/java/com/stative/mailbloom/`.

## Rute (`ui/navigation/Routes.kt`)

| Ruta | Ekran |
|---|---|
| `language`, `welcome`, `notification_permission` | `ui/onboarding/` |
| `setup?start&firstRun` | `ui/account/SetupScreen` (email → automatska podešavanja → lozinka) |
| `inbox`, `mailboxes` | `ui/inbox/` |
| `search` | `ui/search/SearchScreen` |
| `mail/{messageId}` | `ui/detail/MailDetailScreen` |
| `compose?mode&messageId` | `ui/compose/ComposeScreen` (nova, odgovor, prosleđivanje, nacrt) |
| `settings`, `settings/…` | `ui/settings/` i `ui/account/AccountEditScreen` |

## Gde da počneš

| Zadatak | Počni ovde |
|---|---|
| Novi ili izmenjen ekran | `ui/<funkcija>/` + ruta u `ui/navigation/RootNavigation.kt` |
| Dodavanje naloga | `ui/account/SetupViewModel` → `discovery/ProviderDiscovery` → `data/repository/AccountRepository` |
| Poznati provajderi | `discovery/ProviderCatalog` |
| Konekcija (TLS, portovi, timeout) | `mail/MailSession`, `mail/ImapClient`, `mail/SmtpClient` |
| Sinhronizacija | `data/repository/SyncRepository`, `sync/` |
| Akcije nad porukama | `data/repository/MailSyncGateway`, `MoveQueue`, `SendQueue` |
| Obaveštenja | `sync/NewMailNotifier`, `ui/settings/NotificationsScreen` |
| Izgled | `ui/theme/`, `ui/components/` |
| Tekstovi | generator van repoa (vidi [AGENTS.md](AGENTS.md)) |
