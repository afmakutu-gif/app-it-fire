# APP IT FIRE

Forestry fire operations companion: FDI and alert levels, daily readiness, fires register with monitoring reminders, resources, firebreaks, tools, fire academy and incident simulator.

## How it is built

- `index.html` is the whole web app. It works offline once opened (service worker `sw.js`) and replaces itself with the newest version whenever the phone is online.
- `.github/workflows/pages.yml` deploys the web app to GitHub Pages on every push to `main`.
- `android/` is a small Android shell. It opens the hosted web app, adds WhatsApp group notification reading, phone alarms for reminders and an APK self-update check.
- `.github/workflows/android.yml` builds a signed APK and publishes it as a GitHub release whenever `android/` changes.

## Updates

| Part | How it updates |
| --- | --- |
| Web app (everything you see) | Automatically, with no reinstall, on every phone and every shared link |
| Android shell | The app checks the latest release and asks to install it (Android always asks before installing) |

## One-time setup

1. Repo visibility must be public for free GitHub Pages and for the app to read releases.
2. Settings, Pages, Source: GitHub Actions.
3. Signing key secrets (already set if the build ran): `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`. Keep a backup of the key file. Without it, phones with the app installed cannot accept updates.

## Data

Each phone keeps its own data on the phone (browser storage). Backup and restore are in the More tab. Shared data between people needs a server and is not built yet.
