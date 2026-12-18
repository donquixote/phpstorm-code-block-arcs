# Branches and states: prototype

- The states are computed in `home` (states stop at the innermost function) and use the state `'unr'` for unreachable
  code.
- `condStates` holds the states of the conditions of an `if`, as in the plugin. With the caret in a condition, the
  block gets its states before the `stateBranch()` check in the main loop.
- `stateBranch()` finds the branch that holds the caret. For all blocks other than an `if`, the areas are computed in
  `caretAreas()` and `holds()`.
- The rejected background on the conditions that decided another block is the checkbox "Highlight the matching
  conditions" (`highlightCond`, off by default).

## Ternaries

The rules are in "Ternaries" in `branches-and-states.md`. The prototype has no syntax tree, so `findTernaries()` finds
the ternaries in the tokens of PHP, JavaScript and Twig. Its comment lists what does not count as a ternary, such as
`??`, `?->`, nullable types like `?int` and TypeScript's `x?: T`.

The setting is the checkbox "Ternary a ? b : c (no arcs): grey out the branch without the caret" (`ternaryGrey`, on by
default). The samples "Ternaries", "Twig: ternaries" and "JavaScript: ternaries" show it.
