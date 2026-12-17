# Switch and match

PHP switch and match, JavaScript / TypeScript switch: same rules, settings shared by all languages. The adapters report
two blocks: an outer one-branch block from the header to `}` and an inner block (`caseGroups`) with one exclusive branch
per **case group** (cases that fall through belong to one group) / **arm**.

## Two drawings

Setting "Switch and Match" (`CodeBlockArcsSettings.switchArcs`, user decision; one of the two may be removed later):

- `cases` (default): **one arc per case / arm**, fanning out from the switch / match line ("the fan", below).
- `groups`: one arc per case group / arm, inside the outer block's own arc. See "Parallel opening arcs" and "Joints"
  (sub-option `caseJoints`) in `curve-shapes.md`.

## The fan

One arc from the keyword's line to every case label line (two labels on one line share one) or to every arm's first
value, and a thin outer arc to `}`. All overlap with the same nesting limit: every arc has its own shape, short ones
are half circles, long ones share the top turn and the vertical line. No sub-settings (user decision).

- **Neutral parts** (start, top turn, vertical line, outer arc; user decision): one PLAIN path, so overlaps don't add
  up, in the outer block's state. They are not conditional, like try / finally.
- **The turn into each case** is a solid line **growing thicker and stronger** (user decision; `Line.GROW`,
  `paintGrowing`): per flattened segment, width `PLAIN_LINE` → `DOT` / `DOT_ACTIVE`, opacity `PLAIN_ALPHA(_ACTIVE)` → 1,
  color from the switch's (`Curve.from`) to the case's. Where it still runs on a longer arc's vertical line
  (`Curve.trunkX`), it only adds the missing opacity; otherwise the start looks stronger than the vertical line.
- **States**: the group's state; in the caret's group with several label lines per label (`Detail.opens`, see "States of
  the parts" in `curve-shapes.md`); match: the arm's.
- **A head over several lines** (`switch (` … `)`) always has its own arc and a counter arc, not controlled by
  `headArcs`. The head's arc has the same radius in both turns (user), so its joint with the counter arc may be
  diagonal; the case arcs start where the counter arc ends. The per-group drawing has no head arc.
- **A match arm with values on several lines**: the arm's arc ends at its first value, then an inverse S leads to the
  last value's line, also with only two lines. It is drawn with the growing line's end width and full opacity, in the
  arm's color (`Line.GROWN`).

Rejected: rivers, nested arcs, one trunk with branch-offs, dots for the turn into the case, no outer arc.

Engine: adapters mark the outer block with `ArcsBlock.withCases(SWITCH / MATCH)`. The inner block is then not drawn
itself: `CodeBlockArcsHighlighter.fan`, called from `curves()` for the outer block, draws both and sets the inner
block's per-group lefts / radii for the blocks inside (the arc to the next group's first case, or the outer arc).
Ends: `openLines`, or the group's tag line; `outline` per end. Head: adapters report it as the outer block's `Head`;
`buildModel` keeps it as `Block.fanHead` (`Block.heads` stays null); `headFits` / `headCenterY`, `fromCounter`. Arm:
`armS`, record `ArmS`, `armFits`.

Tests: `CodeBlockArcsFanTest` (`CodeBlockArcsHighlighterTest` pins `groups`); render: `CodeBlockArcsRenderTest`
`testRenderSwitch` / `testRenderSwitchHeads` / `testRenderMatch` (one file per test method: the fixture reuses the
editor, whose painters keep the first file's state). Sample file: the untracked `examples/php/switch-and-match.php`.

## Greying of cases

Setting `CodeBlockArcsSettings.caseGrey`, for both drawings:

- `excluded` (default, user decision): a case label / match value is greyed when it is excluded itself, the code under
  it unless it can be reached by falling through; `=>` only with the arm's result.
- `never`: labels and values are never greyed, only the code between them.

In both, an excluded group's `break;` / `return ...;` and an arm's comma are greyed with the content: adapters report
where a group's content ends (`ArcsBlock.branchEnds`). `excludedText` / `caseText` (per label line of a group / arm; a
match's values are labels). Test hook `describeGreyed`.
