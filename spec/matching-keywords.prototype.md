# Matching keywords and exit points: prototype

Defaults = the plugin's rules (`matching-keywords.md`). Code: `rulesOf` / `matchedShows` in `render`
(`window.matchedShows` for headless checks), `b.braces` / `b.exitEntry` from `exitPoints` in `parse` (on tokens:
`bodies` records the braced bodies of functions, classes, loops and switches; no alternative syntax).

Settings, with rejected variants that can still be selected:

- "Matching keywords: shown with the" (`matchTrigger`): keyword or brace / anywhere on a tag's lines (rejected).
- "Matching keywords: color" (`matchColor`): "Identifier under caret" (values from PhpStorm 2026.1's Light / Dark
  schemes) / custom.
- `exitKeywords` (checkbox, default on): show the exit keywords.
- "Exit keywords: shown with the caret" (`exitTrigger`): main keyword or a brace / only the main keyword (rejected) /
  also modifiers, name and braces (rejected). A saved "only the main keyword" becomes the new default.
- "Switch / match: the caret on a case or =>" (`caseMatch`): the plugin's rules / any case, break or => shows every
  keyword (rejected; only with `matchTrigger` keyword or brace).

Checked headless with Playwright (`page.evaluate`: set `#src`, `caret`, `render()`, read `window.matchedShows`) against
the plugin tests' samples.
