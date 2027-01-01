<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/logo-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/assets/logo.svg">
  <img src="docs/assets/logo.svg" alt="Tools" width="120" height="120">
</picture>

# Tools

**One Android app, three tools. No account, nothing leaves the device.**

<sub>Read Markdown, save links, and control a few system switches locally.</sub>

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
| **Misc** | Keyboard chooser, Private DNS, debugging switches, Keep BT, and HyperOS warnings. Root-gated where Android requires it. |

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

A link saver built on linked. Links store a title and a URL, nothing more. Shared links get their title fetched in the background. Includes search, manual add, duplicate detection, undoable delete, and HTML import/export.

### Misc

One card per tool, in the same PaperCard style as Read and Links:

- **Keyboard**: system chooser, plus a root flip between SwiftKey and Gboard. The chooser needs no permissions. A Quick Settings tile can be added on Android 13+.
- **Private DNS**: switch for `private_dns_mode`, with a Quick Settings tile. Turning it off remembers the previous mode, so turning it back on restores automatic or your strict hostname provider. Needs root.
- **Debugging**: USB debugging (`adb_enabled`), wireless debugging (`adb_wifi_enabled`, Android 11+), and HyperOS USB debugging security settings (`persist.security.adbinput`). Needs root.
- **Keep BT**: removes `bluetooth` from `airplane_mode_radios` so Bluetooth stays on when you enable airplane mode from the Quick Settings tile or power menu. It does not toggle airplane mode. Needs root.
- **HyperOS warnings** (HyperOS only): seeds `security_adb_install_enable=true` and `permcenter_install_intercept_enabled=false` in Security Center's `remote_provider_preferences.xml`, plus `persist.security.adbinstall=1`. Install via USB shows on without its wizard, and installs skip the confirmation countdown. The 10-second Danger screen itself has no settings key; skipping that timer needs a Zygisk hook. The card warns when HyperCeiler or HyperOS UI Skipper (`dev.hengen.uiskipper`) is installed, since they hook the same screens.

Misc checks for root once when opened (`su -c id`). With root, every switch works. Without it, protected switches stay disabled; the keyboard chooser and tile adding still work.

## Install

> [!TIP]
> Grab the latest signed APK from **[GitHub Releases](https://github.com/fynks/Tools/releases/latest)**. Pull-request builds are also uploaded as the `Tools-apk` workflow artifact.

Release builds share one signing key, so new versions install straight over older ones. Test builds use a fresh key each run; uninstall or reinstall to update from one.

## What a share does

File shares open in the reader, except HTML files (below). URLs always go to Links; the reader never fetches them. Plain text follows a small router (`ShareRouter`):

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
| **Links** | Save by sharing or by hand (URL + optional title), or import an HTML file. Duplicates are caught by canonical URL. Search, tap to open, long-press to delete with undo. Export as one HTML file named with the current date and time (`tools-yyyy-MM-dd-HHmmss.html`), or delete everything. |
| **Misc** | Keyboard chooser and root flip, Private DNS toggle, USB/wireless debugging, Keep BT, and HyperOS warnings. Keep BT edits `airplane_mode_radios` once so airplane mode never turns Bluetooth off. Android 13+ can add the Keyboard and Private DNS tiles from Misc. |

## Build

Requires **JDK 25** and **Android SDK platform 37.2**:

```bash
sdkmanager "platforms;android-37.2" "build-tools;37.0.0"
./gradlew :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease
```

Local release builds are unsigned unless signing is configured below.

## CI and releases

[`.github/workflows/build.yml`](.github/workflows/build.yml) runs on Ubuntu 26.04 with JDK 25:

- **Every PR** runs tests, lint, and a signed release build, verifies the APK, and uploads it as `Tools-apk`.
- **A `v*` tag or manual `release_tag`** publishes a GitHub Release with the APK and checksums. No AAB is built. Tools is sideloaded. Releases require the signing secrets and fail fast without them. The version comes from the tag or the manual input, normalized: `1.2.3`, `v1.2.3` and `1.2` all become versionName `1.2.3` / versionCode `1002004` under tag `v1.2.3` (a `-suffix` is kept in the versionName). That versionName is baked into the APK, so it is the version shown in the app's Settings sheet and on the system Settings → Apps → Tools page; each run's summary lists the resolved version. Malformed input fails the run before building instead of silently falling back to `1.0.0`.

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
| `ui/MiscTab.kt`, `ui/MiscViewModel.kt` | Misc cards: root status, keyboard, Private DNS, debugging, Keep BT, HyperOS warnings |
| `keyboard/PickerActivity.kt` | Chooser window; its timing/focus lifecycle is load-bearing, so read the comments |
| `keyboard/PickerTileService.kt`, `keyboard/KeyboardFlip.kt` | Keyboard Quick Settings tile; optional root flip |
| `misc/PrivateDnsTileService.kt`, `misc/PrivateDnsController.kt` | Private DNS tile; reads/writes `private_dns_mode` through root, verified |
| `misc/RootShell.kt` | The one `su` runner every root tool shares |
| `core/PrivateDnsConfig.kt`, `core/DebuggingConfig.kt`, `core/KeepBluetoothConfig.kt`, `core/SecurityWarningConfig.kt` | Toggle rules and shell commands for the root switches |
| `core/ShareRouter.kt` | Document-or-link decision for shared text |
| `data/DocumentStore.kt`, `data/LinkStore.kt` | Private storage: settings, recents, links |

Pure Kotlin/Java, no native code. `minSdk 26`, `targetSdk 36`, edge-to-edge, predictive back. Parsing and file IO run off the main thread; single-link metadata fetches are capped at 2 concurrent, HTML-import batches fetch up to 6 at once. Release uses full R8 and resource shrinking.

Opened files are copied into private storage: share grants are temporary, and recents must survive a reboot.

## Privacy

No account, analytics, tracking, or backup (`allowBackup=false`; data-extraction rules exclude everything). Network use is limited to remote Markdown images, shared Markdown links, and metadata for saved links. Nothing else. Root, when granted, is used only for the Misc switches that need it, and only when you flip them.

## License

[MIT](LICENSE). The keyboard tile icon is the `keyboard` glyph from [Tabler Icons](https://tabler.io/icons) (MIT), as in HyperOS-Keyboard-Picker; the Private DNS tile globe is drawn in the same style. Tools combines Md, linked, and HyperOS-Keyboard-Picker, all by the same author.

---

<div align="center">

**Local tools only.**

[Report an issue](https://github.com/fynks/Tools/issues) &middot;
[Latest release](https://github.com/fynks/Tools/releases/latest) &middot;
[Actions](https://github.com/fynks/Tools/actions)

</div>
