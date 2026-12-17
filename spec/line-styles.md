# Line styles

Function / class arcs, glow, teeth, non-conditional blocks, loops, radius limit. The prototype's settings and the
variants tried there: `line-styles.prototype.md`.

## Line style for function / method / class arcs (decided, in the plugin)

The user wondered about an alternative curve line style for functions/methods (they are many and long, so their
arcs dominate). User preference: **a thinner / fainter solid line** in the same color (not dots, not thin dots).
Width vs opacity: the user doesn't mind which. For other users it matters: a sub-pixel width (0.5px) only looks faint
at 100% scaling; at 200% it is a crisp full-color device pixel, at 150% in between, and it renders unevenly along
curves. Perceived weight is about the same either way (user: below acuity, width × contrast is what counts); the technical
argument decided it. **Plugin (2026-11-29): SCOPE blocks (functions, methods, closures, classes) are drawn as a solid
line, 1px (1.5px with the caret inside), the branch's color at 60% opacity** (`SCOPE_LINE`, `SCOPE_LINE_ACTIVE`,
`SCOPE_ALPHA`, `Curve.line` in `CodeBlockArcsHighlighter`). Fixed, not configurable (user decision).

## Glow

**Glow (2026-12-12; in the plugin 2026-12-13, simple choices, user decisions):** why (user): try / finally should
look like ordinary code, which would clash with function arcs; a glow on their outside (left) tells functions apart.
Plugin: setting `CodeBlockArcsSettings.glow` (radio buttons "Function Arcs: Glow"): no glow, on functions (and closures,
not methods), on functions and methods (default; user decision 2026-12-13: on by default for discovery, users can
switch it off; tests that check curves pin glow and teeth off in `setUp` and restore the defaults in `tearDown`); always the arc's color, soft (squared) fade, 1 line height wide, 20% next
to the arc (`GLOW_ALPHA`). `paintGlow`: the outline per function (`Edge`, collected by `curves(..., edges)`: its
parts, the counter arcs between them and the connectors at its open ends, as runs of connected parts) stroked in
bands of 1.5px (`GLOW_BAND`) from the widest, clipped to its outside, on an offscreen layer with `AlphaComposite.Src`
(a band replaces what is there, so overlapping glows combine by their maximum; adding them up made a saturated block
between methods). Text area: own highlighter
(`GlowPainter`) with `CustomHighlighterOrder.AFTER_BACKGROUND` (after caret row / selection, before the text;
experimental API like the class background's: verifyPlugin now "Compatible. 6 usages of experimental API", 3 of
them in `GlowPainter`); gutter: in `GutterPainter`, before the curves (not after the class
background in `GutterTintPainter`: there the class background covered the glow of methods, seen in a render). Test
`CodeBlockArcsRenderTest` (only with `-Dcodeblockarcs.render=<dir>`) writes PNGs of a rendered sample
(`renderForTest`). Glow and teeth can be combined.

## Non-conditional blocks and parts

**Non-conditional blocks and parts (2026-12-12; in the plugin 2026-12-13):** user: any block or part that is not
conditional gets a thin solid line: loops (`foreach` "not strictly conditional"; not the `else` of Twig's
`for ... else`), the outer block of switch / match (not the case groups / arms), try and finally (not catch), Twig's
other blocks (`block`, `embed`, ...). Same round curves as everything else (user: no bracket; tried a straight
bracket, rejected); told apart from function arcs by being thinner, fainter and having no glow.
**Plugin (user decisions 2026-12-13):** always on, no setting; **1px** (also with the caret inside) at **30%**
opacity, 40% with the caret inside (`PLAIN_LINE`, `PLAIN_ALPHA`, `PLAIN_ALPHA_ACTIVE`, `Line.PLAIN`): not the
prototype's sub-pixel 0.75px (see "Width vs opacity"). Adapters mark the branches (`ArcsBlock.nonConditional`,
`withNonConditional` / `asNonConditional`): loops, outer switch / match, try + finally (= `alwaysRuns`); Twig: a
for's body, and other blocks with a single branch (not with `else` / `plural`: those are alternatives; not a stray
end tag, unknown what it closes). Not marked: an if / elseif without condition (broken code, kind OTHER). Test hook
`describeCurveLines`.

