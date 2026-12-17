# Line styles: prototype

The prototype's settings and the variants tried for the topics of `line-styles.md` (the plugin's rules are there).

## Function / method / class arcs

The prototype's "Function / method / class arcs → Line style" has the same default (thin solid) plus the
alternatives tried: thin dots, dots (same), dashes, sparse dots, faint dots.

## Glow

Prototype: the user wants try / finally to look like ordinary code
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

## Non-conditional blocks and parts

Prototype setting section
"Non-conditional blocks and parts": `dots (as conditional)` or `thin solid line` (default), width 0.75px (1px with the
caret inside; function arcs 1 / 1.5px), opacity 40% (`ncAlpha`; function arcs 60%; user asked for less intense:
opacity rather than an even thinner width, see "Width vs opacity" above); a counter arc between two
non-conditional parts is thin solid too (try → catch stays dotted). Code: `nonCond`, `ncLine` in `drawCurves`.

## Loops as a double line

Prototype: setting "Loops" (`loopLines`): `single line (as other non-conditional blocks)` or `double line`
(default): two solid lines of the thin line's width and opacity, `loopGap` (default 1px) apart;
one wide stroke with its middle erased on an offscreen layer (`dblStroke`, path calls recorded while `drawCurves`
runs; the pieces of a branch are painted together, `dblFlush`, so their joints don't darken), so it follows every
shape. Extra room for the extra width (user): the loop's nesting limit and that of the blocks inside it grow by
(`ncWidthActive` + `loopGap`) / 2 (`dblExtra`), so squeezed double lines keep the nest step between them. Sample "Loops"
(also in the untracked `examples/php/loops.php`): loop kinds, nested loops, loops and conditions, headers over several
lines, loops around try, loops in a closure.

## Teeth

Prototype: user idea (first called "crown"): function arcs get teeth on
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

## Radius limited by the parent

Prototype: checkbox under "Curves" (`radiusLimit`, default off there), also done as a nesting limit (`radii` in
`drawCurves`).

## Classes vs functions

Tried in the prototype and rejected: corners
of one line height with horizontal ends (also square / smaller radii; square: the arcs' curves were added to stand out
from the editor's straight lines; a class inside a function would also cross its round curve, since a nested curve
only keeps right of its parent's *leftmost* x), dashes, double line, an own color for class arcs, side hooks
(`__|__|__` along the class arc), a `)` / `]` curve along a doc comment, arcs ending between lines instead of in the
middle of the first / last line.
