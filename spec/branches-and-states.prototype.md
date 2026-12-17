# Branches and states: prototype

- The states are computed in `home` (states stop at the innermost function) and use the state `'unr'` for unreachable
  code.
- The caret areas are computed in `caretAreas()` and `holds()`.
- The rejected background on the conditions that decided another block is the checkbox "Highlight the matching
  conditions" (`highlightCond`, off by default).

## Ternaries (only in the prototype)

The prototype greys out a branch of a ternary `a ? b : c` if the caret is in the other branch. The branch with the
caret keeps its style. Ternaries get no arcs. With the caret in the condition or outside the ternary, nothing changes.
The plugin does not do this yet.

- `findTernaries()` finds the ternaries in PHP, JavaScript and Twig. Its comment lists what does not count as a
  ternary: the short ternary `a ?: b`, `??`, `?->`, nullable types such as `?int`, and TypeScript's `x?: T`.
- A chain `a ? b : c ? d : e` nests to the right, so with the caret in `d`, both `b` and `e` are greyed.
- As with blocks, the states stop at the function: with the caret in a function inside a branch, nothing is greyed.
- The setting is the checkbox "Ternary a ? b : c (no arcs): grey out the branch without the caret" (`ternaryGrey`, on
  by default).
- The samples "Ternaries", "Twig: ternaries" and "JavaScript: ternaries" show it.
