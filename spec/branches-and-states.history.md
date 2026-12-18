# Branches and states: history

## Arcs

- 2026-12-18: A block on one line gets no arc, but greying, matching keywords, exit points and inference work as for
  any other block. Before, the adapters dropped such blocks, so none of that worked on one line. In Twig this was
  noticed first, because the IDE does not match Twig tags itself. An intermediate version reported such blocks only for
  the matching keywords (`ArcsStructure.matchOnly`). The user rejected it: the IDE's brace matching does not depend on
  lines, and only the arcs, which are decorations per line, should be left out.
- Before 2026-12-18, the engine could draw a small half circle for a block on one line. No adapter reported such
  blocks, so it was never visible.
- 2026-11-30: All branches of a block start at the same horizontal position. Before, the arc of a tag that was indented
  further was moved to the right.

## States and greyed text

- 2026-12-18: The conditions of an `if` / `elseif` have states of their own. The conditions that are not evaluated
  are greyed out, and the caret in a condition excludes the branches before it. Before, the caret on a condition gave
  the block no states, and only the content of the excluded branches was greyed. This was the idea "Evaluated
  conditions in `if` / `elseif`" in `future-work.md`.
- 2026-12-18: The rule that the states need the caret in the content of a branch applies only to `if` / `elseif` /
  `else`. For a short time it applied to all blocks, so the caret on the head of a function or loop left it blue. The
  user: the arc of a function, loop or class stands for the whole construct, not for a branch, so the caret anywhere
  on it makes it green. The larger areas came back for these blocks.
- 2026-12-18: The states need the caret in the content of a branch. Before, the caret areas were larger: the caret on
  a tag, its condition, the indentation before it and the rest of the end tag's line counted as in the branch that the
  tag starts (or ends). Comment lines directly above a tag belonged to the branch below, and a function started at its
  first modifier. So the caret on `{% if compact %}` greyed out the `else` branch. The user: the greying should only
  happen with the caret in the code of the branch, not on its condition. The old areas still apply to the case groups
  of a `switch` and the arms of a `match`.
- 2026-12-12: Arcs inside an excluded branch are grey. Before, they were red like the excluded branch. That came from
  the inference commit `3b15fcc` in Twig Arcs and was never a user decision. A lower opacity was tried as well.
- 2026-12-13: A text style of its own for unreachable code was considered and dropped. "Unused symbol" is the style
  that the debugger uses for code it predicts to be unreachable (`DfaAssistBase`, and in the PHP debugger the setting
  "Gray out blocks of code that are predicted to be unreachable").
- 2026-12-14: The greyed text moved one level above `ADDITIONAL_SYNTAX`. On that level itself, code such as
  `$this->log(...)` in an excluded branch stayed black.
- 2026-12-12: States stop at the innermost function. Before, the enclosing function, class and so on were active too.
  2026-12-13: The class of a method became the exception.
- 2026-12-12: With the caret in a `catch`, the other catches are excluded. Before, they stayed blue.
- The user only specified that a `catch` makes the `try` green. The rule for `finally` follows the same logic.
- 2026-12-17: `try` and `finally` were also active with the caret after the block, if the code must have passed the
  block on its way to the caret. After a `try` / `catch` without `finally`, the `try` was active too, as an accepted
  simplification. The user dropped this, because it told the reader little. On the same day, the user defined the
  meaning of green for non-conditional blocks: the caret is inside, so the green arcs show where the control flow
  hierarchy of the caret ends. The variant that non-conditional parts are always blue was considered and rejected.

## Condition inference

- The inference was ported from Twig Arcs.
- 2026-12-14: The conditions that decided another block lost their pale yellow background (color key
  `MATCHED_CONDITION`, "Condition that decided another block"). The color key and the `colorSchemes/*.xml` files,
  which only held its default, were removed with it.
