# Tools

One small Android app with three tools, all on-device and no account:

- **Read** (from Md) — a Markdown reader. Share a `.md` file to Tools, open one
  from a file manager, paste text, or share a https link; it renders as
  formatted text. Tools registers for Markdown files, so "Open with Tools"
  and the share sheet both work.
- **Links** (from linked) — a link saver. Share an http/https link to Tools
  and it is kept in the Links tab, with page title/description/site fetched
  in the background (preview images are never downloaded). Search, manual
  add, duplicate detection, undoable delete, and a self-contained HTML export
  (plus copy-all-URLs) are included.
- **Keyboard** (from HyperOS-Keyboard-Picker) — open Android's native keyboard
  chooser in one tap from the Keyboard tab or the Quick Settings tile. With
  root (KernelSU/Magisk) granted to Tools, the tile and the tab can flip
  straight between SwiftKey and Gboard; without root they fall back to the
  chooser. Root is optional and is used only for the flip.

The design system, architecture and language are Md's: warm paper palette,
serif reading text, hand-drawn line icons, one activity, ViewModels with a
single state flow per tool, no navigation library, no WebView, no account,
no analytics, no backup.

## Install

Download the APK from GitHub Releases — or from any pull request's
`Tools-apk` workflow artefact — and install it. CI builds on every pull
request produce a signed, ready-to-install release APK (see CI below).

Updates install normally when a new build has the same signing key as the
installed one and a higher version code. Release builds use one stable key
from GitHub Secrets; test builds made without that key use a fresh ephemeral
key per run, so installing a second test build over the first needs a
reinstall.

## Which tab gets a share?

One app receiving shares has to decide what shared text means. File shares
always open in the reader. Plain text is classified by `ShareRouter`
(unit-tested in `ShareRouterTest`):

1. A single URL is a document when it looks like Markdown (`.md` /
   `.markdown` / `.mdown` path, a GitHub blob/raw link); otherwise it is
   saved as a link.
2. Text wrapping a URL in at most three lines, with no Markdown structure
   ("Title\nhttps://…"), is saved as a link.
3. Everything else — Markdown source, long notes, prose with a link —
   opens as a readable document.

## Features

### Read (Md)

- Opens files from the share sheet, a file manager ("Open with"), the in-app
  picker, recents, pasted/shared text, or a shared https link. GitHub blob
  links become raw links automatically.
- Renders headings, paragraphs, lists, tickable task lists, blockquotes, code
  blocks with a copy button, tables, images, and links (browser tabs).
- Images load from relative paths, `content://` siblings, and https URLs.
- Reader tools: contents from headings, in-document search, Read/Source
  switch, reading progress, share the file back out, copy the source.
- Settings: theme (system/light/dark), text size (15–23sp), reopen the last
  file on launch. Recents keep the last 15 files.

### Links (linked)

- Save from the share sheet or manually (URL + optional title, with the
  keyboard Next/Done flow). Duplicates are detected by canonical URL and
  reported as "Already saved".
- Cards show site, title, description, URL and date; tap opens, long-press
  deletes (with confirmation and Undo).
- Search by title, description, site or URL.
- Export everything as a self-contained HTML file (copyable URL list
  included), copy all URLs to the clipboard, or delete all links.

### Keyboard (HyperOS-Keyboard-Picker)

- "Open keyboard chooser" button and Quick Settings tile open Android's own
  picker, including the measured timing/retry behaviour that makes it
  reliable on Android 15 / HyperOS.
- Optional root flip between SwiftKey Beta and Gboard, verified against the
  actual setting after `ime set`; any failure falls back to the chooser.
- The tile shows the current keyboard and what a tap switches to; long-press
  opens the chooser. On Android 13+ the Keyboard tab can also request the
  tile directly.

## Build locally

Requires JDK 25 and Android SDK platform 37.2:

```bash
sdkmanager "platforms;android-37.2" "build-tools;37.0.0"
./gradlew :app:testDebugUnitTest :app:lintRelease     # tests + lint
./gradlew :app:assembleRelease                        # release APK (+AAB via bundleRelease)
```

