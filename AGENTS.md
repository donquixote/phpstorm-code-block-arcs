# AGENTS.md: Code Block Arcs (JetBrains plugin, PHP first)

Context for coding agents continuing work on this project. Read this first, then `README.md`.

Repo `github.com/donquixote/phpstorm-code-block-arcs` (git remote `origin`), Marketplace
`plugins.jetbrains.com/plugin/36837-code-block-arcs`; locally `~/projects/phpstorm/plugins/twig-block-tree`. This git
history used to hold **Twig Arcs**, the Twig-only predecessor (never released; repo
`github.com/donquixote/phpstorm-twig-arcs`, git remote `twig-arcs`, left at its state before the split). Code Block
Arcs was developed in an untracked subdirectory `code-arcs/` and replaced Twig Arcs here on 2026-12-04; the last Twig
Arcs state is tagged `TWIG_ARCS_FINAL`. Everything needed to continue is in this file; the Twig Arcs
AGENTS.md (`git show TWIG_ARCS_FINAL:AGENTS.md`) has more design history of the shared painting engine and the Twig
PSI shape.

## Open questions (next session)

Decided so far: see the sections below (joints, parallel opening arcs, attributes, line style, caret areas, try/catch).
Still open:

Done (2026-11-30): tried in the real IDE (looks good; settings dialog reworked; branch arcs of a block aligned);
gutter widening dropped (see "Gutter width" under Architecture); name, id, repo and the short display name decided
(see "Naming"); Twig decided (see "Twig: decided split").
Done (2026-12-01): the Twig `{% %}` / `{{ }}` / `{# #}` backgrounds were extracted into the separate plugin Twig Tag
Backgrounds (see "Twig: decided split"); nothing to do here except not adding backgrounds.
Done (2026-12-04): this code replaced Twig Arcs in the Twig Arcs repo (see the top); build, tests and `verifyPlugin`
pass there.
Done (2026-12-06): the Twig adapter (see "Twig adapter (`twig/TwigBlocks.java`)" below); plugin.xml description,
README and change notes mention Twig.
Done (2026-12-06): missing start / end tags (see "Missing tags" below).
Done (2026-12-07): the user tried the Twig adapter and the missing-tag arcs in the real IDE: looks fine.
Done (2026-12-07): icon kept (Twig Arcs' icon fits every language; user decision). Only fix: both arcs' dot
spacing 5.24 → 5.2, because 5.24 left the last dot 0.01 before the arc's end (length 26.21 = 5 × 5.2421), so renderers
dropped it. Variants compared and not taken: fewer / bigger dots, solid lines. No per-size icons: the IDE only knows
`pluginIcon.svg` + `pluginIcon_dark.svg` (none so far; the light one is used on dark themes too).

Done (2026-12-13, prototype): switch / match redesigned: one arc per case / arm from the switch / match line (see
"Switch / match rethought" under Files → prototype). Next: port it to the plugin, as decided below.

**Plan for porting the switch / match fan to the plugin** (user decisions 2026-12-14; all done 2026-12-14, see
"Switch / match as one arc per case"; tried in the IDE 2026-12-15: fine):
1. Done (2026-12-14, `CodeBlockArcsShapesTest`): the two geometry fixes from the prototype: `outlineMulti` without the one-line cap (radius = half
   the room below the last opening; long groups get big curves, a visible difference, intended) and the `outlineXY`
   guard (ends further apart than the height: the turns share the height, a horizontal piece covers the rest).
2. Done: both drawings, chosen by a setting (radio buttons, each with a line on what it does): one arc per case / arm
   (the fan, default) and one arc per case group / arm (the current drawing; `caseJoints` stays as its sub-option).
   One of them may be removed later, after trying the fan in the IDE; say so in AGENTS.md.
3. Done: the fan without sub-settings: overlapping arcs (shared trunk), always the thin outer arc to `}`. The turn into
   each case is a solid line "growing thicker and stronger": from the neutral parts' style (`Line.PLAIN`: 1px, 30%,
   40% with the caret inside; the switch's color) to the dots' width (1.5 / 2.5px), full opacity and the case's
   color; where it leaves the shared vertical line, it only adds the missing opacity. States as in the prototype.
4. Done: multi-line heads: with the fan always an own head arc + counter arc (not controlled by `headArcs`); the per-group
   drawing keeps its heads as now. Maybe later: the S curve instead of the heart for functions / conditions too
   (check a parameter list much longer than the body, and a body that is just `{}`).
5. Done: match arms with values on several lines: always the inverse S, also with only two value lines; it continues
   with the growing line's end width / opacity.
6. Done: PHP (switch, match) and JavaScript / TypeScript (switch), same rules; the setting is shared by all languages.
7. Not ported: rivers, side rivers, one arc per case to the group's end (prototype only).
8. Tests with fixtures covering the prototype's "Switch and match" sample (also in the untracked
   `examples/php/switch-and-match.php`); change notes in the unreleased 0.3.0 entry.
9. Done: greying in case groups / match arms (prototype setting `caseGrey`): both modes as a setting (radio buttons), for
   both drawings; default: a case / match value greyed when excluded, the code under it unless reached by falling
   through, `=>` greyed only with the result. Also fix: an excluded group's `break;` /
   `return ...;` and an arm's comma are greyed with it.

Done (2026-12-07): JavaScript + TypeScript adapter (see "JavaScript / TypeScript adapter" below). Tried in the IDE
2026-12-15. In the prototype too (samples "JavaScript: ...").

Done (2026-12-15): the user tried everything listed as "Not yet tried in the IDE" up to v0.3.0 (JS / TS, class
background, head arcs, clipped painting, switch / match fan, double loop lines, exit keywords): looks fine.

In a fresh yolobox: `sudo apt-get install -y openjdk-21-jdk-headless` (no JDK in the image; run `sudo apt-get update`
first if the package is not found; Node is there for prototype checks).

## Purpose

The same visualization as Twig Arcs, for other languages, starting with PHP:

1. **Curves**: every block gets dotted curves left of its tags (the lines where branches start/end), **one curve per
   branch**, so if/elseif/else looks like an inverted "3". A branch curve is a half circle if it fits between the tag
   and the left limit, otherwise a vertical line at the limit with a quarter circle at each end. Available space =
   indentation + gutter up to its LEFT free painters area; nested curves stay `NEST_STEP` right of the curve of the
   parent *branch* they are in, and their radius is at most that curve's (see "Radius limited by the parent"). All
   branches of a block start at the same x (user decision 2026-11-30): the leftmost
   of the block's tag / end / opening lines; a tag further right (e.g. one `case` indented more) gets a longer
   horizontal connector instead of an arc shifted right. Round dots: `DOT` 1.5px + `DOT_GAP` 2.5px; caret's
   branch `DOT_ACTIVE` 2.5px + `DOT_GAP_ACTIVE` 1.5px. Colors: `DEFAULT` blue = blocks without the caret,
   `ACTIVE` green = caret's branch, `OPPOSITE` red = excluded branches.
   **States stop at function level** (user decision 2026-12-12): only the blocks up
   to the innermost function / method / closure / class around the caret get states (engine: `aroundFunction`;
   prototype: `home` in its state code); blocks around it (the enclosing function or class, an `if` around a closure) behave as if the caret
   were outside them: no green branch, nothing red or greyed, no inference facts. So only the current function is
   green, not the function or class it is in. **Except the class of a method** (user decision 2026-12-13): with the
   caret in a method, its class is active too (its direct parent; nothing around that class, and not with the caret
   in a closure inside the method).
