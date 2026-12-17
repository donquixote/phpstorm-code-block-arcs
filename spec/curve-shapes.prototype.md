# Curve shapes: prototype

The prototype's settings for the topics of `curve-shapes.md`, including rejected variants that can still be selected.
The plugin's rules are in `curve-shapes.md`, removed variants in `curve-shapes.history.md`.

## Joints

Setting "Joint: shape" (`joint`):

- `counter arc (full 180°)`, as in the plugin.
- Rejected: `small arc` (bulging to the left), `counter arc (cut arcs)` (a circle that touches both arcs,
  `counterCircle`), `separate arcs`, and `arc to else` (the arc runs on to the line with the `else`).

## Parameter lists and conditions over several lines

Sample "Multi-line parameters and conditions". Setting "Multi-line parameter list / condition", for functions,
`if` / `elseif`, `while`, `for` and `foreach`:

- `one arc`: as the plugin with its setting off.
- `own arc + joint` (not in the plugin): the head, from the keyword to the `(`, and the body, from the `)` to the `{`,
  are drawn as two arcs that are joined like `} else {`, even where `) {` share a line.
- `own arcs meeting at 90° (heart)` (default, as in the plugin): where `)` and `{` share a line, both arcs are cut where
  their circles cross, so each arrives at 45°. Together they form a heart lying on its side, whose point stays left of
  the code.

This only changes the drawing. The branch stays one branch, so exclusion and inference do not change. `parse` sets
`tag.head`. `drawCurves` draws each tag with a head as two parts, and `vk` maps both parts to the real branch, so both
are in its state. The `(` and `)` become matching keywords too. A body that starts on the line of the `)`, as in
`) {}`, is not split. The code of the heart is `heartX` and `shapeHeart` in `drawCurves`.

## Attributes

The prototype has the same three modes as the plugin.

## Parallel opening arcs

Setting "Arc per case group: group with several cases / arm with several conditions":

- `side rivers into the group arc` (default; user idea 2026-12-13). The group's arc is a plain arc from its first case
  to its end, called the river. Each further case joins it with a "side river": a horizontal piece from its case
  keyword, then a left turn that meets the river tangentially.
  - The radius of the turn (user formula 2026-12-13): R0 is the radius that the case's own arc to the end of the group
    would have. If a quarter turn with R0 does not end on the vertical part of the river, the radius shrinks until it
    does, but not below `sideShrink` × R0. `sideShrink` is 0.95 by default (user decision 2026-12-13: "good", almost
    1). Otherwise the turn meets a turn of the river, as a circle inside it that touches it: with R0 above the vertical
    part, and with `sideShrink` × R0 below it. The horizontal piece fills the rest of the way to the case keyword. If
    nothing fits, the radii get smaller.
  - The setting `sideLimit` chooses this rule (default) or the alternative that was tried: shrink, but make the
    horizontal piece at most `sideHorizontal` × the radius (default 1), and below the vertical part take the smallest
    radius that allows, so the joint is as early as possible.
  - States, as with parallel opening arcs (`strokeSideRivers`): with the caret after case j, the river is green from the
    joint of case j on. From there, all cases that may have been taken (0 to j) have joined, even if that is only the
    last few pixels of the arc (user, 2026-12-13).
- `one arc per case to the group's end` (user idea 2026-12-13, for comparison). Each case has its own arc down to the
  end of the group, so a group has several final turns. Each arc is in the state of its case. The arcs of the cases
  that may have been taken turn green, in the state of segment j, from where they are less than 1.5px apart, which is
  where all possible ways in have come together.
- `parallel opening arcs`, as in the plugin: each further opening is a quarter circle from its tag into the vertical
  part, at a fixed point in `multiCurves`. If the last condition is on the closing line (`'draft',` /
  `'review' => 'grey',`), the final arc ends half a line lower. The radii are then tiny, about 4.5px, which the user
  decided to keep.
- `single opening arc`: only the group's first case has an opening arc.

The code is `b.detail`, `strokeBranch` and `tag.opens`. The sample is the function `steps()`.
