# Curve shapes: prototype

The prototype's settings and the variants tried for the topics of `curve-shapes.md` (the plugin's rules are there).

## Joints

Options compared in the prototype and
rejected: small left-bulging arc, counter arc with cut arcs (tangent circle, `counterCircle`), separate arcs, the
old "arc runs on to the `else` line". Settings "Joint" compare the `}`/`else` variants.

## Parameter lists and conditions over several lines

Multi-line parameter lists and conditions (2026-12-11; the heart is in the plugin, see its section): sample "Multi-line
parameters and conditions", setting "Multi-line parameter list / condition" (functions, if / elseif, while / for /
foreach): `one arc` (default, what the plugin does), `own arc + joint` (the head, keyword through `(`, and the body,
`)` through `{`, are drawn as two arcs joined like `} else {`) or `own arcs meeting at 90° (heart)` (with `)` and
`{` on one line: both arcs cut where their circles cross, each arriving at 45°, so they form a sideways heart whose
point stays left of the code). Only drawing: the branch stays one branch (`tag.head` from `parse`; `drawCurves`
draws each tag with a head as two parts, `vk` maps them to the real branch, both parts in its state), so
exclusion / inference are unchanged; `(` and `)` join the matching highlights. No split when the body is on the `)`
line (`) {}`). `heartX` / `shapeHeart` in `drawCurves`.
The setting "Multi-line parameter list / condition" has a third option `own arc + joint` (joint even on one line),
not in the plugin.

## Attributes

The prototype has the same three modes.

## Parallel opening arcs

Prototype setting "Arc per case group: group with several cases / arm with several conditions": default `side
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
Code: `b.detail`, `strokeBranch`, `tag.opens`, sample function `steps()`.
