# Exit points: prototype

Defaults = the plugin's rules (`exit-points.md`). Code: `b.braces` / `b.exitEntry` from `exitPoints` in `parse` (on
tokens: `bodies` records the braced bodies of functions, classes, loops and switches; no alternative syntax). What is
shown is computed with the matching keywords, see `matching-keywords.prototype.md`, also for the headless checks.

Settings, with rejected variants that can still be selected:

- `exitKeywords` (checkbox, default on): show the exit keywords.
- "Exit keywords: shown with the caret" (`exitTrigger`): main keyword or a brace / only the main keyword (rejected) /
  also modifiers, name and braces (rejected). A saved "only the main keyword" becomes the new default.
