# Branches and states: prototype

- The states are computed in `home` (states stop at the innermost function) and use the state `'unr'` for unreachable
  code.
- The caret areas are computed in `caretAreas()` and `holds()`.
- The rejected background on the conditions that decided another block is the checkbox "Highlight the matching
  conditions" (`highlightCond`, off by default).
