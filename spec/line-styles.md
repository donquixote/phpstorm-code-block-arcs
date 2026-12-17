# Line styles

Function / class arcs, glow, teeth, non-conditional blocks, loops, radius limit.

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
