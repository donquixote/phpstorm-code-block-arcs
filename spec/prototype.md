# Prototype (`prototype/index.html`)

A standalone browser mockup (canvas) of editor + gutter for trying visual variants before porting them. Not part of the
build. This file: how it works, its samples, and the settings without a topic file. The prototype details of a topic
`X.md` are in `X.prototype.md`.

## How it works

- Live settings, exported as JSON; edited sample and settings are kept in localStorage (`codeBlockArcsPrototype2`).
  Color settings show a hex field. Most defaults follow the decisions in `spec/`.
- **PHP**: a tokenizer + brace matcher mimics `PhpBlocks` for braced syntax only (no alternative syntax; switch / match
  as outer + inner blocks, classes with the same rule as the plugin) and the engine's states / inference / matching.
- **Twig**: samples whose name starts with "Twig" use a Twig parser (`tokenizeTwig` / `parseTwig` / `twigCondition`,
  mimicking `TwigBlocks`: `x` / `endx` pairing also for unknown tags, else / elseif / `plural` as branch tags, kinds,
  conditions, `set`).
- **JavaScript**: samples whose name starts with "JavaScript" use `tokenizeJs` and the PHP parser with the flag `JS` set
  (mimicking `JsBlocks`: arrow functions and methods via `jsFunction`, identifiers as variables, `!a.b` negated, no
  braced-namespace rule; no regex literals, no destructuring assignments).
- **Missing start / end tags** get open arcs like in the plugin (`b.openStart` / `b.openEnd`, placeholder tags,
  `shapeOpen`; PHP: unclosed `{` at the end of the file, stray `}` at the top level; Twig: like `looseTags`).
- **Class background**: `paintClassBackgrounds`, `findDocs`; color per theme, setting "Class background" (`classBg`).

## Samples

A select above the text box picks a sample (`SAMPLES`), grouped by language; edits are kept per sample. Among them:
main sample, overlapping arcs with good / poor code style, blocks that always run, "Missing tags (while typing)" and
"Twig: missing tags", "JavaScript: nested closures" (callbacks in callbacks, functions returning functions, a module
wrapped in a function, promise chains, up to five levels), "JavaScript: nested classes" (class as static field, class in
a method, mixin).

## Horizontal scrolling

The canvas shows only the visible part (sticky in a content-wide `#inner`, native scrollbar); text area shifted by the
scroll position, gutter fixed; the resize handle right of the editor makes the view narrow enough to scroll. Setting
"Horizontal scrolling: arcs in the gutter" (`gutterScroll`):

- `stay` (default; the plugin's default): the gutter part of the arcs stays while the text-area part scrolls away.
- `scroll away` (rejected): the whole curves shifted in the gutter too, so the text-area part that scrolled out is
  redrawn in the gutter, clipped at the left edge of the arcs' area. The arcs move as one picture; user: looks funny,
  they move into the gutter while their code disappears.
- `re-fit to the visible area` (the plugin's option): curves laid out in screen coordinates as if the hidden columns
  didn't exist: tag targets shifted left by the scroll, not past the text area's left edge; `curveShift` in `render`.

## Checking without a desktop browser

- Screenshots: `npm i playwright` + `npx playwright install --with-deps chromium` in a scratch directory, then load the
  file and screenshot `#c`.
- Quick parser check without a browser: stub `document` / `localStorage` and run the script with Node.

Adapted from Twig Arcs' prototype, which also holds the rejected Twig-era variants (gutter columns, directional
connectors, ...).
