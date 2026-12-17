# Exit points: prototype

The defaults are the plugin's rules, see `exit-points.md`. The exit points are found by `exitPoints` in `parse`, which
works on tokens: `bodies` records the braced bodies of functions, classes, loops and switches. The prototype knows no
alternative syntax. The results are `b.braces` and `b.exitEntry`. What is shown is computed together with the matching
keywords, see `matching-keywords.prototype.md`, which also applies to the headless checks.

Settings, including rejected variants that can still be selected:

- "Show the exit keywords" (`exitKeywords`, a checkbox, on by default).
- "Exit keywords: shown with the caret" (`exitTrigger`): on the main keyword or a brace (default), only on the main
  keyword (rejected), or also on the modifiers, the name and the braces (rejected). A saved "only the main keyword"
  becomes the new default.
