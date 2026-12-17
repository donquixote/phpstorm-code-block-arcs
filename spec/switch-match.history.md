# Switch and match: history

Variants that can still be selected in the prototype, such as the rivers, the nested arcs and the dots for the turn,
are in `switch-match.prototype.md`.

- 2026-11-29: The outer and inner block (user design), drawn with one arc per case group or arm.
- 2026-12-13: The drawing with one arc per case, in the prototype (user idea). 2026-12-14: It was ported and made the
  default, and the older drawing stayed as a setting. 2026-12-15: The user tried it in the IDE and found it fine.
- A single vertical line with a branch to each case was tried first and removed. All turns got the tiny radius of the
  first case.
- Dots for the turn into the case were tried. The change from the thin line to the dots looked awkward, hence the line
  that grows thicker.
- 2026-12-13: A head over several lines first had a "heart" where `)` and `{` share a line. Then the user decided on
  the counter arc in all cases.
- Two fixes of the geometry came with the port. `outlineMulti()` lost the limit of one line for the radius, see
  `curve-shapes.history.md`. `outlineXY()` got a guard for ends that are further apart than the height: the two turns
  share the height, and a horizontal piece covers the rest.
- 2026-12-14: The greying changed. Before, the content of an excluded case group was greyed from its tag on. So its
  first case stayed black but its further cases were greyed. Its `break;` or `return ...;` stayed black, because it is
  part of the next group's tag. The `=>` was greyed in arms with values on several lines, but not in arms on one line.
- 2026-12-13: Earlier versions of the rivers:
  - The river 8px left of the case keywords, with turns of 14px. It was too close to the code, and the blocks inside
    the cases were squeezed.
  - Arcs that end horizontally on the case line and flow in with an S shape, with the river at a fixed position. The
    upper turn of the first case's arc was too big and did not connect. The little room also forced the river close to
    the code.
  - A crossing of the case line at 45°, with and without a straight part. It looked bad, or like jitter.
