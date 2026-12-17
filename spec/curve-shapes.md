# Curve shapes: joints, heads, attributes, parallel openings

How arc parts meet and how branches with several heads / labels are drawn.

## Tangential joints

Wherever two arc parts meet (a turn and a vertical line, an opening arc and its group's curve, a connector and a turn),
they meet **tangentially** (user decision): same point, same direction, no corner. To build a joint, solve for it: a
circle that meets a straight line tangentially has its center on the perpendicular at the meeting point; two circles
that meet tangentially have their centers on one line through the meeting point (internally tangent: center distance =
difference of the radii; externally, e.g. a counter arc: = their sum). If the radii fit nowhere, make them smaller or
add a straight piece (e.g. a horizontal connector) rather than accept a corner.

The only intentional corners: 90° at the heart (parameter list / condition over several lines, `) {` on one line) and
180° where the arcs of two conditional branches meet on one line (e.g. `} else {`). Check every new shape for this,
also in edge cases (short groups, little height, cases right after `switch`, a last value on the closing line).
Tests: `CodeBlockArcsShapesTest`.

## Joints

Where a branch ends on another line than the next starts (`}` / `else` in Drupal style, `break;` / `case`, `,` /
next arm, attributes / declaration), the curves are joined by a **counter arc, full 180°** (user decision): a
right-bulging half circle from the end line to the start line (radius at most half a line; longer gaps get a
vertical middle), placed so its dots keep **2px** (`COUNTER_GAP`) from the code. The curves on both sides turn
horizontal at the counter arc's x, so the `if` arc's closing quarter and the `else` arc's opening quarter are
smaller than their other ends (`outlineXY`). **Color: blue unless both neighbours have the same state** (user decision).

Engine: per tag `anchors` (start line of the next branch) and `ArcsBlock.endAnchors` (end line of the previous one),
`Block.endLines`, `curves()` builds outlines from `Piece`s (left-side arcs / vertical lines) and `counterPath()`.

**Switch case groups / match arms** (only drawn this way with "one arc per case group", see `switch-match.md`): setting
"Join switch case groups and match arms with counter arcs" (`CodeBlockArcsSettings.caseJoints`,
`ArcsBlock.caseGroups`), default off = separate arcs.

Rejected: a small left-bulging arc, a counter arc with cut arcs, separate arcs, the arc running on to the `else` line.

## Parameter lists and conditions over several lines

Setting: one checkbox (user decision) "Own arc for a parameter list or condition over several lines"
(`CodeBlockArcsSettings.headArcs`, default on, user decision), section "Parameter Lists and Conditions", shown with PHP
or JavaScript. Covers functions / methods / closures (JS: also arrow functions), if / elseif and while / for / foreach.
Not do, catch, classes, Twig; switch / match have their own head arc (see `switch-match.md`).

A branch whose head (`(` … `)`) spans several lines is **drawn** as two parts, the head (tag to the `)` line) and the
body (`{` line to the end). It stays **one branch** for states, exclusion and inference (an own condition branch would
break them), so both parts take the branch's state.

- `)` and `{` on one line: the parts meet in a point (**heart**). Both are cut from arcs with radius R where their
  circles cross, each arriving at 45°, the point R/√2 left of where they would touch (short of the code); R = the
  room to the left, at most what both parts' heights allow.
- `)` and `{` on different lines: the usual counter arc.
- The body on the `{` line (`) {}`): no split.

With the setting, `(` and `)` join the matching highlights.

Code: adapters report `ArcsBlock.Head` per branch (`heads`, `withHeads` / `withHead`), found by `ArcsHeads.find`
(first `(` after the keyword and its `)` by leaf text); the engine keeps per branch {`)` line, `{` line}
(`Block.heads`, only with the setting) and lays out drawn parts in `curves()` (`pk` / `pl` / `pe` / `body`,
`heartX`, `outlineHeart`). Tests: `CodeBlockArcsHeadsTest` (hook `describeCurvePoints`).

## Attributes

PHP setting "Attributes above functions and classes" (`CodeBlockArcsSettings.attributes`):

- **Own arc, joined to the declaration's arc** (default, user decision): the attribute groups on the lines above get a
  first branch from the first to the last of them (a small half circle for one line), joined by a counter arc to the
  declaration. `fallsThrough` [true, false], `alwaysRuns` [true, true]: both parts are green whenever the caret is in
  the declaration. Unlike finally, not with the caret after it: the engine skips the "after the block" rule for SCOPE
  blocks, since passing a declaration doesn't run it.
- **Part of the declaration's arc**: its tag starts at the first attribute.
- **Not part of the arc.**

An attribute on the declaration's own line (`#[Pure] public function`) is never part of it.
`PhpBlocks.declarationBlock` (functions and classes), `PhpAttributesList` children before the keyword on earlier lines.

## Parallel opening arcs

Drawn only with "one arc per case group" (see `switch-match.md`); the states below also apply to the fan.

A case group with several cases (stacked labels or cases that fall through into it) or an arm with conditions on
several lines gets one opening arc per case / condition line and one shared closing arc (user idea). The group's
curve is quarter + vertical + quarter (`outlineMulti`), its radius half the room below the last opening, so the last
opening's quarter circle is the upper half of the closing turn's circle and flows into it tangentially. No cap on the
radius (user). Each further opening is a quarter circle from its tag into the vertical part (`multiCurves()`). If the
last condition is on the closing line (`'draft',` / `'review' => 'grey',`), the closing arc ends half a line lower; the
radii are then tiny (~4.5px): kept (user decision).

Rejected: one opening arc per group, side rivers, one arc per case to the group's end.

**States of the parts** (user rule, e.g. `case A: do_a(); case B: do_b(); case C: do_c(); break;`): segment j of the
shared curve runs from where opening j joins to where opening j+1 joins (the last one includes the closing arc).

- Caret on case label j: opening j active, the other openings red; segments from j on active, before j red.
- Caret in the content after opening j (e.g. `do_b()`): openings up to j undecided (blue: unknown how we got in), but
  if j is the first opening, it is active (only one way in); later openings red; segments from j on active, before j
  blue.
- Match arms the same (on a condition = on a label; in the result = content after the last opening).

Engine: `ArcsBlock.labels` (per branch the label ranges), `Block.openLines` / `openEnds`, `Detail` (states, computed in
`details()`).
