# Curve shapes: history

Variants that can still be selected in the prototype are in `curve-shapes.prototype.md`.

## Joints

- 2026-11-29: Counter arcs were introduced. Before, the arc of the `if` ran on to the line with the `else`.
- 2026-12-13: The rule that all joints are tangential was written down (user).

## Parameter lists and conditions over several lines

- The user's idea was tried in the prototype first and came into the plugin on 2026-12-11. The setting was off by
  default at first. The user decided to turn it on.
- 2026-12-18: The head's arc of an `if` or `elseif` has the state of its condition. Before, both arcs had the state of
  the branch, so the condition of an excluded branch was red even though it was evaluated.

## Attributes

- 2026-11-29: Attributes got their own arc.
- 2026-12-11: A bug was fixed. A method with attributes was green with the caret in a later method, because the rule
  "active after the block" of `finally` was applied to declarations too.

## Parallel opening arcs

- 2026-11-29: This was the only drawing of `switch` and `match` until 2026-12-14. Now it is the drawing that is not the
  default, see `switch-match.md`.
- 2026-12-14: The radius of the final turn was limited to one line before. The user found this "limited for no
  reason". A first try with a larger radius made one opening meet the final turn at an angle, hence the rule "half the
  distance between the last opening and the end".
- Until 2026-12-15, every case label and match value triggered the matching keywords, see
  `matching-keywords.history.md`.
- In the prototype, the "side rivers" had a fixed limit of half a line for the radius of the turn (setting
  `caseJoinR`). It was removed and replaced by `sideLimit`.