2. **Greyed text**: content of excluded branches gets `EXCLUDED_TEXT` (falls back to `NOT_USED_ELEMENT_ATTRIBUTES`).
   Blocks inside an excluded branch are unreachable: their arcs are grey (the greyed text's color), not red (user
   decision 2026-12-12; red means "the alternative to what runs here", and a nested block is no alternative, just
   unreachable; low opacity was tried as well). Engine: state `UNREACHABLE` (prototype: `'unr'`), color key
   `UNREACHABLE` "Blocks inside excluded branches (unreachable)" (user decision: an own key), default the greys of
   "Unused symbol" (`#808080` / `#6f737a`; a color key can't inherit from a text style). The greyed text keeps
   `EXCLUDED_TEXT` → "Unused symbol": that is also what the debugger uses for code it predicts to be unreachable
   (`DfaAssistBase`, PHP debugger setting "Gray out blocks of code that are predicted to be unreachable"), so no
   new text style (user question 2026-12-13). Before: all red (Twig Arcs' inference commit `3b15fcc`, never a user
   decision).
   The greyed text is on layer `ADDITIONAL_SYNTAX + 1` (fixed 2026-12-14): on `ADDITIONAL_SYNTAX` itself, the IDE's
   semantic highlighting (PHP's `$this`, method / function calls, parameters) sometimes won, so e.g.
   `$this->log(...)` in an excluded branch stayed black. Below warnings / errors, so those still show.
   **try/catch/finally** (user decisions): caret in `try`: catches blue (default). Caret in a
   `catch`: that catch *and the try* are green, other catches **red** (excluded, content greyed; user decision
   2026-12-12; `ArcsBlock.alternatives` marks the catches). Caret in `finally`: the try green too (the user
   only specified catch; finally follows the same logic, "the try certainly ran"). **`finally` is green whenever the
   try is known to run**: caret in try / any catch / finally, or caret *after* the block when `certainlyReached`
   holds for it (its own branch is the caret's, or all enclosing blocks up to that one are certainly taken ifs; so a
   try inside a loop or an undecided if before the caret stays blue; caret before the try: blue, an early return could
   skip it). After the block the try turns green as well (user decision; also after a try/catch without finally),
   via `alwaysRuns` = [try, …, finally]. The user allowed this simplification of "finally is active if the parent
   branch is active and the try will be reached".
   Generic: `ArcsBlock.alsoActive` (per branch, another branch shown active too), `ArcsBlock.alwaysRuns` (per branch,
   runs whenever the block is reached). `certainlyReached` only counts the
   caret's own branch, not an also-active one (an exception may have left the try early).
3. **Matching keywords** (rules: user decisions 2026-12-15, in the plugin and the prototype): with the caret on a
   *trigger* token (inside it or right next to it, as the IDE's "Identifier under caret"), what the block's rule shows
   gets `MATCHED_TAG` (falls back to `IDENTIFIER_UNDER_CARET_ATTRIBUTES`, see (b)). Only tokens trigger, never the
   line-based caret areas of feature 5 (indentation before a tag, the rest of the end tag's line, conditions /
   parameters / case values): those only decide which block / branch the caret is in (states, greying). (Before
   2026-12-15 the whole tag areas triggered: a misunderstanding when it was built; in a switch almost every click lit
   up every `case` and `break`.) Rules per construct:
   - **if / elseif / else, try / catch / finally, classes, Twig** (default, `ArcsBlock.matches` null): any of the
     block's `highlights` (keywords, braces / colons, end keyword; Twig: the whole tags; with `headArcs` also the `(`
     `)` of a head over several lines) shows all of them.
   - **Functions, loops** (feature 6): the main keyword (`function`, `for`, `foreach`, `while`, `do`; JS: a method's
     name, it has no keyword, an arrow function's `=>`, not `async`) or a brace / the end keyword (`endforeach;`)
     shows the keyword, the braces and the exit keywords. Not the modifiers, a PHP function's name, the parameters /
     condition, do-while's `while`, an exit keyword.
   - **Switch**: `switch` or a brace shows `switch`, the braces, every `case` / `default` and the switch's exits. A
     `case` / `default` shows itself and the exits reachable from it: up to the next group's first case (falling
     through the later cases of its group) or the switch's end. An exit keyword (the groups' `break;` etc.): nothing.
     The terminators are no longer in the switch's `highlights` (they are exits).
   - **Match**: `match` or a brace shows `match`, the braces and every `=>`; a `=>`: nothing (user decision).
   When two triggers qualify (`}}`): the one the caret is inside, then the one before the caret (as the IDE's brace
   matching), then the one after it; among those the shortest. The IDE's brace matching (layer 6001,
   `BraceHighlightingHandler.LAYER`) is painted over ours (`LAYER` = SELECTION − 1; user 2026-12-15): why braces
   trigger at all (user): at the end of a block the `}` shows the exits without scrolling up to its start, and the
   native brace pair alone is less useful with the block already green.
   Engine: `ArcsBlock.Match` (triggers, `withHighlights`, shows; `withMatches`, `withExits(extra, exits)`,
   `caseMatches` shared by PHP and JS), `Block.matches` (`Rule`), `matchedAt`, `Result.matched`. Tests:
   `CodeBlockArcsExitsTest`, `testMatchingKeywordsTrigger` / `testMatchingKeywordsAdjacentBraces`.
   Prototype (defaults = the plugin's): `rulesOf` / `matchedShows` in `render` (`window.matchedShows` for headless
   checks), `b.braces` / `b.exitEntry` from `exitPoints`. Settings with the variants tried: "Matching keywords: shown
   with the" (`matchTrigger`: keyword or brace / anywhere on a tag's lines, the old behaviour), "Exit keywords: shown
   with the caret" (`exitTrigger`: main keyword or a brace / only the main keyword, tried 2026-12-14 / also modifiers,
   name and braces; a saved "only the main keyword" becomes the new default), "Switch / match: the caret on a case or
   =>" (`caseMatch`: the rules above / any case, break or => shows every keyword; only with `matchTrigger` keyword or
   brace). Checked headless with Playwright (`page.evaluate`: set `#src`, `caret`, `render()`, read
   `window.matchedShows`) against the plugin tests' samples.
   (b) **Color**: "Matched brace" is fine for a
   single `}` but too strong for whole keywords (Light `#93d9d9`, Dark bold); inherit from
   `IDENTIFIER_UNDER_CARET_ATTRIBUTES` instead (Light `#edebfc`, Dark `#373b39`: the IDE's own usage / exit point
   highlighting, the same kind of feature). Done in the plugin and the prototype (user: "clearly better"; the
   "Matched brace" options were dropped from the prototype). Prototype setting "Matching keywords: color" (`matchColor`:
   "Identifier under caret", values from PhpStorm 2026.1's Light / Dark schemes, or custom). (c) PHP / JS keep the
   highlight (user decision 2026-12-15: with the new color and trigger it is useful; without it, the caret on `if`
   shows nothing, so finding the `elseif` / `else` of that `if` takes thought).
   PHP: keywords + braces / colons + end keyword (`if { } elseif { } else { }`), not the conditions. The user asked
   for this: the IDE's brace matching only pairs one brace, and in Drupal style the `{` is at the end of a long line.
4. **Condition inference** (ported from Twig Arcs, for every language): the caret's branch in a CONDITIONAL block
   gives facts (earlier conditions false, own condition true). Other CONDITIONAL blocks with the same condition key
   are decided branch by branch: known true → `INFERRED` ("taken if reached": dots alternate between `INFERRED`
   color/`DOT_ACTIVE` and `DEFAULT` color/`DOT`), rest and known-false → excluded; unknown → stop. It becomes `ACTIVE`
   (*certainly taken*) when every enclosing block up to the first one containing the caret is a CONDITIONAL whose
   branch around it is certainly taken, and that caret block's branch around it is the caret's branch. Facts only
   apply between blocks with the same `scope` (nearest enclosing LOOP or SCOPE block) and not across an
   `ArcsAssignment` of a variable of the condition. Blocks with `fallsThrough` (switch, try) neither give nor take
   facts. The condition texts are not highlighted (user decision 2026-12-14: the pale yellow background of
   `MATCHED_CONDITION`, "Condition that decided another block", was distracting and looked like an error; removed
   with its color key and the `colorSchemes/*.xml` that only held its default; the prototype keeps it as the
   checkbox "Highlight the matching conditions", now off by default).

5. **Caret-sensitive areas** (user rules; they decide which block / branch the caret is in, **not** when the matching
   keywords show: see feature 3): a tag preceded only by indentation counts from the start of its line
   (caret in the indentation before `if`, `} else {`, `case`, `}`, `public static function`, `final class`: on that
   tag / in that branch / in the block; for declarations the tag starts at the first modifier on the keyword's line,
   `PhpBlocks.declarationStart`, so `public` etc. count; anything else before it on the line, e.g. an attribute
   `#[Pure] public function` or `$f = static function`, is not part of the tag, so the caret there is not on the
   declaration (user decision); attributes / doc comments on lines above don't count either); the
   end tag counts to the end of its line (caret after the final `}` or after a group's `break;` on that line: still
   inside). Where the previous part ends on one line and the next starts on another (`}` / `else`, `break;` /
   `case`, `,` / next arm), the next branch starts at its keyword line, so the caret after the `}` or `break;` is in
   the part that ends there. Lines in between belong to **no** part (user: a blank line after a case's `break;` is
   not part of the case): the caret there is not inside the block, like after its final `}` (no states, no matching
   highlight there anyway; the enclosing switch stays active). **Except comment lines directly above a keyword line** (no blank
   line between; user decision): they belong to the part below (`else` branch, case group, arm), and comment lines
   directly above a block's first line (`if`, a function's doc comment, ...) belong to the block. Engine:
   `Block` `caretRange` / `bounds` / `gaps`, `holds()`, `branchAt()` uses `bounds`, `leadLine()` with the
   adapter's comment ranges (`ArcsStructure.comments`). Prototype: `caretAreas()`, `holds()`.

6. **Exit points** (user request 2026-12-14, in the plugin and the prototype; triggers: see feature 3): a function's
   exit *keywords*: PHP `return`, `throw`, `yield` (+ the `from` of `yield from`), `exit`, `die`; JS `return`,
   `throw`, `yield` (+ the `*` of `yield*`, via `JSFunctionExitPoint`). Not those of nested functions / closures /
   classes. Loops the same with the `break` / `continue` that leave / continue them (PHP: `break n` counts loops and
   switches, as PHP does; JS: `getStatementToBreak()` / `getStatementToContinue()`, so labels work; so a plain
   `break;` in a child loop doesn't count, a `break 2;` / labeled break there does), also those that leave or
   continue a loop around it (`break 2;` / `continue 2;` in the loop itself: they leave it too; user 2026-12-14;
   the target contains the loop), and every `return` / `throw`
   (PHP also `exit` / `die`; not `yield`) inside them at any depth (user 2026-12-14: they leave the loop too).
   **Switch** the same as a loop (user 2026-12-14; a JS `continue` inside continues the loop around, so it counts;
   PHP counts the switch as a level for `continue` too). Not match. Nothing from the caret on an exit keyword: there
   the IDE's own `PhpHighlightExitPointsHandler` (`highlightUsagesHandlerFactory`, starts only on `return` / `throw` /
   `yield` / `yield from`) highlights whole statements incl. values; ours shows keywords only.
   Adapters: `PhpBlocks.exitKeywords` / `breakingExits` (loops and switch), `JsBlocks.functionExits` /
   `breakingExits` / `methodName`. Prototype: `exitPoints` in `parse` (on tokens: `bodies` records the braced bodies
   of functions, classes, loops and switches; no alternative syntax), checkbox `exitKeywords` (default on) under
   "Text". Tried in the IDE 2026-12-15 (with the old triggers).
## Decisions (from the planning discussion with the user)

- **Tangential joints** (user, 2026-12-13): wherever two arc parts meet (a turn and a vertical line, an opening
  arc and its group's curve, an inflow and a river, a connector and a turn), they meet tangentially: same point,
  same direction, no corner. To build a joint, solve for it: a circle that meets a straight line tangentially has
  its center on the perpendicular at the meeting point; two circles that meet tangentially have their centers on
  one line through the meeting point (internally tangent: center distance = difference of the radii; externally,
  e.g. a counter arc: = their sum). If the radii fit nowhere, make them smaller or add a straight piece (e.g. a
  horizontal connector) rather than accept a corner. The only intentional corners: 90° at the heart (parameter list
  / condition over several lines, `) {` on one line) and 180° where the arcs of two conditional branches meet on one
  line (e.g. `} else {`). Check every new shape for this, also in edge cases (short groups, little height, cases
  right after `switch`, a last value on the closing line).
- **One multi-language plugin** (not one plugin per language): the painting engine, colors and settings are shared;
  only block detection is per language. Language support is loaded through optional dependencies
  (`<depends optional="true" config-file="codeblockarcs-<lang>.xml">`), so the plugin installs in any IDE that has at
  least one supported language. Hence a generic name and id (the plugin id can never change once published).
- **Twig: handled here** (decided 2026-11-30, see "Twig: decided split"; first plan was a separate Twig Arcs
  plugin). Twig's extra problem is the parallel HTML tag tree. PHP templates have
  the same interleaving (`<?php if ($x): ?><div class="a"><?php else: ?><div class="b"><?php endif; ?>`), which is
  fine here because only the PHP PSI is used.
- **Matching keywords: yes**, for all parts of a block including `{` and `}` (first planned as "not needed because
  of brace matching"; the user then asked for it, see feature 3). The adapter decides what to highlight.
- **Condition inference: yes, for every language** (user decision). Generic in the engine; adapters supply
  conditions (`ArcsCondition`: normalized key, negation, range, variables read), block kinds (`ArcsBlock.Kind`) and
  variable writes (`ArcsAssignment`). Known PHP limits: writes through references (`preg_match(..., $m)`), side
  effects of calls in conditions (`$this->isOk()` assumed stable unless `$this->... =` in between).
- **Settings**: everything global except an **on/off toggle per language**. Stored as a map language id → enabled
  (missing = enabled), so new languages or later per-language options don't change the stored format. Colors are
  shared by all languages (one color page). If per-language colors are ever wanted: add keys that fall back to the
  shared ones. Language-specific options (if any) go under that language's toggle, no general per-language system.
- No folding-based approach, no background tinting (see Twig Arcs history). The plugin must not touch folding.
- Written in **Java** (not Kotlin) to avoid Kotlin compiler / platform metadata version mismatches.

## Twig: decided split (2026-11-30)

- **Code Block Arcs handles Twig** like PHP: arcs, branch states, greying, matching tags (Twig: `highlights` = whole
  tags), condition inference (`not` handling as in Twig Arcs' `condition()`, LOOP = `for`, SCOPE = `macro`,
  assignments = `{% set %}`, variables = word tokens of the condition). Twig gets its on/off switch on the settings
  page like PHP. Technically a Twig adapter fits: Twig Arcs also uses only the Twig PSI and ignores the HTML tree.
  To port: Twig Arcs' block detection (`walk` / `toBlock` / `collectBlockTags`, see its AGENTS.md at tag
  `TWIG_ARCS_FINAL` for the Twig PSI shape: else/elseif statements nested, structural tags, ...).
- **The `{% %}` / `{{ }}` / `{# #}` backgrounds** are not part of Code Block Arcs. They become a separate small
  plugin **"Twig Tag Backgrounds"** (id `io.github.donquixote.twigtagbackgrounds`, repo
  `github.com/donquixote/phpstorm-twig-tag-backgrounds`, Marketplace
  `plugins.jetbrains.com/plugin/36828-twig-tag-backgrounds`): only a color page, no settings page, **no dependency** on Code Block Arcs; its description recommends Code Block Arcs for the
  structure visualization in Twig templates. The name "Twig Arcs" (never published) is retired.
- Why (user): people search Marketplace for "Twig" (the plugin's origin: Twig templates had no visual structure);
  each plugin's settings / color page should match its name (a Twig Arcs whose own settings were only backgrounds,
  with the arc settings in Code Block Arcs, was confusing).
- Rejected: (1) Twig Arcs depending on Code Block Arcs as an adapter: plugin dependencies have **no version
  constraints** in plugin.xml and update independently, so Twig Arcs 1.1 + Code Block Arcs 1.3 could break
  (`ArcsBlock` is a record: any new field changes its constructor); would need a frozen public API. (2) Two standalone
  plugins each bundling the engine: duplicate settings / color pages. (3) An empty "switch" or search-landing Twig
  plugin: Marketplace requires that a plugin "implements features which are related to its major functionality" and
  forbids metadata "trying to manipulate search results" (approval guidelines v1.3; empty pack plugins not covered
  explicitly).
- Only one plugin may draw arcs in Twig files: Twig Arcs must not be installed next to a Twig-capable Code Block
  Arcs (the user uninstalls Twig Arcs when switching).

## Missing tags (user idea 2026-12-06, in the plugin)

While typing, a block often lacks its end (`if (...) {` without `}`, `{% if %}` without `{% endif %}`) or there is a
stray end tag (`}`, `endif;`, `{% endif %}`). Instead of no arc: **missing end** = the last branch's curve has its
top quarter circle and then a vertical line down to the bottom of the line where the block's content ends, open
there (no closing quarter, no connector); **missing start** = the mirror image, from the top of the line where the
enclosing content starts down to the stray tag. `ArcsBlock.openStart` / `openEnd` (`withOpen(...)`): the missing tag
is an empty placeholder tag (anchor = its offset) that has no tag area (the caret there is not "on" a tag, no matching
highlight; highlights contain only the real tags) and doesn't count for the block's alignment (`blockX`). Engine:
`outlineOpen`, `y0`/`y1` extended by half a line. Test hook `describeCurveEnds` ("turn" / "open" per end).
PHP: the parser keeps an unclosed construct (body `{` without `}`, error element "Expected: }"; alternative syntax
without `endif`) and lets it run to the end of the file; when nested, the inner block takes the outer block's `}`, so
the outer one is the open one. Placeholder at the end of its content (`contentEnd`, trailing whitespace trimmed). Not
for switch / match (still no arc). Stray `}` / `endif` = a leaf directly in a `GroupStatement` that it doesn't close
(`strayBlock`); from the first code of the group statement (after `<?php`) or after the previous stray end tag.
Twig: the parser builds no statement without an end tag: opening, else and elseif tags become loose children of the
enclosing statement (`looseTags`). Only tags that always need an end count (`NEEDS_END`, `NEEDS_END_NAMES`;
`{% block name %}` only without a value): an unclosed `{% trans %}` looks like a single tag otherwise. Loose tags pair
within a segment of the parent (between its own tags); a loose `{% endx %}` closes a loose `{% x %}` (the parser gives
up on a block containing a stray end tag, e.g. `{% block %}…{% endif %}…{% endblock %}`), any other `{% end… %}` is
stray (open start from the first content of the segment).

## Joints (decided 2026-11-29, in the plugin)

Where a branch ends on another line than the next starts (`}` / `else` in Drupal style, `break;` / `case`, `,` /
next arm, attributes / declaration), the curves are joined by a **counter arc, full 180°** (user decision): a
right-bulging half circle from the end line to the start line (radius at most half a line; longer gaps get a
vertical middle), placed so its dots keep **2px** (`COUNTER_GAP`) from the code. The curves on both sides turn
horizontal at the counter arc's x, so the `if` arc's closing quarter and the `else` arc's opening quarter are
smaller than their other ends (`outlineXY`). **Color: blue unless both neighbours have the same state.** Engine:
per tag `anchors` (start line of the next branch) and `ArcsBlock.endAnchors` (end line of the previous one),
`Block.endLines`, `curves()` builds outlines from `Piece`s (left-side arcs / vertical lines) and `counterPath()`.
**Switch case groups / match arms**: setting "Join switch case groups and match arms with counter arcs", default
off = separate arcs (`ArcsBlock.caseGroups`, `CodeBlockArcsSettings.caseJoints`). Options compared in the prototype and
rejected: small left-bulging arc, counter arc with cut arcs (tangent circle, `counterCircle`), separate arcs, the
old "arc runs on to the `else` line".

## Line style for function / method / class arcs (decided, in the plugin)

The user wondered about an alternative curve line style for functions/methods (they are many and long, so their
arcs dominate). User preference: **a thinner / fainter solid line** in the same color (not dots, not thin dots).
The prototype's "Function / method / class arcs → Line style" has the same default (thin solid) plus the
alternatives tried: thin dots, dots (same), dashes, sparse dots, faint dots.
Width vs opacity: the user doesn't mind which. For other users it matters: a sub-pixel width (0.5px) only looks faint
at 100% scaling; at 200% it is a crisp full-color device pixel, at 150% in between, and it renders unevenly along
curves. Perceived weight is about the same either way (user: below acuity, width × contrast is what counts); the technical
argument decided it. **Plugin (2026-11-29): SCOPE blocks (functions, methods, closures, classes) are drawn as a solid
line, 1px (1.5px with the caret inside), the branch's color at 60% opacity** (`SCOPE_LINE`, `SCOPE_LINE_ACTIVE`,
`SCOPE_ALPHA`, `Curve.line` in `CodeBlockArcsHighlighter`). Fixed, not configurable (user decision).
**Glow (2026-12-12; in the plugin 2026-12-13, simple choices, user decisions):** plugin: setting
`CodeBlockArcsSettings.glow` (radio buttons "Function Arcs: Glow"): no glow, on functions (and closures,
not methods), on functions and methods (default; user decision 2026-12-13: on by default for discovery, users can
switch it off; tests that check curves pin glow and teeth off in `setUp` and restore the defaults in `tearDown`); always the arc's color, soft (squared) fade, 1 line height wide, 20% next
to the arc (`GLOW_ALPHA`). `paintGlow`: the outline per function (`Edge`, collected by `curves(..., edges)`: its
parts, the counter arcs between them and the connectors at its open ends, as runs of connected parts) stroked in
bands of 1.5px (`GLOW_BAND`) from the widest, clipped to its outside, on an offscreen layer with `AlphaComposite.Src`
(a band replaces what is there, so overlapping glows combine by their maximum). Text area: own highlighter
(`GlowPainter`) with `CustomHighlighterOrder.AFTER_BACKGROUND` (after caret row / selection, before the text;
experimental API like the class background's: verifyPlugin now "Compatible. 6 usages of experimental API", 3 of
them in `GlowPainter`); gutter: in `GutterPainter`, before the curves (not after the class
background in `GutterTintPainter`: there the class background covered the glow of methods, seen in a render). Test
`CodeBlockArcsRenderTest` (only with `-Dcodeblockarcs.render=<dir>`) writes PNGs of a rendered sample
(`renderForTest`). Prototype: the user wants try / finally to look like ordinary code
(idea: a straight bracket instead of a bulge, like option "C"), which would clash with function arcs; so function arcs
may get a glow on their outside (left): setting "Glow on the outside (left) of" (`glowFor`, user request
2026-12-13): `no glow` (default), `only functions` (not methods; closures count as functions, also inside a method)
or `functions and methods`; setting "Glow: color" (`scopeGlow`): `arc color` (the branch's color, so it changes with
the caret; opacity next to the arc default 0.25) or `class background color` (opaque at the arc, never changes with
the caret). Old saved settings: `none` → no glow, a color → functions and methods. (Before: one setting with `none`,
and in `class background color` methods got no glow while class backgrounds were on.) Setting "Glow: fade": `soft (squared)` (default; opacity × (1 − d/width)², user: clearly
better than linear, which was removed) or `S-curve (cosine)` ((1 + cos(π·d/width)) / 2: flat at the arc, so the
class-background glow really has the class background's intensity next to the arc; user request); width 1, 1.5 or 2
line heights (setting "Glow: width", default 1). Overlapping glows (wide glows between two methods) combine by their
maximum, not by adding up (that made a saturated block between methods): `paintGlows` collects the glows of a pass,
groups them into clusters that overlap vertically and paints each cluster on an offscreen layer, band by band (widest
first, bands of ~1.5px; 8 bands showed as rings), where each glow's band stroke first erases the layer and then paints
the band's opacity. Slow in the headless test browser (software rendering): ~75 ms per render at 1 line height, ~150 ms
at 2 (3-4 ms without glow); the prototype paints the whole document, not just the visible lines. A plugin version
would paint only the visible part.
`drawGlow` in `drawCurves` (strokes of growing width, clipped to the left of the curve), painted before the text in a
`glowPass` run; one glow per block along its whole outline, counter arcs included (their concave left side glows too,
no seam at a joint) and the connectors at the outline's open ends (the glow reaches the code there). The try arc is unchanged for now (user). Glow and teeth can be combined (the glow is painted in its own pass, `glowPass`).
**Non-conditional blocks and parts (2026-12-12; in the plugin 2026-12-13):** user: any block or part that is not
conditional gets a thin solid line: loops (`foreach` "not strictly conditional"; not the `else` of Twig's
`for ... else`), the outer block of switch / match (not the case groups / arms), try and finally (not catch), Twig's
other blocks (`block`, `embed`, ...). Same round curves as everything else (user: no bracket; tried a straight
bracket, rejected); told apart from function arcs by being thinner, fainter and having no glow. Prototype setting section
"Non-conditional blocks and parts": `dots (as conditional)` or `thin solid line` (default), width 0.75px (1px with the
caret inside; function arcs 1 / 1.5px), opacity 40% (`ncAlpha`; function arcs 60%; user asked for less intense:
opacity rather than an even thinner width, see "Width vs opacity" above); a counter arc between two
non-conditional parts is thin solid too (try → catch stays dotted). Code: `nonCond`, `ncLine` in `drawCurves`.
**Loops as a double line** (user idea 2026-12-14, tried in the prototype; default in both, user decision
2026-12-14). Plugin: setting `CodeBlockArcsSettings.loopLines` (`double` default / `single`; radio buttons "Loops", for
all languages), `Line.DOUBLE` for a loop's body (`doubleLine(b, k)`: kind LOOP and non-conditional, so not the else
of Twig's for ... else), painted as the `Area` of a stroke 2 × PLAIN_LINE + LOOP_GAP (1px) wide minus a LOOP_GAP
stroke, at the PLAIN opacity; room as in the prototype (`doubleExtra` = (PLAIN_LINE + LOOP_GAP) / 2 on the loop's and
its children's limits). Tests: `testLoopDoubleLineGetsRoom`, `describeCurveLines` gives DOUBLE;
`CodeBlockArcsRenderTest.testRenderLoops`. Tried in the IDE 2026-12-15.
Prototype: setting "Loops" (`loopLines`): `single line (as other non-conditional blocks)` or `double line`
(default): two solid lines of the thin line's width and opacity, `loopGap` (default 1px) apart;
one wide stroke with its middle erased on an offscreen layer (`dblStroke`, path calls recorded while `drawCurves`
runs; the pieces of a branch are painted together, `dblFlush`, so their joints don't darken), so it follows every
shape. Extra room for the extra width (user): the loop's nesting limit and that of the blocks inside it grow by
(`ncWidthActive` + `loopGap`) / 2 (`dblExtra`), so squeezed double lines keep the nest step between them. Sample "Loops"
(also in the untracked `examples/php/loops.php`): loop kinds, nested loops, loops and conditions, headers over several
lines, loops around try, loops in a closure.
**Plugin (user decisions 2026-12-13):** always on, no setting; **1px** (also with the caret inside) at **30%**
opacity, 40% with the caret inside (`PLAIN_LINE`, `PLAIN_ALPHA`, `PLAIN_ALPHA_ACTIVE`, `Line.PLAIN`): not the
prototype's sub-pixel 0.75px (see "Width vs opacity"). Adapters mark the branches (`ArcsBlock.nonConditional`,
`withNonConditional` / `asNonConditional`): loops, outer switch / match, try + finally (= `alwaysRuns`); Twig: a
for's body, and other blocks with a single branch (not with `else` / `plural`: those are alternatives; not a stray
end tag, unknown what it closes). Not marked: an if / elseif without condition (broken code, kind OTHER). Test hook
`describeCurveLines`.
**Teeth (2026-12-12; in the plugin 2026-12-13, simple choices, user decisions):** plugin: setting
`CodeBlockArcsSettings.teeth` (radio buttons "Function Arcs: Teeth"): no teeth, on functions and methods
(and closures; default until 2026-12-14), on functions, methods and classes (classes: pointing inward; default,
user decision 2026-12-14; first default functions and methods, 2026-12-13, like the glow's). Only triangles whose bases touch and
replace the line (the function's / class's curves, counter arcs and connectors are not drawn, `hide` in `curves()`;
a one-line block keeps its line), spacing 5px, length 5px (`TEETH_SPACING`, `TEETH_LENGTH`), on the curve itself;
length cap (radius outside, 1/2 inside), continuity (`TEETH_GROWTH`) and narrower, denser teeth where shortened as in
the prototype. `teethShape` works on the flattened outline (`Edge` runs, see "Glow"): the radius at a point is the
circle through it and its neighbours (no per-piece radius as in the prototype). Room: a function's nesting limit
grows by the teeth's length, and so does that of a class's children with class teeth. Function-arc opacity (60%),
class-arc opacity (35%), the arc's state color. Test hooks `describeEdgeLefts`; render test variants. Prototype: user idea (first called "crown"): function arcs get teeth on
the outer (left) side. Prototype setting "Function arcs: teeth on the outside (left)": `none` (default), `dots` (at
`teethOffset` 3.5px from the arc, every `teethSpacing` 4px, size `teethDot` 1.25px), `rays` (short ticks pointing
outward, length `teethRay` 3px), `rays, fading` (the same rays, full color at the inner end fading linearly to
nothing at the outer end; a longer length, e.g. 6px, shows the fade better) or `triangles` (like a shark's teeth:
base as wide as the spacing at the distance, tip `teethRay` further out; the base-width setting `teethBase` was
removed 2026-12-13: it only applied to floating triangles). With triangles, by default (user, checkbox
`teethJaw` "bases touch and replace the arc line") they sit on the curve itself (distance 0) with bases as wide as
the spacing (+0.3px overlap, all filled as one path so overlaps don't darken), and the function's line, connectors
and joints are not drawn (`hideLine`): the row of triangles is the arc. Without the checkbox: floating triangles
at `teethOffset`. Along the function's whole outline (`outlineParts` / `outlineJoints`, built into
runs): the connectors at the open ends and the counter arcs (their concave side); arc's state color at function-arc
opacity. Room is reserved (user): a function's nesting limit grows by the teeth's reach (`teethExtent`), both from
the left edge of the arcs' area and from the parent's curve (the nest step stays between them, so opposite tips are
3px apart). `drawTeeth` / `flattenRuns` in `drawCurves`.
Rays and triangles are at most the radius of the curve where they sit (first 2/3), 1/2 of it on its inside
(pointing towards the center) (user: long teeth look wrong in very sharp curves); `flattenRuns` keeps per point the
radius and center of its piece (straight pieces: no limit). Continuity (user): from one tooth to the next the length
grows by at most 0.5px per px along the line (`TEETH_GROWTH`; a forward and a backward pass along each
outline), so next to a sharp curve they get longer step by step. The reserved room still counts the full length.
A shortened triangle is narrower too, in proportion (same shape; at least 1/4 of its width; user request
2026-12-13); with the bases touching (`teethJaw`) the narrower teeth also sit closer together, so the row stays
closed and replaces the line (smaller teeth, more of them, like at the back of a jaw). Floating triangles keep their
spacing. For this the lengths are computed on samples every 0.5px along the outline (not only at the teeth).
Class arcs (user, checkbox `classTeeth` "Class arcs: the same teeth, pointing inward (right)", default off): the same
teeth on the right side of the class's curve, pointing at the class's members, at class-arc opacity and color
(`classAlpha`, `classColorMode`); with triangles replacing the line, the class's line is replaced too. The members'
curves keep clear of them (their nesting limit grows by `teethExtent`).
**Radius limited by the parent (2026-12-12; in the plugin 2026-12-13, always on, no setting: user decision):** user
idea: a nested curve's radius is at most the radius of the parent branch it is in, so with properly indented code
nested curves stay one indent right of their parent's instead of all reaching into the gutter. A parent with no
room (radius 0, a straight line) sets no limit. Plugin: `radii` in `curves()`; prototype: checkbox under "Curves"
(`radiusLimit`, default off there); done as a nesting limit (`limit = max(limit, bx - parentRadius)`, parent radius = the largest arc radius of the
parent branch's drawn curve, `radii` in `drawCurves`), so every shape (joints, hearts, open ends) follows.
**Classes vs functions (2026-12-08, user decisions):** class arcs are fainter (`CLASS_ALPHA` 35% vs 60%; adapters
mark classes with `ArcsBlock.asClass()`, `classLike`), same round curve. Tried in the prototype and rejected: corners
of one line height with horizontal ends (also square / smaller radii; square: the arcs' curves were added to stand out
from the editor's straight lines; a class inside a function would also cross its round curve, since a nested curve
only keeps right of its parent's *leftmost* x), dashes, double line, an own color for class arcs, side hooks
(`__|__|__` along the class arc), a `)` / `]` curve along a doc comment, arcs ending between lines instead of in the
middle of the first / last line.

## Class background (decided 2026-12-08)

Optional, default on: a faint background inside class arcs that wraps the methods (user idea, replaced the side
hooks). From the middle of the class line to the middle of the closing line, from the class arc to the right edge;
the code on those two lines gets the half-height tint too (user: tried with the code cut out, not taken). Inside
the class arc, its direct SCOPE children (methods, closures) get the regular background inside their own arc
(again half of their first / last line); a class inside a method is tinted again. Doc comments (comment lines
directly above a class / method, no blank line between) get the regular background from their `/` column (the
least indented of their lines) to the right edge, down to the method's arc (user: "doc comments always look better
with white background"). Color: one opaque color key, opacity worked into it (user decision: IntelliJ convention, the
picker shows the real color; nested classes don't get darker): `#a8eeff` at 11% = `#f5fdff` on white, `#2d363a` on
Darcula's `#1e1f22`.
**In the plugin (2026-12-08):** setting `CodeBlockArcsSettings.classBackground` (default on; radio buttons under
"Classes", shown with PHP or JavaScript), color key `CodeBlockArcsColors.CLASS_BACKGROUND` (JBColor default, no
scheme XML). Engine: `curves(editor, state, regions)` collects each class / direct-SCOPE-child arc's left edge
(`Region`: pieces of all branches, without connectors); `classTint` builds an `Area` in pre-order (class: add,
function in a class: subtract, doc comment `Block.docLine` rect: subtract). Painting (verified with `javap` on
PS-261): text area `TextTintPainter` with `CustomHighlighterOrder.BEFORE_BACKGROUND` (the editor fills its default
background, then this, then caret row / selection / highlight backgrounds, which skip the default color; this order
is **experimental API**: verifyPlugin "Compatible, 3 usages of experimental API"; the stable `isForeground()` is
deprecated for removal and would paint after the other backgrounds, so an opaque tint would hide them; the
Marketplace report for 0.2.0 shows the same 3 usages: kept, user decision 2026-12-11, no guard / no translucent
fallback); gutter
`GutterTintPainter` on `TINT_LAYER` 0 (gutter line markers are painted sorted by layer, before icons, folding
markers and line numbers; the gutter's caret row is painted before them, so it is left out of the tint). Test hook
`describeTint` (per line: upper / lower half far right, point left of the first character). Rendering the test
editor into an image (`gutter.paint` / `contentComponent.paint` on a `BufferedImage`, after installing the
painters) works headless for a real look.

## Parameter lists and conditions over several lines (2026-12-11, in the plugin)

User idea, tried in the prototype first (sample "Multi-line parameters and conditions"). Setting: one checkbox
(user decision) "Own arc for a parameter list or condition over several lines" (`CodeBlockArcsSettings.headArcs`,
default on (user decision; first off); section "Parameter Lists and Conditions", shown with PHP or JavaScript). Covers functions / methods /
closures (JS: also arrow functions and methods), if / elseif and while / for / foreach (not do, catch, switch, match,
classes, Twig). A branch whose head (`(` … `)`) spans several lines is **drawn** as two parts, the head (tag to the
`)` line) and the body (`{` line to the end); it stays **one branch** for states, exclusion and inference (an own
condition branch would break them), so both parts take the branch's state. Where `)` and `{` share a line, the parts
meet in a point (**heart**): both are cut from arcs with radius R where their circles cross, each arriving at 45°,
the point R/√2 left of where they would touch (short of the code); R = the room to the left, at most what both parts'
heights allow. Where `)` and `{` are on different lines: the usual counter arc. No split when the body is on the
`{` line (`) {}`). With the setting, `(` and `)` join the matching highlights.
Code: adapters report `ArcsBlock.Head` per branch (`heads`, `withHeads` / `withHead`), found by `ArcsHeads.find`
(first `(` after the keyword and its `)` by leaf text); the engine keeps per branch {`)` line, `{` line}
(`Block.heads`, only with the setting) and lays out drawn parts in `curves()` (`pk` / `pl` / `pe` / `body`,
`heartX`, `outlineHeart`). Tests: `CodeBlockArcsHeadsTest` (hook `describeCurvePoints`). Prototype: setting
"Multi-line parameter list / condition" has a third option `own arc + joint` (joint even on one line), not in the
plugin.

## Attributes (decided 2026-11-29, in the plugin)

Setting "Attributes above functions and classes" (`CodeBlockArcsSettings.attributes`): **own arc, joined to the
declaration's arc (default)**: the attribute groups on the lines above get a first branch from the first to the last
of them (a small half circle for one line), joined by a counter arc to the declaration (`fallsThrough` [true, false],
`alwaysRuns` [true, true]: both parts green whenever the caret is in the declaration; unlike finally, not with the
caret after it: the engine skips the "after the block" rule for SCOPE blocks, since passing a declaration doesn't
run it; bug fixed 2026-12-11, a method with attributes was green with the caret in a later method); **part of the declaration's
arc** (its tag starts at the first attribute); **not part of the arc**. An attribute on the declaration's own line
(`#[Pure] public function`) is never part of it. `PhpBlocks.declarationBlock` (functions and classes),
`PhpAttributesList` children before the keyword on earlier lines. The prototype has the same three modes.

## Parallel opening arcs (decided 2026-11-29, in the plugin)

A case group with several cases (stacked labels or cases that fall through into it) or an arm with conditions on
several lines gets one opening arc per case / condition line and one shared closing arc (user idea). The group's
curve is quarter + vertical + quarter (`outlineMulti`), its radius half the room below the last opening, so the last
opening's quarter circle is the upper half of the closing turn's circle and flows into it tangentially (see
"Tangential joints"; user 2026-12-13: no cap at one line, it was "limited for no reason"; a first try with a larger
radius made `'pending'` hit the closing turn at an angle; in the plugin 2026-12-14). Prototype setting "Arc per case group: group with several cases / arm with several conditions": default `side
rivers into the group arc` (user idea 2026-12-13: the same river geometry as the per-case rivers, but the inflows
start at the case keywords): the group's arc is a plain arc from its first case to its end (the river); each further
case joins it with a side river: a horizontal piece from its case keyword, then a left turn that meets the river
tangentially. Its radius (user formula 2026-12-13): R0 = the radius the case's own arc to the group's end would
have (as in `one arc per case to the group's end`); if a quarter turn of R0 doesn't end on the river's vertical
part, shrink it until it does, but not below `sideShrink` × R0 (default 0.95, user decision 2026-12-13: "good",
almost 1); otherwise it meets a turn of the river (a circle inside it, touching it): with R0 above the vertical part,
with `sideShrink` × R0 below it. The horizontal piece fills the rest up to the case keyword; fallback (nothing fits):
smaller radii. Setting `sideLimit` chooses this (default) or the alternative tried: shrink, but the horizontal piece
at most `sideHorizontal` × the radius (default 1), below the vertical part the smallest radius that allows (the
earliest joint). Replaced a fixed cap of 1/2 line (setting `caseJoinR`, removed). States as with parallel opening arcs (`strokeSideRivers`): with the caret after case j the river is
green from case j's joint on, i.e. where all possible inflows (cases 0…j) have joined, even if that is only the last
few px of the arc (user, 2026-12-13). Also
`one arc per case to the group's end` (user idea 2026-12-13, to compare: each case its own arc down to the group's end,
so several closing turns per group; each in its opening's state; the arcs of the cases that may have been taken
turn green, in segment j's state, from where they are less than 1.5px apart: where all possible ways in have come
together); each further opening is a quarter circle from its tag into the vertical part (fixed point in
`multiCurves`). If the last condition is on the closing line (`'draft',` / `'review' => 'grey',`), the closing arc
ends half a line lower; the radii are then tiny (~4.5px): kept (user decision).
**States of the parts** (user rule, e.g. `case A: do_a(); case B: do_b(); case C: do_c(); break;`): segment j of the
shared curve runs from where opening j joins to where opening j+1 joins (the last one includes the closing arc).
Caret on case label j: opening j active, the other openings red; segments from j on active, before j red. Caret in
the content after opening j (e.g. `do_b()`): openings up to j undecided (blue: unknown how we got in), but if j is
the first opening, it is active (only one way in); later openings red; segments from j on active, before j blue.
Match arms the same (on a condition = on a label; in the result = content after the last opening). Every case label /
condition also triggers the matching highlight. Engine: `ArcsBlock.labels` (per branch the label ranges),
`Block.openLines` / `openEnds` / `labelAreas`, `Detail` (states, computed in `details()`), `multiCurves()`.
Prototype: `b.detail`, `strokeBranch`, `tag.opens`, sample function `steps()`.

## Switch / match as one arc per case (in the plugin, 2026-12-14)

The prototype's fan (see "Switch / match rethought" under Files → prototype), default of the setting "Switch and
Match" (`CodeBlockArcsSettings.switchArcs`: `cases` / `groups`; the second is the drawing with one arc per case group
/ arm, `caseJoints` its sub-option; one of them may be removed after trying the fan in the IDE). Adapters mark the
outer block of a switch / match with `ArcsBlock.withCases(SWITCH / MATCH)`; its inner block (`caseGroups`, directly
inside) is then not drawn itself: `CodeBlockArcsHighlighter.fan` draws both, called from `curves()` for the outer
block, and sets the inner block's per-group lefts / radii for the blocks inside (the arc to the next group's first
case, or the outer arc). Ends: switch: every label line (`openLines`, or the group's tag line); match: each arm's
first value. Overlapping arcs, all with the same nesting limit (`outline` per end). Neutral parts: one PLAIN path
(the outer block's state). The turn into each case: `Line.GROW` (`paintGrowing`: per flattened segment, width
PLAIN_LINE → DOT / DOT_ACTIVE, opacity PLAIN_ALPHA(_ACTIVE) → 1, color from `Curve.from` to the case's; where it
still runs on a longer arc's vertical line, `Curve.trunkX`, only the missing opacity). States: the group's state;
in the caret's group with several label lines `Detail.opens`; match: the arm's. A head over several lines
(`switch (` … `)`): adapters report it as the outer block's `Head`; `buildModel` keeps it as `Block.fanHead` (always,
not with `headArcs`; `Block.heads` stays null, so the per-group drawing has no head arc); `fan` draws the head's arc
and its counter arc (`headFits` / `headCenterY`: same radius in both turns, diagonal tangential joint) and starts the
case arcs after it (`fromCounter`). Tests: `CodeBlockArcsFanTest` (`CodeBlockArcsHighlighterTest` pins `groups`);
render: `CodeBlockArcsRenderTest.testRenderSwitch` / `testRenderSwitchHeads` (one file per test method: the fixture
reuses the editor, whose painters keep the first file's state). A match arm with values on several lines:
`armS` (the inverse S from the first value to the last value's line, record `ArmS`; `armFits`), the arm's arc ends
at its counter arc; drawn as `Line.GROWN` (solid, the growing line's end width and full opacity, the arm's color);
`testRenderMatch`. Greying of cases (both drawings): setting `CodeBlockArcsSettings.caseGrey` (`excluded`, default /
`never`), `excludedText` / `caseText` (per label line of a group / arm; a match's values are labels, "=>" goes with
the result); adapters report where a group's content ends (`ArcsBlock.branchEnds`: after its `break;` /
`return ...;`, or an arm's comma), so that is greyed too; test hook `describeGreyed`.

## Naming (decided 2026-11-30)

Display name **"Code Block Arcs"** (user decision; a subtitle "Code Block Arcs: Matching Keyword & Branch
Highlighting" was chosen first and dropped: Marketplace approval guidelines v1.3, 1.2: the name "must be limited to
30 characters" and "must not contain the word Plugin or IntelliJ, or include JetBrains or the name of any JetBrains
product"; best practices: no feature descriptions in the name, tags are search filters, description with SEO keywords
but no keyword stuffing), short name "Code Block Arcs" (settings page, color page, README).
Plugin id `io.github.donquixote.codeblockarcs` (never change it once published), Java package the same, Gradle project
`codeblockarcs`, settings file `codeblockarcs.xml`, color keys `CODE_BLOCK_ARCS_*`, extension point
`io.github.donquixote.codeblockarcs.language`. GitHub repo `donquixote/phpstorm-code-block-arcs` ("phpstorm": the
user's IDE and PHP is the only language so far). Marketplace page `plugins.jetbrains.com/plugin/36837-code-block-arcs`. Formerly "Code Arcs" / `codearcs` (working name, never published).
Rejected: "Code Arcs" (should say "block"), Branch Arcs, Scallop, Cusp, Arced, cup/bowl/shell words (Twig Bowls was
rejected before; "shell" means a terminal), Menorah (religious / national symbol), Candelabra. Repo names with
"jetbrains" (company name) or "intellij" were considered; the Marketplace name must not contain "IntelliJ" / "JetBrains"
/ "Plugin". The plugin icon is Twig Arcs' icon (kept, see the top).

## Architecture

- `ArcsLanguage` (extension point `io.github.donquixote.codeblockarcs.language`, dynamic): per-language adapter.
  `id()` (settings key, never change), `displayName()`, `isApplicable(VirtualFile)` (UI thread, cheap, no PSI),
  `root(PsiFile)` (the language's PSI tree from the view provider), `blocks(root)` (read action, background).
- `ArcsLanguage.structure(root)` returns `ArcsStructure` (blocks + assignments + comment ranges).
- `ArcsBlock` (record from adapters): `range` (whole construct, used for nesting by containment and "caret inside"),
  `kind` (CONDITIONAL with `conditions` per branch, null = final else / LOOP / SCOPE / OTHER), `highlights`
  (matching keywords), `alsoActive` (null, or per branch another branch that certainly ran too, -1 = none), `alwaysRuns` (null, or per
  branch: runs whenever the block is reached, i.e. finally),
  `tags` (header of each branch + end; branch k content = between tag k and k+1 = what gets greyed), `anchors`
  (per tag, the offset whose line the curve meets, e.g. the `else` keyword when the tag starts at the `}` on the line
  above), `fallsThrough` (null = branches exclude each other; else per branch whether it may continue into the next
  one: branches connected to the caret's branch this way are not excluded), `endAnchors` (per tag the line where
  the previous branch's curve ends, for joints), `labels` (per branch its case labels / conditions, for parallel
  opening arcs), `caseGroups` (switch case groups / match arms: joints only with the setting), `openStart` /
  `openEnd` (missing start / end tag: the first / last tag is an empty placeholder, see "Missing tags"),
  `alternatives` (per branch: one of several alternatives of which at most one runs, among branches that fall
  through; the catches: with the caret in one, the others are excluded), `matches` (null =
  any highlight shows them all; else the matching rules, see feature 3).
- `CodeBlockArcsHighlighter`: language-neutral engine, copied from Twig Arcs' `TwigArcsHighlighter` (painting and
  inference unchanged; Twig PSI and tag backgrounds removed; conditions/scopes/assignments come from the adapter).
  Builds the model (adapter blocks sorted start asc / end desc, parents by containment, pre-order, scope index),
  branch states per caret, matched block, greying, painting. Caching per document modification stamp.
  `describe(...)` is a test hook printing states / matched / conditions / part states for a caret offset;
  `describeCurves(...)` builds the curves in a real test editor (style + top/bottom in line heights), so the drawing
  geometry is covered by tests too.
- `CodeBlockArcsEditorListener`: attaches caret + document listeners to editors of files any adapter handles (enabled or
  not, so toggling works without reopening); work via `ReadAction.nonBlocking(...).withDocumentsCommitted(...)
  .coalesceBy(...).finishOnUiThread(...)`.
- Painting (same as Twig Arcs): curves in editor content coordinates (negative x = gutter). Three whole-document
  greedy highlighters per editor: `CustomHighlighterRenderer` (text area), `LineMarkerRendererEx` at `Position.CUSTOM`
  (gutter, translated by gutter width), `AreaProbe` at `Position.LEFT` (paints nothing, makes the left free painters
  area appear and reports its x). Dots placed along each `Path2D` by `paintDots` (SCOPE blocks: thin solid line).
  Curves recomputed per paint, only for blocks whose lines reach into the paint's clip (one line of margin, from the
  doc comment; exact, since a curve depends only on its own lines and its parent's, and the parent contains the
  block; test `testCurvesOutsideClipSkipped`); only connector x positions cached per line (`Layout.lineX`).
- Horizontal scrolling (2026-12-11, user decision: an option): setting "Horizontal Scrolling" on the settings page,
  "Arcs stay in place" (default: the gutter painters draw at a fixed offset, so the gutter part of the arcs stays and
  the text-area part scrolls away with the code) or "Arcs follow the code" (`CodeBlockArcsSettings.fitWhenScrolled`;
  the prototype's "re-fit to the visible area"). Engine: `Layout.shift` = the visible area's x
  (`horizontalShift`), `tagX` moves every line left by it but not past the text start, so the curves are laid out as
  if the scrolled-out columns weren't there; the text-area painters translate by the shift. A `VisibleAreaListener`
  in `CodeBlockArcsEditorListener` repaints text area + gutter when x changes (only with the option). Test hook
  `describeCurveSpans`. Wording of the options (user): distinguishable but simple; users can try both.
- Gutter width: the default (user decision 2026-11-30). Widening the left free painters area for deep nesting
  needed `EditorGutterComponentEx.reserveLeftFreePaintersAreaWidth` (internal + experimental API, the only
  `verifyPlugin` problem); it only helps with nested blocks at the same column (unindented code, templates with
  `<?php` at column 0), so it was removed with its setting: there the arcs get squeezed. Don't use internal APIs.
- `CodeBlockArcsSettings` / `CodeBlockArcsConfigurable` (Settings → Editor → Code Block Arcs; layout rules from the user: choices
  as radio buttons each with a line on what it does, checkboxes only for self-explanatory on/off like a language,
  language-specific options under that language's heading), `CodeBlockArcsColors` /
  `CodeBlockArcsColorSettingsPage` (Editor → Color Scheme → Code Block Arcs).

## Twig adapter (`twig/TwigBlocks.java`, 2026-12-06)

Ported from Twig Arcs' `walk` / `toBlock` / `collectBlockTags` / `condition` (tag `TWIG_ARCS_FINAL`); Twig Arcs had
no tests, so `TwigBlocksTest` (detection) and `CodeBlockArcsHighlighterTwigTest` (engine with Twig samples) are new,
written from its documented behaviour. Only the Twig PSI (`getViewProvider().getPsi(TwigLanguage.INSTANCE)`) is used.
PSI shape: `IF_STATEMENT`: `IF_TAG`, content, `ELSEIF_STATEMENT` (`ELSEIF_TAG`, content, and the *following*
elseif / else statements nested inside it), `ELSE_STATEMENT`, `ENDIF_TAG`; `for ... else` the same; other statements:
opening tag, content, structural end tag. A block = an element whose first child is a tag (composite starting with
`STATEMENT_BLOCK_START`) and that ends with a structural end tag (`TwigTag.isStructural()`, name `end...`); no end tag
(incomplete code: see "Missing tags"). **Tags the Twig plugin doesn't know by name** (`apply`, `cache`, `guard`, Drupal `trans`,
project tags; verified 2026-12-06): the Twig parser pairs any `{% x %}` with a later `{% endx %}` into a generic
`TWIG_STATEMENT` (debug name `TWIG_STATEMENT_TAG`) with the in-between tags as children (generic `TAG` type, or
`ELSE_TAG`); `genericBlock()` makes a block of it. Branch tags inside: `else` / `elseif` and the names in
`MIDDLE_TAGS` (`plural`); other tags inside are content (can't tell a branch tag from a single tag without the tag's
PHP token parser). An unpaired unknown tag is a single `TAG`. Tags = whole `{% %}` tags = highlights; anchors = tag starts; `fallsThrough` null (also
`for ... else`: exclusive). Kinds: `IF_STATEMENT` CONDITIONAL (an if / elseif without condition → OTHER),
`FOR_STATEMENT` LOOP, `MACRO_STATEMENT` SCOPE, rest OTHER (`block`, `embed`, `set ... endset`, `with`, ...).
Conditions: text after the tag name up to `%}`, whitespace-normalized, outer parentheses removed, `not X` a negation
only if X is a single operand; variables = all word tokens (incl. `and`, `is`: harmless). Assignments: `SET_TAG`,
`{% set a, b = ... %}` gives both. Comments: `COMMENT_BLOCK`. Single-line blocks (first and last tag on one line) get
no arc, like PHP (user decision 2026-12-06; Twig Arcs drew them). Settings id `twig`, file type `TwigFileType`.

## JavaScript / TypeScript adapter (`javascript/JsBlocks.java`, 2026-12-07)

User decisions (2026-12-07): **every function with a `{ }` body** gets an arc (declarations, methods, function
expressions, arrow functions / callbacks; `x => x * 2` has no body → none); **TypeScript in the same adapter, one
settings switch** "JavaScript and TypeScript" (id `javascript`; all `JSLanguageDialect`s: JS, TS, JSX, TSX, also
Flow etc.); **no `<script>`** in HTML / Twig / PHP (injected JS; only files whose own language is a JS dialect, so
no Vue / Svelte either); **classes as in PHP**: only when the file has more than one (`JSClass`: class declarations,
class expressions, TS interfaces and enums, counted when they have braces).
Plugin dependency id `JavaScript` (bundled in PhpStorm; optional `<depends>` → `codeblockarcs-javascript.xml`),
Gradle `bundledPlugin("JavaScript")`. PSI classes are in `plugins/javascript-plugin/lib/javascript-plugin-frontend.jar`
(no sources there; `javap` for signatures, `-Dcodeblockarcs.dumpPsi=true` with `JsBlocksTest` for trees).
Blocks: `JSIfStatement` (`else if` = an else branch that is a `JSIfStatement`: flattened into one chain, keywords
`else` + `if`; the `else` keyword is a direct child of the outer if), loops (`JSLoopStatement`: for / for-in / for-of /
while, `JSDoWhileStatement`; keyword = first leaf) LOOP, `JSTryStatement` like PHP (`finally` keyword and block are
direct children of the try), `JSSwitchStatement` outer + inner case-group block like PHP (braces direct children of
the switch; terminator = last direct `JSStatement` of a `JSCaseClause` being break / continue / return / throw),
`JSFunction` with `getBlock()` and `JSClass` SCOPE. Declaration tags start at the first code leaf of the element
outside decorators (`ES6Decorator` in the `JSAttributeList`): `export async function`, `static m()`, `private m()`;
an arrow function starts at its parameters (`async (x) => {`, `x => {`); `const f = ` / `xs.map(` are not part of the
tag (like PHP's `$f = static function`). Decorators get no arc of their own (PHP's attribute setting does not apply).
An interface's braces are in its `TypeScriptObjectType` child. Highlights: keywords (`function`, `class`,
`interface`, `enum`, `=>`), braces, `else` + `if`, `case` / `default`, terminators.
Conditions: `!` (`JSPrefixExpression` with `EXCL`) and parentheses unwrapped, key = leaf tokens; variables = unqualified
reference names + `this`. Assignments: `JSAssignmentExpression` (also `+=`, destructuring `[a, b] = `), initialized
`JSVariable`s and for-of / for-in variables, `++` / `--`; base name (`a.b = ` → `a`, `this.x = ` → `this`).
Missing tags: a `JSBlockStatement` without `}` (parser: `PsiErrorElement` "Missing }") → open end at the end of the
content (nested: both open); a stray `}` (a direct child of the file, or of a block it doesn't close) → open start
from the first code of its parent. Not done: object literals, TS namespaces / modules, labels.

## PHP adapter (`php/PhpBlocks.java`)

Kinds: `If` CONDITIONAL, loops LOOP, `Function` and `PhpClass` SCOPE, try/switch/match OTHER. Conditions: `getCondition()` with
`ParenthesizedExpression` and `!` (`UnaryExpression` with `opNOT`) unwrapped; key = leaf tokens joined by spaces
(so whitespace differences don't matter); variables = names of `Variable`s in it. A CONDITIONAL with a missing
condition (broken code) becomes OTHER. Assignments: `Variable.isWriteAccess()`, `AssignmentExpression` /
`MultiassignmentExpression` targets, `++`/`--`, `unset()`, each recorded as its base variable (`$a->b = ` → `a`).
Highlights: `}` closing the previous branch, the keywords (`else` + `if` for `else if`), `{` or `:`, the last `}` or
`endif`; switch: `switch`, `{`, every `case`/`default`, `}` (the groups' terminators are exits); match: `match`, `{`,
every `=>`, `}`. The outer block of a switch / match has the matching rules (feature 3), the inner one none.

Blocks: `If` (+ `ElseIf`, `Else`; `else if` = an `Else` whose statement is an `If` without braces/colon, flattened
into one chain; the nested `If` gives no block of its own), `For`/`ForeachStatement`/`While`, `DoWhile`, `Try`
(+ `Catch`, `Finally`; all `fallsThrough` = true, nothing excluded; `alsoActive` = the try for every catch and
the finally; `alwaysRuns` = the finally), `PhpSwitch` and `PhpMatchExpression`: two blocks each (user design, 2026-11-29): an outer one-branch
block from the header (`switch (...) {` / `match (...) {`) to `}`, and an inner exclusive block (`fallsThrough` null)
with one branch per **case group** / **arm**. A case group starts at its first `case` and ends at the break / continue
/ return / throw / exit that is the case's last *direct* statement (not inside an if); a case that may fall through
belongs to the next group (so fall-through needs no special state handling any more). Group tags: first `case`
through its colon; later groups from the previous group's terminating statement through the colon of their first
case; end tag = the last group's terminating statement (or last statement). A match arm starts at its first
condition and ends at the comma after it, or a virtual (empty) comma at its end; arm tags: previous arm's comma
through `=>`. So the last arm's arc typically ends one line before the closing `}`. One-line arms are branches on a
single line: the engine draws a small half circle for them (like a single-line block). `PhpDefaultMatchArm` is a
`PhpMatchArm`; arms are collected from `getMatchArms()` + `getDefaultMatchArm()`, deduplicated, sorted.
`PhpClass` (class / interface / trait / enum, not anonymous): only when the file has more than one, or the class is
in a braced `namespace Foo { }` (user rule; one class per file is the norm and its arc would add nothing). Tags
keyword through `{`, `}`. Namespaces themselves get no arc. `Function` (functions, methods, closures; abstract
methods have no body → none).
Skipped: a single class outside a braced namespace, anonymous classes, namespaces, declare, unbraced bodies (`if ($a) foo();`),
single-line blocks (anchors of first and last tag on one line). Incomplete code: see "Missing tags".

Tags: braced syntax: from the `}` closing the previous branch (or the keyword) through the `{`; end tag = last `}`.
Alternative syntax: keyword through `:`, end tag `endif` through `;`. A `<?php` before / `?>` after on the same
line is included. Any RuntimeException for one construct is swallowed (no arc for it, not none for the file).

PHP PSI facts (verified by `PhpBlocksTest`, PS 2026.1.4): braces are the first/last children of a `GroupStatement`
body (`ControlStatement.getStatement()`, `Else.getStatement()`; for functions a `GroupStatement` child); the
alternative syntax `:` is a direct child of `If`/`ElseIf`/`Else`/loop; `endif`/`endforeach`/... is a direct child of
the construct (`PhpTokenTypes.ALT_SYNTAX_END_KEYWORDS`); a switch's `{`/`}` are direct children of `PhpSwitch`; a
case's `:` is a direct child of `PhpCase`. `PhpThrow` is deprecated (throw is an expression, `PhpThrowExpression`).
Sources of the PHP OpenAPI are in the IDE download: `plugins/php/lib/php-openapi-src.jar` (in the Gradle cache under
`~/.gradle/caches/<gradle>/transforms/*/transformed/extracted/`). For an unknown shape, run
`./gradlew test -Dcodeblockarcs.dumpPsi=true` with a sample in `PhpBlocksTest` to print the PSI tree.

## Target environment

- PhpStorm **2026.1.4** (build PS-261.26222.71), Linux (Fedora, KDE, Wayland), new UI. Drupal is a main use case
  (Drupal coding standard: `}` and `else {` on separate lines, handled via anchors).
- Build: Gradle 9.9.2 wrapper, IntelliJ Platform Gradle Plugin 2.20.1 (settings plugin), Java toolchain 21,
  `phpstorm("2026.1.4")`, `bundledPlugin("com.jetbrains.php")` + `("com.jetbrains.twig")` + `("JavaScript")`, `testFramework(Platform)` + JUnit 4,
  `sinceBuild = 261`, no `untilBuild`.
- Change notes (`<change-notes>` in `plugin.xml`, the IDE's "What's new"): one entry per released version, newest
  first; a new feature goes into the entry of the next version, never into an already released one.
- Version = git tag (`build.gradle.kts`: `git describe --tags --match "v[0-9]*" --dirty`, `v` stripped). Release:
  tag `vX.Y.Z`, then `buildPlugin`; a zip name with a suffix (`-3-gabc1234`, `-dirty`) is not a release. `v0.1.0` =
  `0c6b388`, the Marketplace upload of 2026-12-04.
- yolobox: the image had no JDK; `sudo apt-get install -y openjdk-21-jdk-headless` made Gradle work. The PhpStorm
  download is cached in `~/.gradle` (shared with Twig Arcs).

## Status

- Set up 2026-11-29, everything above implemented the same day. `./gradlew test` passes (57 tests:
  `PhpBlocksTest` 23 for tags/highlights/conditions/assignments, switch/match/classes/attributes;
  `CodeBlockArcsHighlighterTest` 34 for branch states, inference, try/catch, caret areas, comments, part states, and the
  curve geometry via `describeCurves`), `buildPlugin` works, `verifyPlugin`: compatible, no problems.
- **Remaining open questions**: see "Open questions (next session)" at the top.
- Tried in the real IDE by the user 2026-11-30: looks good (not every case checked).
- In git since 2026-12-04: replaced Twig Arcs in its repo (see the top).
- Twig adapter added 2026-12-06: `./gradlew test` passes (73 tests: the 57 above + `TwigBlocksTest` 10 +
  `CodeBlockArcsHighlighterTwigTest` 6), `buildPlugin` and `verifyPlugin` (compatible) too.
- Missing tags added 2026-12-06: 85 tests (PHP and Twig detection, curves, caret), `verifyPlugin` compatible.
- Twig and missing tags tried in the real IDE by the user 2026-12-07: looks fine.
- Class arcs fainter 2026-12-08.
- Class background 2026-12-08: 106 tests, `verifyPlugin` compatible (3 experimental API usages, see "Class
  background").
- JavaScript / TypeScript adapter added 2026-12-07: 103 tests (+ `JsBlocksTest` 13, `CodeBlockArcsHighlighterJsTest`
  5), `buildPlugin`, `verifyPlugin` compatible.
- Own arcs for parameter lists and conditions over several lines (heart) 2026-12-11: 116 tests, `verifyPlugin`
  compatible.
- Painting skips blocks outside the painted area 2026-12-11 (see "Painting" under Architecture): 107 tests,
  `verifyPlugin` compatible.
- Everything up to v0.3.0 tried in the IDE by the user 2026-12-15: looks fine.

## Possible future work

- More languages (Python, Java, ...): new adapter + `codeblockarcs-<lang>.xml` + optional `<depends>`. Indentation
  languages (Python) have no end tag: the end anchor would be the last line of the block.
- JavaScript: `<script>` in HTML / Twig / PHP (injected), Vue / Svelte single-file components, decorator arcs like
  PHP attributes.
- Smarter inference: `isset`/`empty` equivalences, `===`/`!==` of the same operands, `&&`/`||` parts. Keep it
  opaque-equality until there's a real need.
- Ideas from Twig Arcs: keyboard action to jump between matching tags / keywords.

## Files

- `src/main/java/io/github/donquixote/codeblockarcs/`: `ArcsLanguage`, `ArcsStructure`, `ArcsBlock`, `ArcsCondition`,
  `ArcsAssignment`, `CodeBlockArcsHighlighter`,
  `CodeBlockArcsEditorListener`, `CodeBlockArcsColors`, `CodeBlockArcsColorSettingsPage`, `CodeBlockArcsSettings`,
  `CodeBlockArcsConfigurable`.
- `src/main/java/io/github/donquixote/codeblockarcs/php/`: `PhpArcsLanguage` (adapter), `PhpBlocks` (PSI → blocks).
- `src/main/java/io/github/donquixote/codeblockarcs/twig/`: `TwigArcsLanguage` (adapter), `TwigBlocks` (PSI → blocks);
  registered in `codeblockarcs-twig.xml` (optional `<depends>com.jetbrains.twig</depends>`).
- `src/main/java/io/github/donquixote/codeblockarcs/javascript/`: `JsArcsLanguage` (adapter), `JsBlocks` (PSI →
  blocks); registered in `codeblockarcs-javascript.xml` (optional `<depends>JavaScript</depends>`). Tests:
  `javascript/JsBlocksTest`, `CodeBlockArcsHighlighterJsTest`.
- `src/main/resources/META-INF/plugin.xml` (extension point, optional PHP and Twig dependencies), `codeblockarcs-php.xml`
  / `codeblockarcs-twig.xml` (adapter registration), `pluginIcon.svg`.
- `src/test/java/io/github/donquixote/codeblockarcs/php/PhpBlocksTest.java`: expected tags, highlights, conditions,
  assignments per sample. `src/test/java/io/github/donquixote/codeblockarcs/CodeBlockArcsHighlighterTest.java`: engine
  behaviour with `<caret>` samples.
- `src/test/java/io/github/donquixote/codeblockarcs/twig/TwigBlocksTest.java` (Twig tags, kinds, conditions,
  assignments) and `src/test/java/io/github/donquixote/codeblockarcs/CodeBlockArcsHighlighterTwigTest.java` (engine
  with Twig samples; in the engine's package because `describe` is package-private).
- `prototype/index.html` (defaults follow the decisions above; settings stored under `codeBlockArcsPrototype2`):
  standalone browser mockup (canvas) of editor + gutter for trying visual variants before
  porting them (live settings, exported as JSON; edited sample and settings kept in localStorage). A select above the
  text box picks a sample (`SAMPLES`: main sample, overlapping arcs with good / poor code style, blocks that always
  run; edits kept per sample). Its tokenizer +
  brace matcher mimics `PhpBlocks` for braced syntax only (no alternative syntax; switch / match as outer + inner
  blocks, classes with the same rule as the plugin) and the engine's states
  / inference / matching. Samples whose name starts with "Twig" (shown under "Twig" in the select) use a Twig parser
  instead (`tokenizeTwig` / `parseTwig` / `twigCondition`, mimicking `TwigBlocks`: `x` / `endx` pairing also for
  unknown tags, else / elseif / `plural` as branch tags, kinds, conditions, `set`). Missing start / end tags get
  open arcs like in the plugin (`b.openStart` / `b.openEnd`, placeholder tags, `shapeOpen`; PHP: unclosed `{` at
  the end of the file, stray `}` at the top level; Twig: like `looseTags`); samples "Missing tags (while typing)"
  and "Twig: missing tags". Samples whose name starts with "JavaScript" (under "JavaScript") use `tokenizeJs` and the
  PHP parser with the flag `JS` set (mimicking `JsBlocks`: arrow functions and methods via `jsFunction`, identifiers
  as variables, `!a.b` negated, no braced-namespace rule; no regex literals, no destructuring assignments).
  Sample "JavaScript: nested closures" (2026-12-12): callbacks in callbacks, functions returning functions, a
  module wrapped in a function, promise chains, up to five levels.
  Samples "JavaScript: nested classes" (class as static field, class in a method, mixin) and setting
  "Class arcs (vs functions)" / "Class arcs: opacity" (defaults = the plugin's), the class background (`paintClassBackgrounds`,
  `findDocs`; color "Class background" per theme, setting "Class background"). Color settings show a hex field.
  Horizontal scrolling (2026-12-11): the canvas shows only the visible part (sticky in a content-wide `#inner`,
  native scrollbar); text area shifted by the scroll position, gutter fixed; the resize handle right of the editor
  makes the view narrow enough to scroll. Setting "Horizontal scrolling: arcs in the gutter": `stay` (what the plugin
  does now: the gutter painter draws at a fixed offset, so the gutter part of the arcs stays while the text-area part
  scrolls away), `scroll away` (the whole curves shifted in the gutter too, so the text-area part that scrolled out
  is redrawn in the gutter: the arcs move as one picture; clipped at the left edge of the arcs' area) or `re-fit to
  the visible area` (curves laid out in screen coordinates as if the hidden columns didn't exist: tag targets shifted
  left by the scroll, not past the text area's left edge; `curveShift` in `render`). User (2026-12-11): `scroll away`
  looks funny (arcs move into the gutter while their code disappears), `stay` is maybe still the best; `re-fit` only
  to look at, probably not for the plugin. Not decided.
  Multi-line parameter lists and conditions (2026-12-11; the heart is in the plugin, see its section): sample "Multi-line
  parameters and conditions", setting "Multi-line parameter list / condition" (functions, if / elseif, while / for /
  foreach): `one arc` (default, what the plugin does), `own arc + joint` (the head, keyword through `(`, and the body,
  `)` through `{`, are drawn as two arcs joined like `} else {`) or `own arcs meeting at 90° (heart)` (with `)` and
  `{` on one line: both arcs cut where their circles cross, each arriving at 45°, so they form a sideways heart whose
  point stays left of the code). Only drawing: the branch stays one branch (`tag.head` from `parse`; `drawCurves`
  draws each tag with a head as two parts, `vk` maps them to the real branch, both parts in its state), so
  exclusion / inference are unchanged; `(` and `)` join the matching highlights. No split when the body is on the `)`
  line (`) {}`). `heartX` / `shapeHeart` in `drawCurves`.
  Switch / match rethought (user idea 2026-12-13; user decision 2026-12-13: the per-case fan is the new default, not
  yet in the plugin): section "Switch / match", setting "Arcs": `one arc per case / arm, from switch / match`
  (default) or `one arc per case group / arm` (what the plugin does now): one dotted arc from the keyword's line to every case line (two labels on one line share one) or to every
  arm's first value. "One arc per case: shape": `overlapping arcs (shared trunk)` (default; the user's intent: every arc
  its own shape with the same nesting limit, so short ones are half circles and long ones share the top turn and
  the vertical line, drawn over each other: red / grey, then blue, then green on top, so a shared part is green if
  one of its arcs is, else blue if one is; tried first and rejected: one vertical trunk with branch-offs, all turns got the tiny radius of the first case)
  or `nested arcs` (all start at one point, last case outermost; squeezed when room is short).
  Only each arc's last turn (into its case; a half circle: its lower quarter) is conditional (dotted, the case's
  state); the start, top turn and vertical part are neutral like try / finally (non-conditional style, the switch's
  state; user decision), stroked as one path so overlaps don't add up, the outer arc too.
  Setting "One arc per case: the turn into the case" (user idea 2026-12-13, to compare; the transition from the thin
  line to the dots looked awkward): `dots (as conditional arcs)` or a solid line that starts like the neutral part
  (its width, opacity and the switch's color) and grows towards the case: `line growing thicker`, `… stronger` or `…
  thicker and stronger` (default, user decision 2026-12-14; to the dots' width / full opacity / the case's color,
  mixed along the way; `growLine`). It makes them look unlike if / else arcs, which may be fine: the cases don't wrap
  the conditional code. A match arm's S then continues as a solid line with the width and opacity the growing line
  ends with (`growEnds`). Where the turn leaves the shared vertical line (which goes on for longer arcs), the two
  strokes overlap for a few px and their opacities would add up (40% + 40% looks like 64%: the start looked stronger
  than the vertical line); there the growing line only adds the opacity that is missing (`trunkX` in `growLine`).
  Greying in case groups (user, 2026-12-14; it was: an excluded group's content greyed from its tag on, so its first
  case stayed black but further cases of the group, e.g. `case 'archived':` after a fall-through, were greyed with the
  code, since only the first case is the group's tag; the plugin does the same): setting "Greying out the cases of an
  excluded group" (`caseGrey`), for all drawings, also match arms with values on several lines: `cases never greyed,
  only the code between them` or `a case greyed when excluded (red), the code under it unless reached by falling
  through` (default, user decision 2026-12-14) (per case: its label greyed when its own state is excluded, also a
  group's first or only case; the code after case j greyed only when cases 0…j all are, so in the caret's group the
  code above the caret's case is greyed when the caret is on a later case's label).
  An excluded group's greyed content includes its `break;` / `return ...;` (user, 2026-12-14; it was left black,
  because the terminating statement is part of the next group's tag; `termEnd` on that tag). In the plugin too
  (`ArcsBlock.branchEnds`, 0.3.0). Likewise an arm's comma. Match arms (user,
  2026-12-14; `=>` was greyed in arms with values on several lines but not in one-line arms): the values are no code,
  only the result after `=>` is; a value line's greyed label runs on to the next value line, the last one through
  `=>`. So `cases never greyed`: values and `=>` stay, the result and its comma are greyed; `a case greyed when
  excluded`: an excluded value line is greyed with its comma; `=>` stays black while any value or the result can be
  reached (user), so it is greyed with the result, only when the whole arm is excluded.
  Rivers, tried and kept for comparison (not chosen): "Arcs" option `one arc per case / arm, flowing into rivers`
  (user idea 2026-12-13), model (user design,
  2026-12-13): per switch case group (fall-through) a virtual arc from its first `case` to its unconditional
  terminator (break / continue / return / throw / exit / die as a direct statement; the last group: its last
  statement), shaped like any arc (top turn, vertical part at `riverPos` 0.5 of the room between the fan's vertical
  line and the case keywords, bottom turn into the end line). The river = that arc from the first inflow on. Each
  case's inflow is a 90° counter turn that starts on the case line and ends tangent to the virtual arc at a point Q
  (rotated with the arc where Q is in its top turn); its radius follows from Q, (Q.y − case line) / (sin φ − cos φ),
  so it is small in the river's top turn (the first case right after `switch`: all parts below a line, user idea
  2026-12-13) and grows along the arc up to `riverInR` (16px; later cases: the S-curve). Of the Q the fan arc can
  reach, the one where min(inflow radius, fan's lower turn radius) is largest. The fan arcs flow left around the
  rivers and end at the angle the inflow needs (their lower turn), upper turn and vertical part sized to fit the
  height. If nothing fits: the river closer to the code (position 0.65, 0.8, 0.9). The end turn starts only below the last inflow, radius
  as large as the room allows. No outflows for break / return inside an if etc. (user decision: they crossed the if's
  arc). States like the old case-group arcs (group state, segments of the caret's group from `b.detail`). Blocks
  inside a group keep right of its river (so a river further left gives them room).
  Match: an arm whose values span several lines gets the same from its first value to the `=>` line (river at most a
  line left of the values, turns of a line at most; no children expected); arms on one line: a plain arc.
  Earlier tries (2026-12-13): river 8px left of the case keywords with 14px turns (too close to the code; children
  squeezed); arcs ending horizontal on the case line with an S-curve inflow, the river at a fixed x (the first case's
  arc had too big an upper radius and didn't connect, and its little room forced the river close to the code); 45°
  crossing of the case line with and without a straight part (looked bad / like jitter).
  Code: `riverGeom`, `riverShape`, `drawRivers` (next to `drawFan`).
  The radius limit (`radiusLimit`) applies to the fan, and blocks inside a case group get the radius of the arc
  passing them.
  States from the inner block (groups = detected fall-through): other groups red; in the caret's group: on a label
  that case green, the rest red; in the content after case j: later cases red, cases up to j blue (green if j is
  the group's first). "One arc per case: outer arc": the outer arc (thin line to `}`) as the fan's outermost arc,
  or none. A multi-line head (`switch (` … `)`): own arc to the `)` line, always joined to the case arcs by a
  counter arc (user, 2026-12-13; first: a heart where `) {`). The case arcs always start in the middle of the `{`
  line, where the counter arc ends; it starts at the `)` line, or where `) {` share a line, one full line above (above
  the `)`, user), less if the head's own arc would get under a line of height, at least half a line above. The head's
  own arc has the same radius in its upper and lower turn (user): its lower turn meets the counter arc tangentially
  wherever that is, so the joint may be diagonal (circles bending opposite ways: center distance = sum of the radii);
  the radius is the largest that the nesting limit and the height allow, by bisection; fallback: the horizontal joint.
  Match arms whose values span several lines (`one arc per case`, not with rivers; user 2026-12-13): the arm's arc ends
  at its first value, then an inverse S down to the `=>` line, the head's shape flipped vertically (counter arc from
  the first value line, diagonal tangential joint, an arc bulging left with one radius ending right at the `=>`
  line's text, no horizontal piece (user); its center is then right of the counter arc's, so the joint is on the
  drawn left half of its upper turn: centered at the arcs' common end x, left of the counter arc, it was on the right
  half and the arcs didn't join; `armS` in `drawFan`). After a head's counter arc, the case arcs start at its end
  and their lower turn ends at the switch's x as without a head (the connector covers the cases' indentation), so
  the lower turn may be bigger than the upper one (user); the upper turn keeps at least the counter arc's radius (at
  most half the height): with one line of height it was otherwise squeezed to ~4px next to the counter arc's 9px,
  which looked like a corner; then a horizontal piece leads on (`fromCounter`). The outer arc's connector to `}`
  starts where its arc ends (it was missing after a counter arc). Code: `b.fan` (states, in `render`), `drawFan` in `drawCurves`; sample
  "Switch and match".
  Screenshots without a desktop browser: `npm i playwright` +
  `npx playwright install --with-deps chromium` in a scratch directory, then load the file and screenshot `#c`. Settings "Joint" compare the `}`/`else` variants. Adapted from Twig Arcs' prototype
  (which also holds the rejected Twig-era variants: gutter columns, directional connectors, ...). Not part of the
  build. Quick parser check without a browser: stub `document`/`localStorage` and run the script with Node.
- `LICENSE`: MIT.
