# Branches, states, greying, inference, caret areas: history

## Curves

- 2026-11-30: all branches of a block start at the same x. Before, the arc of a tag further right was shifted right.

## States and greyed text

- Arcs inside excluded branches were red like the excluded branch itself (from Twig Arcs' inference commit `3b15fcc`,
  never a user decision). Grey since 2026-12-12; low opacity was tried as well.
- A text style of its own for unreachable code was considered 2026-12-13 and dropped: "Unused symbol" is also what the
  debugger uses (`DfaAssistBase`, PHP debugger setting "Gray out blocks of code that are predicted to be
  unreachable").
- Until 2026-12-14 the greyed text was on layer `ADDITIONAL_SYNTAX`, so e.g. `$this->log(...)` in an excluded branch
  stayed black.
- 2026-12-12: states stop at function level; before, the enclosing function, class etc. were active too. 2026-12-13:
  exception for the class of a method.
- 2026-12-12: with the caret in a `catch`, the other catches are excluded; before, they stayed blue.
- The user only specified that a catch makes the try green; finally follows the same logic.
- Until 2026-12-17, the try and the finally were also active with the caret after the block, if the code must have
  passed the block on its way to the caret (and the try after a try / catch without finally, an accepted
  simplification). Dropped by the user: it told the reader little. The same day the user defined the meaning of green
  for non-conditional blocks: the caret is inside, which shows where the caret's control flow hierarchy ends. A
  variant that was postponed and then rejected: non-conditional parts always blue.

## Condition inference

- Ported from Twig Arcs.
- Until 2026-12-14 the conditions that decided another block had a pale yellow background (`MATCHED_CONDITION`,
  "Condition that decided another block"). Removed with its color key and the `colorSchemes/*.xml` that only held its
  default.