`keystore.properties` in the repo root is optional locally. Without it, and
without the `TOOLS_*` environment variables below, release builds are
unsigned. That is expected.

## CI and releases

`.github/workflows/build.yml` (Ubuntu 26.04, JDK 25, Gradle 9.9.4 wrapper):

- Every pull request builds a fully optimised, signed release APK and AAB —
  ready to install from the `Tools-apk` artefact — plus unit tests, lint,
  `zipalign -P 16` and `apksigner` verification, signer SHA-256 in the run
  summary, and SHA-256 checksums. One Gradle invocation runs it all in
  parallel with the build cache; fork PRs get a read-only cache.
- Push a `v*` tag, or run the workflow manually with a `release_tag` such as
  `v1.0.0`, to publish a GitHub Release. Publishing requires the signing
  secrets and fails fast without them; the version comes from the tag
  (`v1.2.3` → versionName `1.2.3`, versionCode `1002004`).
- `.github/workflows/screenshots.yml` is manual-only: it boots an emulator,
  installs the debug APK and captures each tab and the reader as PNGs.
  Emulator runs are too slow/flaky to gate every PR.

Signing setup (one time): generate a keystore outside the repo, base64-encode
it, and add `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` as repository secrets, exactly as
in Md's README. Local builds can use `TOOLS_KEYSTORE_FILE`,
`TOOLS_KEYSTORE_PASSWORD`, `TOOLS_KEY_ALIAS`, `TOOLS_KEY_PASSWORD`, or a
`keystore.properties` file. Never commit the keystore.

## How it works

| File | Role |
| --- | --- |
| `MainActivity.kt` | Hosts Compose, routes every intent (files → reader, text → router, tab extra → tab) |
| `ui/ToolsApp.kt`, `ui/ToolsViewModel.kt` | Scaffold, bottom bar, snackbar host, selected tab |
| `ui/ReaderTab.kt`, `ui/ReaderViewModel.kt` | Md library + reader, search, contents, source mode |
| `ui/DocumentView.kt`, `ui/InlineText.kt` | Block/inline rendering, code highlighting |
| `core/MarkdownConverter.kt`, `core/Model.kt` | CommonMark AST → block model (Md) |
| `ui/LinksTab.kt`, `ui/LinksViewModel.kt` | linked library, dialogs, export |
| `core/LinkCanonicalizer.kt`, `PageMetadata*.kt`, `HtmlExporter.kt` | URL rules, metadata fetch/parse, HTML export (linked) |
| `ui/KeyboardTab.kt`, `ui/KeyboardViewModel.kt` | Current keyboard, chooser launch, flip, tile request |
| `keyboard/PickerActivity.kt` | The chooser window and its timing/focus lifecycle |
| `keyboard/PickerTileService.kt`, `KeyboardFlip.kt` | QS tile; optional root `ime set` flip |
| `core/ShareRouter.kt` | Document-vs-link classification for shared text |
| `data/DocumentStore.kt`, `data/LinkStore.kt` | Private on-device storage (settings, recents, links) |

Decisions worth knowing:

- Pure Kotlin/Java, no native libraries: 16 KB page-size safe by
  construction; `minSdk 26`, `targetSdk 36`, edge-to-edge, predictive back.
- Shared/opened files are copied into private storage — share grants are
  temporary, and recents must survive a reboot.
- Parsing runs on a background dispatcher, file IO on IO, link metadata with
  a 2-request semaphore. Release builds use full R8 + resource shrinking.

## Privacy

No account, no analytics, no tracking, no backup (`allowBackup=false` plus
data-extraction exclusions). Network use is only what the features need:
remote Markdown images, an explicitly shared https Markdown link, and page
metadata for links you choose to save. Root, when granted, is used only for
the keyboard flip.

## License

MIT. The Quick Settings tile icon is the `keyboard` glyph from
[Tabler Icons](https://tabler.io/icons) (MIT), as in
HyperOS-Keyboard-Picker. Tools combines the codebases of Md, linked and
HyperOS-Keyboard-Picker by the same author.
