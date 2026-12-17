# Matching keywords: history

Variants that can still be selected in the prototype are in `matching-keywords.prototype.md`.

- The feature was first planned as "not needed, because of the brace matching". The user then asked for it.
- 2026-12-15: Before, the whole tags triggered the highlighting, which was a misunderstanding when it was built. In a
  `switch`, almost every click highlighted every `case` and `break`. For the `break`, see `exit-points.history.md`.
- 2026-12-15: The text style was "Matched brace" before (light theme `#93d9d9`, dark theme bold). It is fine for a
  single `}`, but too strong for whole keywords. The user found "Identifier under caret" "clearly better". The options
  for "Matched brace" were removed from the prototype.
- 2026-12-15: Whether PHP and JavaScript need the highlighting at all was reconsidered. It was kept, because it is
  useful with the new style and triggers.
