# Tools

One Android app, three tools. No account, nothing leaves the device.

- **Read** — a Markdown reader (from Md). Open or share `.md` files, paste text, or share a link. Tools handles Markdown in the share sheet and "Open with".
- **Links** — a link saver (from linked). Shared links are kept here; title, description, and site are fetched in the background (preview images are never downloaded). Search, manual add, duplicate detection, undoable delete, and HTML export included.
- **Keyboard** — the keyboard chooser in one tap (from HyperOS-Keyboard-Picker), from the tab or Quick Settings tile. With root, it flips directly between SwiftKey and Gboard. Without root, it opens the chooser.

The design system is Md's: warm paper, serif reading text, hand-drawn icons, one activity, ViewModels, no navigation library, no WebView.

## Install

Get the APK from GitHub Releases or a PR's `Tools-apk` artefact. Release builds share one signing key, so updates install over the old version. Test builds use a fresh key each run; reinstall to update one.

## What a share does

File shares always open in the reader. Plain text follows `ShareRouter` (tested in `ShareRouterTest`):

1. A single `.md` / `.markdown` / `.mdown` or GitHub raw/blob URL opens as a document. Any other single URL is saved as a link.
2. Short text wrapped around a URL ("Title\nhttps://…") is saved as a link.
3. Everything else opens as a document.

## Features

**Read.** Headings, lists, tickable task lists, blockquotes, code blocks with a copy button, tables, images from relative paths, `content://` siblings, and https, and links in browser tabs. Contents, in-document search, Read/Source switch, reading progress, share, copy Markdown. Theme (system/light/dark), text size (15–23sp). Recents keep the last 15 files.

**Links.** Save by sharing or by hand (URL + optional title). Duplicates are caught by canonical URL ("Already saved"). Tap to open, long-press to delete, Undo in the snackbar. Search by title, description, site, or URL. Export all links as one HTML file, or delete everything.

**Keyboard.** Current keyboard and both flip targets at a glance. "Open keyboard chooser" needs no permissions. Root flips run `ime set` and verify the setting changed; failures fall back to the chooser. The tile shows the current keyboard and what a tap switches to; long-press opens the chooser. Android 13+ can add the tile from the Keyboard tab.

## Build

Requires JDK 25 and Android SDK platform 37.2:

```bash
sdkmanager "platforms;android-37.2" "build-tools;37.0.0"
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
```

Local release builds are unsigned unless signing is set below.

## CI and releases

`.github/workflows/build.yml` (Ubuntu 26.04, JDK 25):

- Every PR runs tests, lint, and a signed release build in one Gradle invocation. It verifies the APK and uploads it as `Tools-apk`.
- A `v*` tag or manual `release_tag` publishes a GitHub Release with the APK and checksums. No AAB is built — Tools is sideloaded, not Play-distributed. Releases require the signing secrets and fail fast without them. The version comes from the tag: `v1.2.3` → `1.2.3` / `1002004`.

Signing (once): create a keystore outside the repo, base64-encode it, and add `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` as secrets. Local signed builds: set the `TOOLS_KEYSTORE_*` env vars, or use an untracked `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Never commit the keystore.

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

Pure Kotlin/Java, no native code. `minSdk 26`, `targetSdk 36`, edge-to-edge, predictive back. Parsing and file IO run off the main thread; metadata fetches are capped at 2 concurrent. Release uses full R8 and resource shrinking.

Opened files are copied into private storage: share grants are temporary, and recents must survive a reboot.

## Privacy

No account, analytics, tracking, or backup (`allowBackup=false`; data-extraction rules exclude everything). Network use: remote Markdown images, shared Markdown links, and metadata for saved links. Nothing else. Root, when granted, is used only for the keyboard flip.

## License

MIT. The tile icon is the `keyboard` glyph from [Tabler Icons](https://tabler.io/icons) (MIT), as in HyperOS-Keyboard-Picker. Tools combines Md, linked and HyperOS-Keyboard-Picker, all by the same author.
