# Mailbloom

A private IMAP/SMTP email app for Android. Your phone talks straight to your own mail server: there
is no Mailbloom backend, no ads and no analytics.

[Product page](https://stative.nl/mailbloom/) · [Set-up help](https://stative.nl/mailbloom/help/) · [Privacy](https://stative.nl/mailbloom/privacy/)

Mailbloom is on its way to Google Play and is currently in closed testing.

## Features

- Enter your address and password; server settings are found for many providers
- Conversations, search, folders, archive and swipe actions
- Send later, reminders and an undo window
- Fingerprint, face or PIN app lock
- Per-account notifications and quiet hours
- Light and dark mode, ten app icons
- English, Dutch, German, French, Spanish and Serbian

Gmail and Yahoo need an app password. Microsoft accounts (Outlook.com, many Microsoft 365 tenants)
need a build configured with an Entra application ID, which the published app does not have yet.

## Privacy

Credentials are encrypted with a key held in the Android Keystore and are sent only to your mail
server (or, for Microsoft sign-in, to Microsoft). To find server settings the app may look up your
address's domain; your password is never part of that lookup.

## Build

Android 8.0 (API 26) or newer. You need JDK 17 or 21 and the Android SDK with API 36.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

To enable Microsoft sign-in, pass `-Pmailbloom.msClientId=<application id>`.

Kotlin, Jetpack Compose, Hilt, Room, WorkManager and JavaMail. See [MAP.md](MAP.md) for the code layout.

---

Made by [Stative Software Solution](https://stative.nl).

## License

[Apache-2.0](LICENSE). Originally created by Danijel Jovanović, [Stative Software Solutions](https://stative.nl). If you distribute this work, or a work based on it, keep the [NOTICE](NOTICE) file.
