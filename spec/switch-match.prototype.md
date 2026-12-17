# Switch and match: prototype

The prototype's settings, including rejected variants that can still be selected, for the topics of `switch-match.md`
(the plugin's rules are there; removed variants: `switch-match.history.md`). Section "Switch / match" of the settings,
sample "Switch and match". Code: `b.fan` (states, in `render`), `drawFan` in `drawCurves`.

Setting "Arcs" (`switchArcs`):

- `one arc per case / arm, from switch / match` (default, as the plugin): the fan, below.
- `one arc per case group / arm` (the plugin's other drawing): its sub-settings are in `curve-shapes.prototype.md`.
- `one arc per case / arm, flowing into rivers` (rejected): see "Rivers".

## The fan

One arc from the keyword's line to every case line (two labels on one line share one) or to every arm's first value.

- **"One arc per case: shape"** (`switchShape`): `overlapping arcs (shared trunk)` (default; every arc its own shape with
  the same nesting limit, drawn over each other: red / grey, then blue, then green on top, so a shared part is green if
  one of its arcs is, else blue if one is) or `nested arcs` (rejected: all start at one point, last case outermost;
  squeezed when room is short).
- **"One arc per case: outer arc"** (`switchOuter`): the thin line to `}` as the fan's outermost arc (default), or none.
- **Neutral and conditional parts**: only each arc's last turn (into its case; a half circle: its lower quarter) is
  conditional, in the case's state. The start, top turn and vertical part are neutral like try / finally
  (non-conditional style, the switch's state), stroked as one path so overlaps don't add up, the outer arc too.
- **"One arc per case: the turn into the case"** (`switchTurn`): `dots (as conditional arcs)`, or a solid line that
  starts like the neutral part (its width, opacity and the switch's color) and grows towards the case: `line growing
  thicker`, `… stronger` or `… thicker and stronger` (default; to the dots' width / full opacity / the case's color,
  mixed along the way; `growLine`). It makes them look unlike if / else arcs, which may be fine: the cases don't wrap
  the conditional code. A match arm's S then continues as a solid line with the width and opacity the growing line ends
  with (`growEnds`).
- **Overlap at the trunk**: where the turn leaves the shared vertical line (which goes on for longer arcs), the two
  strokes overlap for a few px and their opacities would add up (40% + 40% looks like 64%); there the growing line only
  adds the opacity that is missing (`trunkX` in `growLine`).
- **States** from the inner block (groups = detected fall-through): other groups red. In the caret's group: on a label
  that case green, the rest red; in the content after case j: later cases red, cases up to j blue (green if j is the
  group's first).
- **Radius limit** (`radiusLimit`): applies to the fan; blocks inside a case group get the radius of the arc passing
  them.

### A head over several lines

`switch (` … `)` gets its own arc to the `)` line, always joined to the case arcs by a counter arc (user).

- The case arcs always start in the middle of the `{` line, where the counter arc ends. It starts at the `)` line, or
  where `) {` share a line, one full line above (above the `)`, user); less if the head's own arc would get under a line
  of height, at least half a line above.
- The head's own arc has the same radius in its upper and lower turn (user): its lower turn meets the counter arc
  tangentially wherever that is, so the joint may be diagonal (circles bending opposite ways: center distance = sum of
  the radii). The radius is the largest that the nesting limit and the height allow, by bisection; fallback: the
  horizontal joint.
- After the counter arc, the case arcs' lower turn ends at the switch's x as without a head (the connector covers the
  cases' indentation), so the lower turn may be bigger than the upper one (user). The upper turn keeps at least the
  counter arc's radius (at most half the height), then a horizontal piece leads on (`fromCounter`): with one line of
  height it would otherwise be squeezed to ~4px next to the counter arc's 9px, which looks like a corner.

### A match arm with values on several lines

Not with rivers (user). The arm's arc ends at its first value, then an inverse S leads down to the `=>` line, the head's
shape flipped vertically: a counter arc from the first value line, a diagonal tangential joint, and an arc bulging left
with one radius, ending right at the `=>` line's text, no horizontal piece (user). Its center is right of the counter
arc's, so the joint is on the drawn left half of its upper turn; centered at the arcs' common end x, left of the counter
arc, the joint is on the right half and the arcs don't meet. Code: `armS` in `drawFan`.

## Greying of cases

Setting "Greying out the cases of an excluded group" (`caseGrey`), for all drawings:

- `cases never greyed, only the code between them`: values and `=>` stay too; the result and its comma are greyed.
- `a case greyed when excluded (red), the code under it unless reached by falling through` (default): a label is greyed
  when its own state is excluded, also a group's first or only case. The code after case j is greyed only when cases
  0…j all are, so in the caret's group the code above the caret's case is greyed when the caret is on a later case's
  label. An excluded value line is greyed with its comma; `=>` stays black while any value or the result can be reached
  (user), so it is greyed with the result, only when the whole arm is excluded.

An excluded group's greyed content includes its `break;` / `return ...;` (`termEnd` on the next group's tag), likewise
an arm's comma. Match arms (user): the values are no code, only the result after `=>` is; a value line's greyed label
runs on to the next value line, the last one through `=>`.

## Rivers (rejected, kept for comparison)

User idea and design. Per switch case group (fall-through) a virtual arc from its first `case` to its unconditional
terminator (break / continue / return / throw / exit / die as a direct statement; the last group: its last statement),
shaped like any arc: top turn, vertical part at `riverPos` 0.5 of the room between the fan's vertical line and the case
keywords, bottom turn into the end line. The river = that arc from the first inflow on.

- **Inflows**: a 90° counter turn per case that starts on the case line and ends tangent to the virtual arc at a point Q
  (rotated with the arc where Q is in its top turn). Its radius follows from Q, (Q.y − case line) / (sin φ − cos φ), so
  it is small in the river's top turn (the first case right after `switch`: all parts below a line, user idea) and grows
  along the arc up to `riverInR` (16px; later cases: the S-curve). Of the Q the fan arc can reach, the one where
  min(inflow radius, fan's lower turn radius) is largest.
- **Fan arcs** flow left around the rivers and end at the angle the inflow needs (their lower turn), upper turn and
  vertical part sized to fit the height. If nothing fits: the river closer to the code (position 0.65, 0.8, 0.9).
- **End turn**: starts only below the last inflow, radius as large as the room allows.
- **No outflows** for break / return inside an if etc. (user decision: they crossed the if's arc).
- **States** like the per-group arcs (group state, segments of the caret's group from `b.detail`).
- **Blocks inside a group** keep right of its river (so a river further left gives them room).
- **Match**: an arm whose values span several lines gets the same from its first value to the `=>` line (river at most a
  line left of the values, turns of a line at most; no children expected); arms on one line: a plain arc.

Code: `riverGeom`, `riverShape`, `drawRivers` (next to `drawFan`).
