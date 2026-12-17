# Architecture and files

Engine, painting, settings; where the code and tests are.

## Architecture

- `ArcsLanguage` (extension point `io.github.donquixote.codeblockarcs.language`, dynamic): per-language adapter.
  `id()` (settings key, never change), `displayName()`, `isApplicable(VirtualFile)` (UI thread, cheap, no PSI),
  `root(PsiFile)` (the language's PSI tree from the view provider), `blocks(root)` (read action, background).
- `ArcsLanguage.structure(root)` returns `ArcsStructure` (blocks + assignments + comment ranges).
- `ArcsBlock` (record from adapters): `range` (whole construct, used for nesting by containment and "caret inside"),
  `kind` (CONDITIONAL with `conditions` per branch, null = final else / LOOP / SCOPE / OTHER), `highlights` (matching
  keywords), `alsoActive` (null, or per branch another branch that certainly ran too, -1 = none), `alwaysRuns` (null,
  or per branch: runs whenever the block is reached, i.e. try and finally), `tags` (header of each branch + end;
  branch k content = between tag k and k+1 = what gets greyed), `anchors` (per tag, the offset whose line the curve
  meets, e.g. the `else` keyword when the tag starts at the `}` on the line above), `fallsThrough` (null = branches
  exclude each other; else per branch whether it may continue into the next one: branches connected to the caret's
  branch this way are not excluded), `endAnchors` (per tag the line where the previous branch's curve ends, for
  joints), `labels` (per branch its case labels / conditions, for parallel opening arcs), `caseGroups` (switch case
  groups / match arms: joints only with the setting), `openStart` / `openEnd` (missing start / end tag: the first /
  last tag is an empty placeholder, see missing-tags.md), `alternatives` (per branch: one of several alternatives of
  which at most one runs, among branches that fall through; the catches: with the caret in one, the others are
  excluded), `matches` (null = any highlight shows them all; else the matching rules, see `matching-keywords.md`),
  `classLike` (a class: fainter line), `heads` (per branch a parameter list / condition over several lines, see
  `curve-shapes.md`), `nonConditional` (per branch: thin solid line, see `line-styles.md`), `cases` (the outer block
  of a switch / match) and `branchEnds` (per branch where its greyed content ends, e.g. after the `break;`; both see
  `switch-match.md`). Every component is documented in the Javadoc.
- `CodeBlockArcsHighlighter`: language-neutral engine; conditions / scopes / assignments come from the adapter.
  Builds the model (adapter blocks sorted start asc / end desc, parents by containment, pre-order, scope index),
  branch states per caret, matched block, greying, painting. Caching per document modification stamp.
  `describe(...)` is a test hook printing states / matched / conditions / part states for a caret offset;
  `describeCurves(...)` builds the curves in a real test editor (style + top/bottom in line heights), so the drawing
  geometry is covered by tests too.
- `CodeBlockArcsEditorListener`: attaches caret + document listeners to editors of files any adapter handles (enabled or
  not, so toggling works without reopening); work via `ReadAction.nonBlocking(...).withDocumentsCommitted(...)
  .coalesceBy(...).finishOnUiThread(...)`.
- Painting: curves in editor content coordinates (negative x = gutter). Whole-document greedy highlighters per editor:
  `CustomHighlighterRenderer` (text area), `LineMarkerRendererEx` at `Position.CUSTOM` (gutter, translated by gutter
  width), `AreaProbe` at `Position.LEFT` (paints nothing, makes the left free painters area appear and reports its x),
  plus `TextTintPainter` / `GutterTintPainter` (see `class-background.md`) and `GlowPainter` (see `line-styles.md`).
  Dots placed along each `Path2D` by `paintDots`; solid lines: see `line-styles.md`. Curves recomputed per paint, only
  for blocks whose lines reach into the paint's clip (one line of margin, from the doc comment; exact, since a curve
  depends only on its own lines and its parent's, and the parent contains the block; test
  `testCurvesOutsideClipSkipped`); only connector x positions cached per line (`Layout.lineX`).
