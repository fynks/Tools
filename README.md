<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/logo-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/assets/logo.svg">
  <img src="docs/assets/logo.svg" alt="Tools" width="120" height="120">
</picture>

# Tools

**One Android app, three tools. No account, nothing leaves the device.**

<sub>Read Markdown, save links, and flip a few system switches — privately, from one calm place.</sub>

[![Download APK](https://img.shields.io/github/v/release/fynks/Tools?style=for-the-badge&logo=github&logoColor=white&label=Download%20APK&color=blue)](https://github.com/fynks/Tools/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/fynks/Tools/build.yml?style=for-the-badge&logo=githubactions&logoColor=white&label=build)](https://github.com/fynks/Tools/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/license-MIT-green?style=for-the-badge)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#install)

</div>

<p align="center">
  <a href="#the-three-tools">The three tools</a> &middot;
  <a href="#install">Install</a> &middot;
  <a href="#what-a-share-does">Share routing</a> &middot;
  <a href="#features">Features</a> &middot;
  <a href="#build">Build</a> &middot;
  <a href="#ci-and-releases">Releases</a> &middot;
  <a href="#privacy">Privacy</a>
</p>

---

Tools combines three focused utilities into one lightweight Android app:

| Tool | What it does |
| :--- | :--- |
| **Read** | Opens local `.md` files, shared Markdown, and pasted text in a quiet, serif reading view. |
| **Links** | Saves shared or manually added links, imports links from HTML files, fetches each page's title in the background, and makes them searchable. |
| **Misc** | Keyboard chooser and SwiftKey/Gboard flip, a Private DNS toggle with its own Quick Settings tile, and USB/wireless debugging switches — root-gated where Android requires root. |

It asks for no account, shows no ads, and has no analytics, tracking, or cloud sync.

### At a glance

| | |
| :--- | :--- |
| **Platform** | Android 8.0+ (`minSdk 26`) · `targetSdk 36` |
| **UI** | Jetpack Compose · edge-to-edge · predictive back |
| **Storage** | On-device only · private app storage |
| **Network** | Remote Markdown images, Markdown links, and saved-link metadata only |
| **License** | [MIT](LICENSE) |

## The three tools

### Read

A Markdown reader built on Md. Open or share local `.md` files, or paste text straight from the clipboard. Tools appears in the share sheet and "Open with" menu for Markdown files. URLs always go to Links, never the reader.

### Links

A link saver built on linked. Shared links are kept here while the page title is fetched in the background — links store a title and a URL, nothing more (no descriptions). Search, manual add, duplicate detection, undoable delete, HTML import/export, and sharing an HTML file to bulk-save its links are included.

### Misc

The former Keyboard tab, grown into the app's small-tools drawer — one card per tool, drawn in the same PaperCard language as Read and Links:

- **Keyboard** — the chooser from HyperOS-Keyboard-Picker, one tap away from Misc or a Quick Settings tile. With root it flips directly between SwiftKey and Gboard; without root the flip switch is disabled and the chooser (which needs no permissions) is the way.
- **Private DNS** — a switch for Android's `private_dns_mode`, plus a Quick Settings tile that toggles it from the shade. Turning it off remembers the mode that was on, so turning it back on restores automatic or your strict hostname provider instead of forcing one.
- **Debugging** — USB debugging (`adb_enabled`), wireless debugging (`adb_wifi_enabled`, Android 11+), and HyperOS's USB debugging (security settings) (`persist.security.adbinput`), each verified by reading the setting back after writing.
- **Airplane mode** — toggles airplane mode by root while taking Bluetooth out of the equation: `bluetooth` is removed from `airplane_mode_radios` for the flip (restored immediately after), and if a ROM ignores that, Bluetooth is switched back on if it was on before and got turned off anyway. Bluetooth therefore stays exactly as it was. No Quick Settings tile for this one.
- **HyperOS security warnings** (HyperOS only) — shows whether the USB-install warning screens have been bypassed and can seed that state by root (`security_adb_install_enable=true` plus `permcenter_install_intercept_enabled=false` in Security Center's `remote_provider_preferences.xml`, and `persist.security.adbinstall=1`), so Install via USB shows on without its wizard and installs no longer get the confirmation countdown. The 10-second danger screens themselves live inside Security Center and only yield to an in-process hook (HyperCeiler/LSPosed); there is no settings key for the timer, so seeding the gated state is the root-only equivalent for the USB install flows. The card notes when HyperCeiler or HyperOS UI Skipper (`dev.hengen.uiskipper`) — which do the same job by hooking into Security Center from Zygisk/LSPosed — is also installed, since overlapping skips should not both be trusted, and calls out UI Skipper's Full Automatic mode when it is set. Accessibility grants still show their warning; that screen has no root-only bypass.

The first time Misc is opened it checks for root once (`su -c id`) — never at app start — and shows the result at the top of the tab: with root, every switch is live; without it, the switches Android protects stay disabled and say so. The chooser and tile-adding always work. Tiles try root only when tapped, never merely for being shown.

The design language comes from Md: warm paper, serif reading text, hand-drawn icons, one visible activity, ViewModels, no navigation library, and no WebView.

## Install

> [!TIP]
> Grab the latest signed APK from **[GitHub Releases](https://github.com/fynks/Tools/releases/latest)**. Pull-request builds are also uploaded as the `Tools-apk` workflow artifact.

Release builds share one signing key, so new versions install straight over older ones. Test builds use a fresh key each run; uninstall or reinstall to update from one.

## What a share does

File shares always open in the reader — except HTML files (below). URLs always go to Links; the reader never fetches them. Plain text follows a small, tested router (`ShareRouter`, covered by `ShareRouterTest`):

1. A single URL is saved as a link, even one ending in `.md`.
2. Short text wrapped around a URL (`Title\nhttps://…`) is saved as a link.
3. Everything else opens as a document.

> [!NOTE]
> Links are saved through the headless `ShareActivity` and the application-scoped `LinkSaver`. The activity finishes in `onCreate`, so **Tools' UI never opens** and the app you shared from stays in the foreground. A short toast confirms "Link saved" / "Already saved", and the page title is fetched in the background (at most two requests at once). Document shares are forwarded to `MainActivity` and open the reader.

> [!IMPORTANT]
> Sharing or opening an **HTML file** is the one share that asks first. Tools reads the file, counts its links, and shows a dialog: declining closes Tools and saves nothing; accepting stores the new links in Links (duplicates skipped) and fetches titles for all of them in parallel (up to six at once). The same import is available from Link tools → **Import HTML** without leaving the Links tab.

## Features

| Area | Highlights |
| :--- | :--- |
| **Markdown** | Headings, lists, tickable task lists, blockquotes, code blocks with copy button, tables, relative and `content://` images, https images, and links in browser tabs. |
| **Reader controls** | Contents, in-document search, Read/Source switch, reading progress, share, copy Markdown, system/light/dark theme, and text size from 15–23sp. |
| **Recents** | Keeps the last 15 opened files in private storage so they survive temporary share grants and reboots. |
| **Links** | Save by sharing or by hand (URL + optional title), or import an HTML file (bookmark export, Tools export, saved page): new links are stored in one batch and their metadata fetched in parallel. Duplicates are caught by canonical URL ("Already saved"). Tap to open, long-press to delete, undo in the snackbar. Search by title or URL. Export all links as one HTML file — named with the current date and time (`tools-yyyy-MM-dd-HHmmss.html`) so several exports in one day never overwrite each other — or delete everything. |
| **Misc** | One card per tool under a root-status card. Keyboard shows the current keyboard and both flip targets; "Open keyboard chooser" needs no permissions, and the root flip runs `ime set`, verifies the setting changed, and falls back to the chooser on failure. Private DNS toggles `private_dns_mode` (off restores the previous on-mode; the provider hostname is never touched). Debugging flips `adb_enabled`, `adb_wifi_enabled` and — on HyperOS — `persist.security.adbinput`, each read back to verify. The airplane-mode toggle removes `bluetooth` from `airplane_mode_radios` during the flip (and restores it after) so Bluetooth is never touched, and the HyperOS warnings card seeds Security Center's USB-install state by root so the warning wizards and confirmation countdown never launch (and warns when HyperCeiler or HyperOS UI Skipper is also hooking those screens) — see the Misc section for why. Android 13+ can add the Keyboard and Private DNS tiles straight from Misc. |

## Build

Requires **JDK 25** and **Android SDK platform 37.2**:

```bash
sdkmanager "platforms;android-37.2" "build-tools;37.0.0"
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
```

Local release builds are unsigned unless signing is configured below.

## CI and releases

[`.github/workflows/build.yml`](.github/workflows/build.yml) runs on Ubuntu 26.04 with JDK 25:

- **Every PR** runs tests, lint, and a signed release build in one Gradle invocation, verifies the APK, and uploads it as `Tools-apk`.
- **A `v*` tag or manual `release_tag`** publishes a GitHub Release with the APK and checksums. No AAB is built — Tools is sideloaded, not Play-distributed. Releases require the signing secrets and fail fast without them. The version comes from the tag or the manual input, normalized: `1.2.3`, `v1.2.3` and `1.2` all become versionName `1.2.3` / versionCode `1002004` under tag `v1.2.3` (a `-suffix` is kept in the versionName). That versionName is baked into the APK, so it is the version shown in the app's Settings sheet and on the system Settings → Apps → Tools page; each run's summary lists the resolved version. Malformed input fails the run before building instead of silently falling back to `1.0.0`.

### Release signing secrets (once)

Only `v*` tag builds and manual `release_tag` runs need these; PRs use an ephemeral CI key. Set four repository secrets under **Settings → Secrets and variables → Actions → New repository secret** (or with `gh secret set <NAME>`):

| Secret | Value |
| :--- | :--- |
| `ANDROID_KEYSTORE_BASE64` | Base64 text of the JKS/PKCS12 keystore file (one single line, no newlines) |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore store password you chose |
| `ANDROID_KEY_ALIAS` | Key alias you chose, e.g. `tools` |
| `ANDROID_KEY_PASSWORD` | Key password you chose |

Generate the keystore once and encode it (keep the `.jks` file safe; never commit it):

```bash
keytool -genkeypair -v -keystore tools-release.jks -alias tools \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass '<store password>' -keypass '<key password>' \
  -dname "CN=Tools, O=Fynks, C=PK"
base64 -w0 tools-release.jks > tools-release.b64   # macOS: base64 tools-release.jks | tr -d '\n'
```

Then paste `tools-release.b64` into `ANDROID_KEYSTORE_BASE64`, and the chosen passwords/alias into the other three secrets. In CI the workflow decodes the base64 to `$RUNNER_TEMP/tools-release.keystore` and exports `TOOLS_KEYSTORE_*` for Gradle. All four must be set for releases; any missing one fails the build fast.

<details>
<summary><b>Local signed builds</b></summary>

Set `TOOLS_KEYSTORE_FILE`, `TOOLS_KEYSTORE_PASSWORD`, `TOOLS_KEY_ALIAS`, and `TOOLS_KEY_PASSWORD`, or use an untracked `keystore.properties` with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.

</details>

## Code map

| File | Role |
| :--- | :--- |
| `MainActivity.kt` | Hosts Compose; routes document intents (files → reader, text → router, tab extra → tab) |
| `ShareActivity.kt`, `data/LinkSaver.kt`, `data/LinkStore.kt` | Headless share target, application-scoped save + metadata fetch, shared link store |
| `HtmlImportActivity.kt`, `data/HtmlLinkImporter.kt`, `core/HtmlLinkExtractor.kt` | HTML-file confirmation dialog, bounded file reading, anchor extraction |
| `ui/ToolsApp.kt`, `ui/ToolsViewModel.kt` | Scaffold, bottom bar, one snackbar host, one settings sheet, selected tab |
| `ui/ReaderTab.kt`, `ui/ReaderViewModel.kt` | Md library and reader |
| `ui/DocumentView.kt`, `ui/InlineText.kt` | Block/inline rendering, code highlighting |
| `core/MarkdownConverter.kt`, `core/Model.kt` | CommonMark → block model |
| `ui/LinksTab.kt`, `ui/LinksViewModel.kt` | linked library, dialogs, export |
| `core/LinkCanonicalizer.kt`, `core/PageMetadata*.kt`, `core/HtmlExporter.kt`, `core/HtmlLinkExtractor.kt` | URL rules, metadata, HTML export/import |
| `ui/MiscTab.kt`, `ui/MiscViewModel.kt` | Misc cards: root status, keyboard, Private DNS, debugging switches, tile requests |
| `keyboard/PickerActivity.kt` | Chooser window; its timing/focus lifecycle is load-bearing, so read the comments |
| `keyboard/PickerTileService.kt`, `keyboard/KeyboardFlip.kt` | Keyboard Quick Settings tile; optional root flip |
| `misc/PrivateDnsTileService.kt`, `misc/PrivateDnsController.kt` | Private DNS tile; reads/writes `private_dns_mode` through root, verified |
| `misc/RootShell.kt` | The one `su` runner every root tool shares |
| `core/PrivateDnsConfig.kt`, `core/DebuggingConfig.kt` | Pure toggle rules: DNS mode restore, debugging keys/commands, HyperOS detection (unit-tested) |
| `core/ShareRouter.kt` | Document-or-link decision for shared text |
| `data/DocumentStore.kt`, `data/LinkStore.kt` | Private storage: settings, recents, links |

Pure Kotlin/Java, no native code. `minSdk 26`, `targetSdk 36`, edge-to-edge, predictive back. Parsing and file IO run off the main thread; single-link metadata fetches are capped at 2 concurrent, HTML-import batches fetch up to 6 at once. Release uses full R8 and resource shrinking.

Opened files are copied into private storage: share grants are temporary, and recents must survive a reboot.

## Privacy

No account, analytics, tracking, or backup (`allowBackup=false`; data-extraction rules exclude everything). Network use is limited to remote Markdown images, shared Markdown links, and metadata for saved links. Nothing else. Root, when granted, is used only for the Misc switches that need it (keyboard flip, Private DNS, debugging toggles) — and only when you flip them.

## License

[MIT](LICENSE). The keyboard tile icon is the `keyboard` glyph from [Tabler Icons](https://tabler.io/icons) (MIT), as in HyperOS-Keyboard-Picker; the Private DNS tile globe is drawn in the same style. Tools combines Md, linked, and HyperOS-Keyboard-Picker, all by the same author.

---

<div align="center">

**Made for quiet, local tools.**

[Report an issue](https://github.com/fynks/Tools/issues) &middot;
[Latest release](https://github.com/fynks/Tools/releases/latest) &middot;
[Actions](https://github.com/fynks/Tools/actions)

</div>
