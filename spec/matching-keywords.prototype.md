# Matching keywords: prototype

Defaults = the plugin's rules (`matching-keywords.md`). Code: `rulesOf` / `matchedShows` in `render`
(`window.matchedShows` for headless checks). Exit points: `exit-points.prototype.md`.

Settings, with rejected variants that can still be selected:

- "Matching keywords: shown with the" (`matchTrigger`): keyword or brace / anywhere on a tag's lines (rejected).
- "Matching keywords: color" (`matchColor`): "Identifier under caret" (values from PhpStorm 2026.1's Light / Dark
  schemes) / custom.
- "Switch / match: the caret on a case or =>" (`caseMatch`): the plugin's rules / any case, break or => shows every
  keyword (rejected; only with `matchTrigger` keyword or brace).

Checked headless with Playwright (`page.evaluate`: set `#src`, `caret`, `render()`, read `window.matchedShows`) against
the plugin tests' samples.