- Horizontal scrolling (user decision: an option): setting "Horizontal Scrolling" on the settings page,
  "Arcs stay in place" (default: the gutter painters draw at a fixed offset, so the gutter part of the arcs stays and
  the text-area part scrolls away with the code) or "Arcs follow the code" (`CodeBlockArcsSettings.fitWhenScrolled`;
  the prototype's "re-fit to the visible area"). Engine: `Layout.shift` = the visible area's x
  (`horizontalShift`), `tagX` moves every line left by it but not past the text start, so the curves are laid out as
  if the scrolled-out columns weren't there; the text-area painters translate by the shift. A `VisibleAreaListener`
  in `CodeBlockArcsEditorListener` repaints text area + gutter when x changes (only with the option). Test hook
  `describeCurveSpans`. Wording of the options (user): distinguishable but simple; users can try both.
- Gutter width: the default (user decision). With deep nesting at the same column (unindented code, templates with
  `<?php` at column 0) the arcs get squeezed. Rejected: widening the left free painters area, which needs internal API.
  Don't use internal APIs.
- `CodeBlockArcsSettings` / `CodeBlockArcsConfigurable` (Settings → Editor → Code Block Arcs; layout rules from the
  user: choices as radio buttons each with a line on what it does, checkboxes only for self-explanatory on/off like a
  language, language-specific options under that language's heading), `CodeBlockArcsColors` /
  `CodeBlockArcsColorSettingsPage` (Editor → Color Scheme → Code Block Arcs).

## Files

- `src/main/java/io/github/donquixote/codeblockarcs/`: `ArcsLanguage`, `ArcsStructure`, `ArcsBlock`, `ArcsCondition`,
  `ArcsAssignment`, `ArcsHeads`, `CodeBlockArcsHighlighter`,
  `CodeBlockArcsEditorListener`, `CodeBlockArcsColors`, `CodeBlockArcsColorSettingsPage`, `CodeBlockArcsSettings`,
  `CodeBlockArcsConfigurable`.
- `src/main/java/io/github/donquixote/codeblockarcs/php/`: `PhpArcsLanguage` (adapter), `PhpBlocks` (PSI → blocks).
- `src/main/java/io/github/donquixote/codeblockarcs/twig/`: `TwigArcsLanguage` (adapter), `TwigBlocks` (PSI → blocks);
  registered in `codeblockarcs-twig.xml` (optional `<depends>com.jetbrains.twig</depends>`).
- `src/main/java/io/github/donquixote/codeblockarcs/javascript/`: `JsArcsLanguage` (adapter), `JsBlocks` (PSI →
  blocks); registered in `codeblockarcs-javascript.xml` (optional `<depends>JavaScript</depends>`). Tests:
  `javascript/JsBlocksTest`, `CodeBlockArcsHighlighterJsTest`.
- `src/main/resources/META-INF/plugin.xml` (extension point, optional PHP and Twig dependencies),
  `codeblockarcs-php.xml` / `codeblockarcs-twig.xml` (adapter registration), `pluginIcon.svg`.
- `src/test/java/io/github/donquixote/codeblockarcs/php/PhpBlocksTest.java`: expected tags, highlights, conditions,
  assignments per sample. `src/test/java/io/github/donquixote/codeblockarcs/CodeBlockArcsHighlighterTest.java`: engine
  behaviour with `<caret>` samples.
- `src/test/java/io/github/donquixote/codeblockarcs/twig/TwigBlocksTest.java` (Twig tags, kinds, conditions,
  assignments) and `src/test/java/io/github/donquixote/codeblockarcs/CodeBlockArcsHighlighterTwigTest.java` (engine
  with Twig samples; in the engine's package because `describe` is package-private).
- `src/test/java/io/github/donquixote/codeblockarcs/`, per topic: `CodeBlockArcsShapesTest` and `CodeBlockArcsHeadsTest`
  (`curve-shapes.md`), `CodeBlockArcsFanTest` (`switch-match.md`), `CodeBlockArcsExitsTest` (`matching-keywords.md`),
  `CodeBlockArcsRenderTest` (PNGs for a look, `line-styles.md`).
