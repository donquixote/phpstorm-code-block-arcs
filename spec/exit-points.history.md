# Exit points: history

- User request 2026-12-14, released in 0.3.0. There the triggers were the keyword, modifiers, name and braces;
  "only the main keyword" was tried 2026-12-14; main keyword or brace since 2026-12-15.
- 2026-12-14, added by the user one after the other: exits that leave or continue an outer loop, `return` / `throw` at
  any depth in a loop, switch like a loop.
- Before 2026-12-15, the statements that end a switch's case groups (`break;` etc.) were part of the switch's matching
  keywords (`highlights`). Now they are exit points.
