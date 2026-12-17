# Curve shapes: history

Superseded and discarded ideas for the topics of `curve-shapes.md`. Rejected variants that can still be selected in the
prototype are in `curve-shapes.prototype.md`.

## Joints

- 2026-11-29: counter arcs. Before, the `if` arc ran on to the `else` line.
- 2026-12-13: the rule that all joints are tangential was written down (user).

## Parameter lists and conditions over several lines

- User idea, tried in the prototype first, in the plugin 2026-12-11. The setting was off by default at first; the user
  decided on.

## Attributes

- 2026-11-29. Bug fixed 2026-12-11: a method with attributes was green with the caret in a later method (the "after the
  block" rule of finally was applied to declarations).

## Parallel opening arcs

- 2026-11-29; until 2026-12-14 the only drawing of switch / match, now the non-default one (see `switch-match.md`).
- The closing turn's radius was capped at one line until 2026-12-14; the user found it "limited for no reason". A first
  try with a larger radius made an opening (`'pending'` in the sample) hit the closing turn at an angle, hence the
  rule "half the room below the last opening".
- Every case label / condition triggered the matching highlight until 2026-12-15 (see `matching-keywords.md`).
- Prototype: side rivers had a fixed cap of 1/2 line for the turn's radius (setting `caseJoinR`, removed); replaced by
  `sideLimit`.