## Loops as a double line

**Loops as a double line** (user idea 2026-12-14, tried in the prototype; default in both, user decision
2026-12-14). Plugin: setting `CodeBlockArcsSettings.loopLines` (`double` default / `single`; radio buttons "Loops", for
all languages), `Line.DOUBLE` for a loop's body (`doubleLine(b, k)`: kind LOOP and non-conditional, so not the else
of Twig's for ... else), painted as the `Area` of a stroke 2 × PLAIN_LINE + LOOP_GAP (1px) wide minus a LOOP_GAP
stroke, at the PLAIN opacity. Extra room for the extra width (user): `doubleExtra` = (PLAIN_LINE + LOOP_GAP) / 2 on
the loop's and its children's limits, so squeezed double lines keep the nest step between them. Tests:
`testLoopDoubleLineGetsRoom`, `describeCurveLines` gives DOUBLE; `CodeBlockArcsRenderTest.testRenderLoops`. Tried in
the IDE 2026-12-15.

## Teeth

**Teeth (2026-12-12; in the plugin 2026-12-13, simple choices, user decisions):** plugin: setting
`CodeBlockArcsSettings.teeth` (radio buttons "Function Arcs: Teeth"): no teeth, on functions and methods
(and closures; default until 2026-12-14), on functions, methods and classes (classes: pointing inward; default,
user decision 2026-12-14; first default functions and methods, 2026-12-13, like the glow's). Only triangles whose bases touch and
replace the line (the function's / class's curves, counter arcs and connectors are not drawn, `hide` in `curves()`;
a one-line block keeps its line), spacing 5px, length 5px (`TEETH_SPACING`, `TEETH_LENGTH`), on the curve itself.
`teethShape` works on the flattened outline (`Edge` runs, see "Glow"): the radius at a point is the
circle through it and its neighbours (no per-piece radius as in the prototype). Room: a function's nesting limit
grows by the teeth's length, and so does that of a class's children with class teeth. Function-arc opacity (60%),
class-arc opacity (35%), the arc's state color. Test hooks `describeEdgeLefts`; render test variants.
Length cap: a tooth is at most the radius of the curve where it sits, 1/2 of it on the curve's inside (pointing
towards the center) (user: long teeth look wrong in very sharp curves). Continuity (user): from one tooth to the
next the length grows by at most 0.5px per px along the line (`TEETH_GROWTH`; a forward and a backward pass along
each outline), so next to a sharp curve they get longer step by step. The reserved room still counts the full
length. A shortened tooth is narrower too, in proportion (same shape; at least 1/4 of its width; user request
2026-12-13), and the narrower teeth sit closer together, so the row stays closed and replaces the line (smaller
teeth, more of them, like at the back of a jaw). For this the lengths are computed on samples every 0.5px along the
outline (not only at the teeth).

## Radius limited by the parent

**Radius limited by the parent (2026-12-12; in the plugin 2026-12-13, always on, no setting: user decision):** user
idea: a nested curve's radius is at most the radius of the parent branch it is in, so with properly indented code
nested curves stay one indent right of their parent's instead of all reaching into the gutter. A parent with no
room (radius 0, a straight line) sets no limit. Done as a nesting limit (`limit = max(limit, bx - parentRadius)`,
parent radius = the largest arc radius of the parent branch's drawn curve), so every shape (joints, hearts, open
ends) follows. Plugin: `radii` in `curves()`.

## Classes vs functions

**Classes vs functions (2026-12-08, user decisions):** class arcs are fainter (`CLASS_ALPHA` 35% vs 60%; adapters
mark classes with `ArcsBlock.asClass()`, `classLike`), same round curve. Variants tried in the prototype and
rejected: see `line-styles.prototype.md`.
