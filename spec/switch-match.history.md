# Switch and match: history

Rejected variants that can still be selected in the prototype (rivers, nested arcs, dots for the turn, ...) are in
`switch-match.prototype.md`.

- 2026-11-29: outer + inner block (user design) and one arc per case group / arm.
- 2026-12-13: the fan, in the prototype (user idea). 2026-12-14: ported and made the default; the old drawing stayed as
  a setting. Tried in the IDE 2026-12-15: fine.
- Tried first and removed: one vertical trunk with branch-offs (all turns got the tiny radius of the first case).
- Dots for the turn into the case: the transition from the thin line looked awkward, hence the growing line.
- Multi-line head: first a heart where `) {` share a line, then always the counter arc (user, 2026-12-13).
- Two geometry fixes came with the port: `outlineMulti` without the one-line cap (see `curve-shapes.history.md`), and
  the `outlineXY` guard for ends further apart than the height (the turns share the height, a horizontal piece covers
  the rest).
- Greying, until 2026-12-14: an excluded group's content was greyed from its tag on, so its first case stayed black but
  its further cases were greyed; its `break;` / `return ...;` stayed black, since it is part of the next group's tag;
  `=>` was greyed in arms with values on several lines but not in one-line arms.
- Rivers, earlier tries (2026-12-13): the river 8px left of the case keywords with 14px turns (too close to the code;
  children squeezed); arcs ending horizontal on the case line with an S-curve inflow, the river at a fixed x (the first
  case's arc had too big an upper radius and didn't connect, and its little room forced the river close to the code);
  a 45° crossing of the case line with and without a straight part (looked bad / like jitter).
