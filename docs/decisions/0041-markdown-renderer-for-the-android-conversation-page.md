---
status: proposed
date: 2026-11-29
decision-makers: Oliver Kopp
---

# multiplatform-markdown-renderer for the Android conversation page

## Context and Problem Statement

The phone's conversation page (`dsn~android-conversation~2`) showed Claude's replies as written: `**bold**`, `#` headings and tables as pipes.
Claude answers in Markdown throughout, so the page read worse than the desktop's lane, which renders it (MADR 0040).
Compose has no Markdown view; what draws it?

## Decision Drivers

* Headings, lists, emphasis, code blocks and tables, as Claude uses them.
* Material 3 colors and typography of the app, selectable text.
* Compiles against the pinned Compose BOM (`2026.06.01`, the last one for `compileSdk 36`).
* License compatible with MIT.

## Considered Options

* `com.mikepenz:multiplatform-markdown-renderer-m3`
* commonmark-java and an own mapping to `AnnotatedString`
* An Android `WebView` per message

## Decision Outcome

Chosen option: **`multiplatform-markdown-renderer-m3`**, because it is a Compose-native renderer with a Material 3 binding, covers the block elements an own `AnnotatedString` mapping cannot (tables, code blocks, nested lists), and is Apache-2.0.

### Consequences

* Good, because one composable call per bubble; colors follow the theme.
* Bad, because the version is held at 0.41.0: later releases are built against Compose 1.12, which needs `compileSdk 37`. It moves together with the Compose BOM.
* Bad, because it brings JetBrains' `markdown` parser and `kotlinx-collections-immutable` into the APK.

### Confirmation

`ConversationPageTest` shows a reply with a heading and bold text and finds them without their marks.

## Pros and Cons of the Options

### commonmark-java and an own mapping

* Good, because the desktop's ChatPane already parses with commonmark.
* Bad, because inline styles are a few lines, but tables, code blocks and nested lists are layout, which is the renderer to be written.

### An Android `WebView` per message

* Bad, because a `WebView` per list item is heavy, sizes itself asynchronously and needs its own styling to follow the theme.
