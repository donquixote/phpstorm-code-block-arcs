# Matching keywords and exit points: history

Rejected variants that can still be selected in the prototype are in `matching-keywords.prototype.md`.

## Matching keywords

- First planned as "not needed because of brace matching"; the user then asked for it.
- Before 2026-12-15 the whole tag areas triggered (a misunderstanding when it was built): in a switch almost every
  click lit up every `case` and `break`. The groups' terminators were part of the switch's `highlights`; now they are
  exits.
- Color: "Matched brace" until 2026-12-15 (Light `#93d9d9`, Dark bold), fine for a single `}` but too strong for whole
  keywords. The user found "Identifier under caret" "clearly better"; the "Matched brace" options were removed from
  the prototype.
- 2026-12-15: whether PHP / JS need the highlight at all was reconsidered; kept, since with the new color and triggers
  it is useful.

## Exit points

- User request 2026-12-14, released in 0.3.0. There the triggers were the keyword, modifiers, name and braces;
  "only the main keyword" was tried 2026-12-14; main keyword or brace since 2026-12-15.
- 2026-12-14, added by the user one after the other: exits that leave or continue an outer loop, `return` / `throw` at
  any depth in a loop, switch like a loop.
