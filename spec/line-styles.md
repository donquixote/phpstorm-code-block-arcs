# Line styles

Function / class arcs, glow, teeth, non-conditional blocks, loops, radius limit.

## Functions, methods, classes

SCOPE blocks (functions, methods, closures, classes) are drawn as a **thin, faint solid line** in the branch's color
(user decision: not dots; they are many and long, so their arcs would dominate): 1px, 1.5px with the caret inside, at
60% opacity (`SCOPE_LINE`, `SCOPE_LINE_ACTIVE`, `SCOPE_ALPHA`, `Curve.line`). Fixed, not configurable (user decision).

**Width vs opacity**: fainter means lower opacity, not a sub-pixel width. A width of 0.5px only looks faint at 100%
scaling; at 200% it is a crisp full-color device pixel, at 150% in between, and it renders unevenly along curves.

**Classes vs functions** (user decision): class arcs have the same round curve but are fainter, 35% (`CLASS_ALPHA`;
adapters mark classes with `ArcsBlock.asClass()`, `classLike`).

Rejected: thin / sparse / faint dots, dashes; for classes also corners, double line, an own color, side hooks.

## Glow

Setting `CodeBlockArcsSettings.glow` (radio buttons "Function Arcs: Glow"; user decisions): no glow, on functions (and
closures, not methods), on functions and methods (default: on by default for discovery, users can switch it off).
It sets function arcs apart on their outside (left). Always the arc's color, 20% next to the arc (`GLOW_ALPHA`), soft
(squared) fade, 1 line height wide. Can be combined with teeth. Rejected: a linear fade.

`paintGlow`: the outline per function (`Edge`, collected by `curves(..., edges)`: its parts, the counter arcs between
them and the connectors at its open ends, as runs of connected parts) is stroked in bands of 1.5px (`GLOW_BAND`) from
the widest, clipped to its outside, on an offscreen layer with `AlphaComposite.Src`: a band replaces what is there, so
overlapping glows combine by their maximum (adding them up makes a saturated block between methods).

- Text area: own highlighter (`GlowPainter`) with `CustomHighlighterOrder.AFTER_BACKGROUND` (after caret row /
  selection, before the text). This is experimental API, like the class background's: `verifyPlugin` reports
  "Compatible. 6 usages of experimental API", 3 of them in `GlowPainter`.
- Gutter: in `GutterPainter`, before the curves. Not in `GutterTintPainter`: there the class background covers the
  glow of methods.

Tests that check curves pin glow and teeth off in `setUp` and restore the defaults in `tearDown`.
`CodeBlockArcsRenderTest` (only with `-Dcodeblockarcs.render=<dir>`) writes PNGs of a rendered sample
(`renderForTest`).

## Teeth

Setting `CodeBlockArcsSettings.teeth` (radio buttons "Function Arcs: Teeth"; user decisions): no teeth, on functions
and methods (and closures), on functions, methods and classes (default; classes: pointing inward, right).

Triangles like a shark's teeth whose bases touch and **replace the line**: the function's / class's curves, counter
arcs and connectors are not drawn (`hide` in `curves()`); a one-line block keeps its line. Spacing 5px, length 5px
(`TEETH_SPACING`, `TEETH_LENGTH`), on the curve itself. Color and opacity as the line's (functions 60%, classes 35%).

- **Length cap**: at most the radius of the curve where a tooth sits, 1/2 of it on the curve's inside (user: long
  teeth look wrong in very sharp curves).
- **Continuity** (user): along the line the length grows by at most 0.5px per px (`TEETH_GROWTH`; a forward and a
  backward pass along each outline), so next to a sharp curve the teeth get longer step by step.
- **A shortened tooth is narrower too** (user), in proportion, at least 1/4 of its width (`TEETH_MIN_SCALE`), and the
  narrower teeth sit closer together, so the row stays closed. For this the lengths are computed on samples every
  0.5px (`TEETH_SAMPLE`), not only at the teeth.
- **Room**: a function's nesting limit grows by the teeth's full length, and so does that of a class's children with
  class teeth.

`teethShape` works on the flattened outline (`Edge` runs, see "Glow"): the radius at a point is the circle through it
and its neighbours. Test hook `describeEdgeLefts`; render test variants. Rejected: dots, rays, floating triangles.

## Non-conditional blocks and parts

Any block or part that is not conditional gets a thin solid line instead of dots (user): loops (not the `else` of
Twig's `for ... else`), the outer block of switch / match (not the case groups / arms), try and finally (not catch),
Twig's other blocks (`block`, `embed`, ...). Same round curves as everything else; told apart from function arcs by
being fainter and having no glow. Always on, no setting (user decision): 1px, also with the caret inside, at 30%
opacity, 40% with the caret inside (`PLAIN_LINE`, `PLAIN_ALPHA`, `PLAIN_ALPHA_ACTIVE`, `Line.PLAIN`). A counter arc
between two non-conditional parts is thin solid too; try → catch stays dotted. Rejected: a straight bracket instead
of the round curve.

Adapters mark the branches (`ArcsBlock.nonConditional`, `withNonConditional` / `asNonConditional`): loops, outer
switch / match, try + finally (= `alwaysRuns`); Twig: a for's body, and other blocks with a single branch (not with
`else` / `plural`: those are alternatives; not a stray end tag, unknown what it closes). Not marked: an if / elseif
without condition (broken code, kind OTHER). Test hook `describeCurveLines`.

## Loops as a double line

Setting `CodeBlockArcsSettings.loopLines` (radio buttons "Loops", for all languages): `double` (default, user decision)
or `single` (as the other non-conditional blocks). `Line.DOUBLE` for a loop's body (`doubleLine(b, k)`: kind LOOP and
non-conditional, so not the else of Twig's `for ... else`): the `Area` of a stroke 2 × `PLAIN_LINE` + `LOOP_GAP` (1px)
wide minus a `LOOP_GAP` stroke, at the PLAIN opacity. Extra room (user): `doubleExtra` = (`PLAIN_LINE` + `LOOP_GAP`) / 2
on the loop's and its children's limits, so squeezed double lines keep the nest step between them. Tests:
`testLoopDoubleLineGetsRoom`, `CodeBlockArcsRenderTest.testRenderLoops`.

## Radius limited by the parent

A nested curve's radius is at most the radius of the parent branch it is in (user decision; always on, no setting), so
with properly indented code nested curves stay one indent right of their parent's instead of all reaching into the
gutter. A parent with no room (radius 0, a straight line) sets no limit. Done as a nesting limit
(`limit = max(limit, bx - parentRadius)`, parent radius = the largest arc radius of the parent branch's drawn curve;
`radii` in `curves()`), so every shape (joints, hearts, open ends) follows.
