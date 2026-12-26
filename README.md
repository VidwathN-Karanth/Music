# Sheet music app for Android

Photos and PDFs of notation, kept as songs, for practice and for the stage. Everything saved works offline. The internet is used only when you fetch lyrics from a website or add a music link.

**Version 1.0.0.** The betas were used on a phone, and every build was checked on an Android emulator. Real tablets and Bluetooth pedals are not confirmed yet, so try them at home before a concert.

## Install

1. On the phone, open [Releases](../../releases) and download the `.apk`. The repository is private, so sign in to GitHub first.
2. Open the file and allow your browser to install apps when Android asks.
3. In the app, choose **Create a new library** and pick a folder such as Documents.

Your songs stay in that folder as ordinary files. After reinstalling, choose **Open an existing library**, pick the same folder, and everything returns.

## Build

Needs JDK 17 or newer and the Android SDK.

```
./gradlew testDebugUnitTest assembleDebug
```

Every push to `main` is tested and built by GitHub Actions. The APK is under the run's *Artifacts*. It is signed with the real key once `scripts/upload-signing-secrets.ps1` has been run.

## Read more

- [docs/PLAN.md](docs/PLAN.md): the full plan
- [docs/DECISIONS.md](docs/DECISIONS.md): where the app differs from it, and why
