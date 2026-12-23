# VaultSpec Mail for Android

Encrypted email with an inbox that sorts itself on your phone. The Android client of [VaultSpec Mail](https://mail.vaultspec.me), written in Kotlin with Jetpack Compose.

This is phase 0 of [the Android plan](https://github.com/VaultSpec/vaultspec-mail/blob/main/PLAN-android.md): the app opens to the sample inbox (the same made-up people and messages as the web app's "look around" mode), and the encryption format and the sorter are ported and checked against the web app's own output. Signing in, syncing and sending come in the next phases.

## What's here

| Path | What it is |
|---|---|
| `crypto/VSP.kt` | The VaultSpec primitives (X-Wing, AES-256-GCM, HKDF, Ed25519, ML-DSA-65), copied unchanged from Pass for Android |
| `crypto/VSM.kt` | The Mail format: message keys wrapped to each address key, sealed summaries, bodies, state and settings |
| `sort/Sorter.kt` | On-device sorting into sections, rules and the "why it's here" reason |
| `ui/` | Theme (the VaultSpec app tokens with Mail's violet), Lucide icons, the Mail logo, the inbox |
| `spec/` | Test vectors made by the web app (`web/scripts/vectors.ts` in vaultspec-mail) and the official X-Wing vectors |

## Build

Needs JDK 17+ and the Android SDK (`sdk.dir` in `local.properties`).

```bash
./gradlew testDebugUnitTest assembleDebug
```

The unit tests open a message sealed by the web code and run all 189 sorter cases from `spec/sorter-vectors.json`, so the phone and the web agree. When the web format or sorter changes, run `node scripts/vectors.ts` in vaultspec-mail `web/` and copy `spec/*.json` here (and `sample-mail.json` into `app/src/main/assets/`).

Debug builds can point at a local Mail stack with `mail.base.url` and `cloud.base.url` in `local.properties` (emulator: `http://10.0.2.2:…`).

Releases go through Google Play.

## Licence

GPL-3.0, like the other VaultSpec apps. Third-party icons and fonts: [ICONS.md](ICONS.md).
