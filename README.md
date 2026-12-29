# Tools

One Android app, three tools. No account, nothing leaves the device.

- **Read** — a Markdown reader (from Md). Share a `.md` file, open one from a file manager, paste text, or share a link. Tools registers as a Markdown handler, so both the share sheet and "Open with" work.
- **Links** — a link saver (from linked). Shared links are kept here, with page title, description and site fetched in the background (preview images are never downloaded). Search, manual add, duplicate detection, undoable delete, and HTML export included.
- **Keyboard** — Android's keyboard chooser in one tap (from HyperOS-Keyboard-Picker), from the tab or the Quick Settings tile. With root (KernelSU/Magisk) granted to Tools, it flips directly between SwiftKey and Gboard; without root it opens the chooser. Root is used only for the flip.

The design system is Md's: warm paper, serif reading text, hand-drawn icons, one activity, ViewModels, no navigation library, no WebView.

## Install

Get the APK from GitHub Releases, or from the `Tools-apk` artefact on any pull request's CI run. Release builds are signed with one stable key, so updates install over the old version. Test builds made without that key use a fresh key each run — installing a second test build over the first needs a reinstall.

## What a share does

File shares always open in the reader. Plain text follows `ShareRouter` (tested in `ShareRouterTest`):

1. A single URL ending in `.md` / `.markdown` / `.mdown`, or a GitHub raw/blob link, opens as a document. Any other single URL is saved as a link.
2. Short text wrapped around a URL ("Title\nhttps://…") is saved as a link.
3. Everything else — Markdown source, notes — opens as a document.

## Features

**Read.** Headings, lists, tickable task lists, blockquotes, code blocks with a copy button, tables, images (relative paths, `content://` siblings, https), and links in browser tabs. Contents list, in-document search, Read/Source switch, reading progress, share-out, copy source. Theme (system/light/dark), text size (15–23sp), reopen-last-file. Recents keep the last 15 files.

**Links.** Save by sharing or by hand (URL + optional title). Duplicates are caught by canonical URL ("Already saved"). Tap to open, long-press to delete, Undo in the snackbar. Search title, description, site, URL. Export all links as one self-contained HTML file, copy all URLs to the clipboard, or delete everything.

**Keyboard.** Current keyboard and both flip targets at a glance. "Open keyboard chooser" needs no permissions. The root flip runs `ime set` and checks the setting actually changed; any failure falls back to the chooser. The tile shows the current keyboard and what a tap switches to; long-press opens the chooser. Android 13+ can add the tile from the Keyboard tab.

## Build

Requires JDK 25 and Android SDK platform 37.2:

```bash
sdkmanager "platforms;android-37.2" "build-tools;37.0.0"
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
```

Release builds are unsigned unless signing is configured (below). That is expected locally.

No direct network access to JDK/SDK/Maven? `.github/workflows/tools.yml` fetches them on a runner, warms the Gradle cache with a full build, and commits the bundle under `.ci-tools/`; reassemble it to build fully `--offline` (instructions in the workflow header). Drop that commit before merging.

## CI and releases

`.github/workflows/build.yml` (Ubuntu 26.04, JDK 25):

- Every pull request runs tests, lint and a signed release build in one parallel Gradle invocation (configuration cache on, SDK packages and Gradle home cached), verifies alignment and signature, and uploads the installable APK as `Tools-apk`.
- A `v*` tag, or a manual dispatch with `release_tag` (e.g. `v1.0.0`), publishes a GitHub Release with the APK and checksums. No AAB is built — Tools is sideloaded, not Play-distributed. Releases require the signing secrets and fail fast without them. The version comes from the tag: `v1.2.3` → versionName `1.2.3`, versionCode `1002004`.
- `.github/workflows/screenshots.yml` captures each tab and the reader on an emulator and commits the PNGs to `docs/screenshots/`. Manual only — emulator runs are too slow to gate PRs.

Signing, one time: generate a keystore outside the repo, base64-encode it, and add `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` as repository secrets. Local signed builds can use `TOOLS_KEYSTORE_FILE`, `TOOLS_KEYSTORE_PASSWORD`, `TOOLS_KEY_ALIAS`, `TOOLS_KEY_PASSWORD`, or an untracked `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Never commit the keystore.

## Code map

| File | Role |
| --- | --- |
| `MainActivity.kt` | Hosts Compose; routes intents (files → reader, text → router, tab extra → tab) |
| `ui/ToolsApp.kt`, `ui/ToolsViewModel.kt` | Scaffold, bottom bar, one snackbar host, one settings sheet, selected tab |
| `ui/ReaderTab.kt`, `ui/ReaderViewModel.kt` | Md library and reader |
| `ui/DocumentView.kt`, `ui/InlineText.kt` | Block/inline rendering, code highlighting |
| `core/MarkdownConverter.kt`, `core/Model.kt` | CommonMark → block model |
| `ui/LinksTab.kt`, `ui/LinksViewModel.kt` | linked library, dialogs, export |
| `core/LinkCanonicalizer.kt`, `core/PageMetadata*.kt`, `core/HtmlExporter.kt` | URL rules, metadata, HTML export |
| `ui/KeyboardTab.kt`, `ui/KeyboardViewModel.kt` | Current keyboard, chooser, flip, tile request |
| `keyboard/PickerActivity.kt` | Chooser window; its timing/focus lifecycle is load-bearing — read the comments |
| `keyboard/PickerTileService.kt`, `keyboard/KeyboardFlip.kt` | Quick Settings tile; optional root flip |
| `core/ShareRouter.kt` | Document-or-link decision for shared text |
| `data/DocumentStore.kt`, `data/LinkStore.kt` | Private storage: settings, recents, links |

Pure Kotlin/Java, no native code (16 KB page-size safe by construction). `minSdk 26`, `targetSdk 36`, edge-to-edge, predictive back. Parsing runs off the main thread; file IO on IO; link metadata is capped at 2 concurrent fetches. Release builds use full R8 and resource shrinking.

Files opened from other apps are copied into private storage — share grants are temporary, and recents must survive a reboot.

## Privacy

No account, no analytics, no tracking, no backup (`allowBackup=false`, data-extraction rules exclude everything). The network is used only for remote Markdown images, an explicitly shared https Markdown link, page metadata for saved links, and nothing else. Root, when granted, is used only for the keyboard flip.

## License

MIT. The tile icon is the `keyboard` glyph from [Tabler Icons](https://tabler.io/icons) (MIT), as in HyperOS-Keyboard-Picker. Tools combines Md, linked and HyperOS-Keyboard-Picker, all by the same author.
