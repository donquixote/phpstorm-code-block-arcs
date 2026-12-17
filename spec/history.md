# History

What was done when, and the old status notes (test counts are outdated). Rarely needed.

## Done log (formerly "Open questions")

Done (2026-11-30): tried in the real IDE (looks good; settings dialog reworked; branch arcs of a block aligned);
gutter widening dropped (see "Gutter width" in architecture.md); name, id, repo and the short display name decided
(see "Naming"); Twig decided (see "Twig: decided split").
Done (2026-12-01): the Twig `{% %}` / `{{ }}` / `{# #}` backgrounds were extracted into the separate plugin Twig Tag
Backgrounds (see "Twig: decided split"); nothing to do here except not adding backgrounds.
Done (2026-12-04): this code replaced Twig Arcs in the Twig Arcs repo (see AGENTS.md); build, tests and `verifyPlugin`
pass there.
Done (2026-12-06): the Twig adapter (see "Twig adapter (`twig/TwigBlocks.java`)"); plugin.xml description,
README and change notes mention Twig.
Done (2026-12-06): missing start / end tags (see "Missing tags").
Done (2026-12-07): the user tried the Twig adapter and the missing-tag arcs in the real IDE: looks fine.
Done (2026-12-07): icon kept (Twig Arcs' icon fits every language; user decision). Only fix: both arcs' dot
spacing 5.24 → 5.2, because 5.24 left the last dot 0.01 before the arc's end (length 26.21 = 5 × 5.2421), so renderers
dropped it. Variants compared and not taken: fewer / bigger dots, solid lines. No per-size icons: the IDE only knows
`pluginIcon.svg` + `pluginIcon_dark.svg` (none so far; the light one is used on dark themes too).

Done (2026-12-13, prototype): switch / match redesigned: one arc per case / arm from the switch / match line (see
"Switch / match rethought" in prototype.md). Ported: see switch-match.md.

Done (2026-12-07): JavaScript + TypeScript adapter (see "JavaScript / TypeScript adapter"). Tried in the IDE
2026-12-15. In the prototype too (samples "JavaScript: ...").

Done (2026-12-15): the user tried everything listed as "Not yet tried in the IDE" up to v0.3.0 (JS / TS, class
background, head arcs, clipped painting, switch / match fan, double loop lines, exit keywords): looks fine.

## Status

- Set up 2026-11-29, everything above implemented the same day. `./gradlew test` passes (57 tests:
  `PhpBlocksTest` 23 for tags/highlights/conditions/assignments, switch/match/classes/attributes;
  `CodeBlockArcsHighlighterTest` 34 for branch states, inference, try/catch, caret areas, comments, part states, and the
  curve geometry via `describeCurves`), `buildPlugin` works, `verifyPlugin`: compatible, no problems.

- Tried in the real IDE by the user 2026-11-30: looks good (not every case checked).
- In git since 2026-12-04: replaced Twig Arcs in its repo (see AGENTS.md).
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
- Painting skips blocks outside the painted area 2026-12-11 (see "Painting" in architecture.md): 107 tests,
  `verifyPlugin` compatible.
- Everything up to v0.3.0 tried in the IDE by the user 2026-12-15: looks fine.
