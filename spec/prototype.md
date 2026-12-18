# Prototype (`prototype/index.html`)

The prototype is a standalone page for the browser that mimics the editor and the gutter on a canvas. It is used to
try visual variants before they are ported to the plugin, and it is not part of the build. This file describes how it
works, its samples, and the settings that have no topic file of their own. The prototype details of a topic `X.md` are
in `X.prototype.md`.

## How it works

- The settings take effect immediately and can be exported as JSON. The edited sample and the settings are kept in the
  browser's localStorage (`codeBlockArcsPrototype2`). Color settings show a field for the hex value. Most defaults
  follow the decisions in `spec/`.
- **PHP:** a tokenizer and a brace matcher mimic `PhpBlocks`, for the brace syntax only. The alternative syntax is not
  supported. `switch` and `match` are an outer and an inner block, and classes follow the same rule as in the plugin.
  The prototype also mimics the engine's states, inference and matching keywords.
- **Twig:** samples whose name starts with "Twig" use a Twig parser (`tokenizeTwig`, `parseTwig`, `twigCondition`) that
  mimics `TwigBlocks`: it pairs `x` with `endx` also for unknown tags, has `else`, `elseif` and `plural` as branch
  tags, and handles the kinds, the conditions and `set`.
- **JavaScript:** samples whose name starts with "JavaScript" use `tokenizeJs` and the PHP parser with the flag `JS`,
  which mimics `JsBlocks`. Arrow functions and methods are found by `jsFunction`, identifiers count as variables, and
  `!a.b` is a negation. The rule for namespaces with braces does not apply. Regular expression literals and
  destructuring assignments are not supported.
- **Missing start or end tags** get open arcs as in the plugin (`b.openStart`, `b.openEnd`, placeholder tags,
  `shapeOpen`). In PHP, this covers a `{` that is still open at the end of the file and a stray `}` at the top level.
  In Twig, it works like `looseTags`.
- **Class background:** `paintClassBackgrounds` and `findDocs`, with a color per theme and the setting "Class
  background" (`classBg`).

## Samples

A select box above the text area picks a sample from `SAMPLES`, grouped by language. Edits are kept per sample. Among
them:

- the main sample;
- overlapping arcs with good and with poor code style;
- blocks that always run;
- "Missing tags (while typing)" and "Twig: missing tags";
- "JavaScript: nested closures": callbacks in callbacks, functions that return functions, a module wrapped in a
  function, and promise chains, up to five levels deep;
- "JavaScript: nested classes": a class as a static field, a class in a method, and a mixin.
- "Ternaries", "Twig: ternaries" and "JavaScript: ternaries": the greying of ternary branches, see
  `branches-and-states.prototype.md`.
- "One line", "Twig: one line" and "JavaScript: one line": blocks on one line, which get no arc but greying, matching
  keywords and exit points, see "The arcs" in `branches-and-states.md`.

`prototype/export-examples.js` writes the samples to files in `examples/`, which is not tracked by git, so they can be
opened in the IDE. Its comment explains how it treats files that were edited by hand. When to run it is in `AGENTS.md`.
The code of the samples must not cause inspection problems in the IDE, see `examples.md`.

## Horizontal scrolling

The canvas shows only the visible part. It is sticky inside `#inner`, which is as wide as the content, so the browser
shows a normal scrollbar. The text area moves with the scroll position, and the gutter stays. The handle to resize the
editor, on its right, makes the view narrow enough to scroll.

Setting "Horizontal scrolling: arcs in the gutter" (`gutterScroll`):

- `stay` (default, and the plugin's default): the part of the arcs in the gutter stays, and the part in the text area
  scrolls away.
- `scroll away` (rejected): the whole arcs move in the gutter too. The part that scrolled out of the text area is drawn
  in the gutter, cut off at the left edge of the arcs' area. The arcs move as one picture. The user found that it
  looks funny: the arcs move into the gutter while their code disappears.
- `re-fit to the visible area` (an option in the plugin): the arcs are laid out on the screen as if the hidden columns
  did not exist. The targets of the tags move left with the scroll, but not past the left edge of the text area. The
  code is `curveShift` in `render`.

## Checking without a desktop browser

- Screenshots: in a scratch directory, run `npm i playwright` and `npx playwright install --with-deps chromium`. Then
  load the file and take a screenshot of `#c`.
- A quick check of the parser without a browser: replace `document` and `localStorage` with stubs and run the script
  with Node.

The prototype was adapted from the prototype of Twig Arcs. That one also contains the variants that were rejected in
the time of Twig Arcs, such as gutter columns and directional connectors.
