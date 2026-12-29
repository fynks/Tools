# Welcome to Tools

Tools renders Markdown files as formatted text. Share any `.md` file to Tools, or open one from a file manager, and it opens here in the Read tab. Tools also keeps your saved links and your keyboard picker — the other tabs at the bottom.

## Text

Headings, **bold**, *italic*, ~~strikethrough~~, `inline code`, and [links](https://commonmark.org) all render as text you can select and search. It parses Markdown with CommonMark and draws it with Compose. There is no WebView.

- Lists work, including nested items
- Task lists you can tick while reading
  - [ ] Tick this one
  - [x] This one is done
- Numbered lists, blockquotes, and rules

> Blockquotes look like this.

### Code

Code blocks show the language and have a copy button:

```kotlin
fun greet(name: String): String {
    return if (name.isBlank()) "Hello, reader" else "Hello, $name"
}
```

### Tables

| File | Opens from | Images |
| --- | --- | --- |
| `notes.md` | Share sheet, files app | Relative paths, content URIs, https |
| `README.md` | Any file manager | Scrolls sideways when wide |

---

## Tools

1. The list icon opens the contents of the document.
2. The search icon finds text. Try searching for `Markdown`.
3. Read/Source at the top switches between the rendered page and the raw file.
4. Reading settings (in the overflow menu) set the theme and text size.

Opened files are copied into Tools' storage on this device. Remove them from recents on the home screen when you no longer need them.


## Links and Keyboard

- Share any link to Tools and it is saved in the Links tab — unless it is a `.md` link, which opens here as a document.
- The Keyboard tab opens Android's keyboard chooser, and with root granted flips between SwiftKey and Gboard. The Quick Settings tile does the same from the shade.
