# Switch and match: prototype

The prototype's settings for the topics of `switch-match.md`, including rejected variants that can still be selected.
The plugin's rules are in `switch-match.md`, removed variants in `switch-match.history.md`. The settings are in the
section "Switch / match", and the sample is "Switch and match". The code is `b.fan` for the states, in `render`, and
`drawFan` in `drawCurves`.

Setting "Arcs" (`switchArcs`):

- `one arc per case / arm, from switch / match` (default, as in the plugin): the fan, see below.
- `one arc per case group / arm`: the plugin's other drawing. Its settings are in `curve-shapes.prototype.md`.
- `one arc per case / arm, flowing into rivers` (rejected): see "Rivers".

## The fan

One arc runs from the line of the `switch` or `match` keyword to every case line, or to the first value of every arm.
Two labels on one line share an arc.

- **"One arc per case: shape"** (`switchShape`):
  - `overlapping arcs (shared trunk)` (default). Every arc has its own shape, with the same nesting limit, and they are
    drawn over each other: red and grey first, then blue, then green on top. So a shared part is green if one of its
    arcs is green, otherwise blue if one of them is blue.
  - `nested arcs` (rejected). All arcs start at one point, and the last case gets the outermost arc. They are squeezed
    when there is little room.
- **"One arc per case: outer arc"** (`switchOuter`): the thin line to the `}` as the outermost arc of the fan
  (default), or none.
- **Neutral and conditional parts.** Only the last turn of each arc, into its case, is conditional and in the case's
  state. For a half circle, that is its lower quarter. The start, the upper turn and the vertical part are neutral like
  `try` and `finally`: in the non-conditional style and the switch's state. They are stroked as one path, so overlaps
  do not get stronger. This includes the outer arc.
- **"One arc per case: the turn into the case"** (`switchTurn`): `dots (as conditional arcs)`, or a solid line that
  starts like the neutral part, in its width, opacity and the switch's color, and grows towards the case. It grows
  `thicker`, `stronger`, or `thicker and stronger` (default), up to the width of the dots, full opacity and the color
  of the case, mixing along the way (`growLine`). This makes the turns look unlike the arcs of `if` / `else`, which may
  be fine, because the cases do not wrap conditional code. The S of a match arm then continues as a solid line with
  the width and opacity that the growing line ends with (`growEnds`).
- **Overlap at the trunk.** Where the turn leaves the shared vertical line, which goes on for the longer arcs, the two
  strokes overlap for a few pixels. Their opacities would add up: 40% and 40% look like 64%. There, the growing line
  only adds the opacity that is missing (`trunkX` in `growLine`).
- **States** come from the inner block, whose groups are the detected fall-through. The other groups are red. In the
  caret's group: with the caret on a label, that case is green and the rest are red. In the content after case j, the
  later cases are red, and the cases up to j are blue, or green if j is the group's first case.
- **Radius limit** (`radiusLimit`): it applies to the fan. Blocks inside a case group get the radius of the arc that
  passes them.

### A head over several lines

`switch (` … `)` over several lines gets its own arc down to the line of the `)`. It is always joined to the case arcs
by a counter arc (user).

- The case arcs always start in the middle of the line with the `{`, where the counter arc ends. The counter arc starts
  at the line of the `)`. Where `) {` share a line, it starts one full line above (above the `)`, user). It starts less
  than a line above if the head's own arc would otherwise get less than a line of height, but at least half a line
  above.
- The head's own arc has the same radius in its upper and lower turn (user). Its lower turn meets the counter arc
  tangentially, wherever that is, so the joint may be diagonal. The two circles bend in opposite directions, so the
  distance between their centers is the sum of their radii. The radius is the largest that the nesting limit and the
  height allow, found by bisection. If none fits, the joint is horizontal.
- After the counter arc, the lower turn of the case arcs ends at the switch's horizontal position, as without a head,
  because the connector covers the indentation of the cases. So the lower turn may be bigger than the upper one
  (user). The upper turn keeps at least the counter arc's radius, at most half the height, and then a horizontal piece
  leads on (`fromCounter`). With one line of height, it would otherwise be squeezed to about 4px next to the counter
  arc's 9px, which looks like a corner.

### A match arm with values on several lines

Not with rivers (user). The arm's arc ends at its first value. Then an inverse S leads down to the line of the `=>`.
It is the shape of the head, flipped vertically: a counter arc from the line of the first value, a diagonal tangential
joint, and an arc with one radius that bulges left and ends right at the text of the `=>` line, without a horizontal
piece (user). Its center is right of the counter arc's center, so the joint is on the drawn left half of its upper
turn. Centered at the common end of the arcs, left of the counter arc, the joint would be on the right half, and the
arcs would not meet. The code is `armS` in `drawFan`.

## Greying of cases

Setting "Greying out the cases of an excluded group" (`caseGrey`), for all drawings:

- `cases never greyed, only the code between them`. Match values and the `=>` stay black too. The result and its comma
  are greyed.
- `a case greyed when excluded (red), the code under it unless reached by falling through` (default). A label is greyed
  when its own state is excluded. This includes the first or only case of a group. The code after case j is greyed only
  when cases 0 to j all are. So in the caret's group, the code above the caret's case is greyed when the caret is on
  the label of a later case. An excluded value line is greyed with its comma. The `=>` stays black while any value or
  the result can be reached (user), so it is only greyed together with the result, when the whole arm is excluded.

The greyed content of an excluded group includes its `break;` or `return ...;` (`termEnd` on the next group's tag), and
likewise the comma of an arm. For match arms (user): the values are not code, only the result after the `=>` is. The
greyed label of a value line runs on to the next value line, and the last one through the `=>`.

## Rivers (rejected, kept for comparison)

User idea and design. Each case group of a switch (the cases that fall through into each other) has a virtual arc from
its first `case` to the statement that ends it unconditionally: a `break`, `continue`, `return`, `throw`, `exit` or
`die` as a direct statement, or for the last group its last statement. This arc is shaped like any arc: an upper turn,
a vertical part at `riverPos`, which is 0.5 of the room between the fan's vertical line and the case keywords, and a
lower turn into the end line. The river is this arc from its first inflow on.

- **Inflows.** Each case flows in with a 90° counter turn that starts on the case line and ends tangent to the virtual
  arc at a point Q. Where Q is in the arc's upper turn, the counter turn is rotated with the arc. Its radius follows
  from Q: (Q.y − case line) / (sin φ − cos φ). So it is small in the river's upper turn, and all parts are below a line
  for the first case right after the `switch` (user idea). It grows along the arc up to `riverInR` (16px); later cases
  get an S shape. Of the points Q that the fan's arc can reach, the one is taken where the smaller of the inflow's
  radius and the radius of the fan's lower turn is largest.
- **Fan arcs** flow left around the rivers and end at the angle that the inflow needs, in their lower turn. Their upper
  turn and vertical part are sized to fit the height. If nothing fits, the river moves closer to the code (position
  0.65, 0.8, 0.9).
- **End turn.** It starts only below the last inflow, with a radius as large as the room allows.
- **No outflows** for a `break` or `return` inside an `if` and the like (user decision: they crossed the arc of the
  `if`).
- **States** as with the arcs per case group: the state of the group, and the segments of the caret's group from
  `b.detail`.
- **Blocks inside a group** keep to the right of its river, so a river further left gives them room.
- **Match.** An arm whose values span several lines gets the same from its first value to the line of the `=>`. The
  river is at most a line left of the values, and the turns are at most a line. No blocks inside are expected. Arms on
  one line get a plain arc.

The code is `riverGeom`, `riverShape` and `drawRivers`, next to `drawFan`.
