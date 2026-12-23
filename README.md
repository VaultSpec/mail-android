# VaultSpec Mail for Android

Encrypted email with an inbox that sorts itself on your phone. The Android client of [VaultSpec Mail](https://mail.vaultspec.me), written in Kotlin with Jetpack Compose.

Where it is in [the Android plan](https://github.com/VaultSpec/vaultspec-mail/blob/main/PLAN-android.md):

- **Phase 0:** the encryption format and the sorter, ported and checked against the web app's own output; the sample inbox (the same made-up people and messages as the web app's "look around" mode).
- **Phase 1:** sign up and sign in with a VaultSpec account through the shared account library (the same Rust core and Kotlin client as Pass), the recovery key shown once, the address keys opened or made on the phone, and fingerprint or face unlock. An account made on the web opens here and the other way round.

- **Phase 2:** your mail on the phone. New mail and changes from other devices sync every 15 seconds while Mail is open, and on pull to refresh. The phone keeps an encrypted copy, so Mail opens offline (with fingerprint or face unlock). Each message is decrypted only while it's open: text, HTML in a locked-down viewer (no JavaScript, no network until you load a sender's images, links open in your browser), and files you can save. Read, starred and folder changes sync both ways, and sorting uses the account's shared sections and rules, so the phone and the web put mail in the same place.

- **Phase 3:** sorting and actions. The Sorting screen (rules and sections, as on the web): add, edit, turn off, reorder and delete rules; make your own sections with an icon and colour, rename, hide, reorder and delete them. "Always for this sender" makes a rule. The reader offers each folder's own actions (Not spam, Move to inbox, Restore, Delete forever). Everything is saved in the account's encrypted settings, so a rule made on the phone sorts mail the same way on the web.

- **Phase 4:** writing. New message, reply, reply all, forward (with its files) and drafts, with attachments up to 10 MB. Mail to VaultSpec addresses is encrypted on the phone to each recipient's published key, checked against its signature first; mail to other addresses goes out through the Mail server over TLS, and the composer says which before you send. Your Sent copy and drafts are encrypted to your own key. The message bytes match the web's (`MimeBuildTest`).

Notifications come in the next phase.

## What's here

| Path | What it is |
|---|---|
| `crypto/VSP.kt` | The VaultSpec primitives (X-Wing, AES-256-GCM, HKDF, Ed25519, ML-DSA-65), copied unchanged from Pass for Android |
| `data/MailSession.kt` | A signed-in mailbox: the account's Mail key, each address's keys (opened, or made and registered the first time), then sync, bodies, message state and sorting settings, as the web's `live/session.ts` does |
| `data/MailStore.kt` | The encrypted copy of the mailbox kept on the phone (rows as the server sent them, bodies still encrypted) |
| `data/MimeReader.kt` | Reads a decrypted message: text, HTML (cleaned with jsoup) and files, as the web's `live/mime.ts` does |
| `data/Device.kt` | What the phone keeps: the refresh token under an Android Keystore key, and the Mail key only under a Keystore key that needs a fingerprint or face |
| `net/MailApi.kt` | The Mail API client: the account's session, renewed once when it expires |
| `crypto/VSM.kt` | The Mail format: message keys wrapped to each address key, sealed summaries, bodies, state and settings |
| `sort/Sorter.kt` | On-device sorting into sections, rules and the "why it's here" reason |
| `ui/` | Theme (the VaultSpec app tokens with Mail's violet), Lucide icons, the Mail logo, sign-in and unlock (`Auth.kt`, `Account.kt`), the inbox and reader, the HTML viewer (`HtmlBody.kt`), Sorting (`Sorting.kt`), the composer (`Compose.kt`) |
| `spec/` | Test vectors made by the web app (`web/scripts/vectors.ts` in vaultspec-mail) and the official X-Wing vectors |

## Build

Needs JDK 17+ and the Android SDK (`sdk.dir` in `local.properties`). The first build downloads the account library release (pinned by version and SHA-256 in `app/build.gradle.kts`) into `.deps/`; `account.lib.dir` in `local.properties` can point at a local build instead.

```bash
./gradlew testDebugUnitTest assembleDebug
```

The unit tests open a message sealed by the web code and run all 189 sorter cases from `spec/sorter-vectors.json`, so the phone and the web agree. When the web format or sorter changes, run `node scripts/vectors.ts` in vaultspec-mail `web/` and copy `spec/*.json` here (and `sample-mail.json` into `app/src/main/assets/`).

Debug builds can point at a local Cloud and Mail stack with `cloud.base.url` and `mail.base.url` in `local.properties`, or `-PcloudBaseUrl=http://10.0.2.2:8095 -PmailBaseUrl=http://10.0.2.2:8097` on the emulator. Debug builds allow plain HTTP to `10.0.2.2` only; release builds are HTTPS only.

Releases go through Google Play.

## Licence

GPL-3.0, like the other VaultSpec apps. Third-party icons and fonts: [ICONS.md](ICONS.md). Messages are read with JavaMail for Android (CDDL 1.1 / GPL 2 with the Classpath Exception) and jsoup (MIT).
