# Curve shapes: joints, heads, attributes, parallel openings

How arc parts meet and how branches with several heads / labels are drawn.

## Tangential joints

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
