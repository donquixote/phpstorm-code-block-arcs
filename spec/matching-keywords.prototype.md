# Matching keywords: prototype

The defaults are the plugin's rules, see `matching-keywords.md`. The code is `rulesOf` and `matchedShows` in `render`.
`window.matchedShows` exposes the result for headless checks. For the exit points, see `exit-points.prototype.md`.

Settings, including rejected variants that can still be selected:

- "Matching keywords: shown with the caret on" (`matchTrigger`): the keyword or brace (default), or anywhere on the
  lines of a tag (rejected).
- "Matching keywords: color" (`matchColor`): "Identifier under caret", with the values of the light and dark schemes of
  PhpStorm 2026.1, or a custom color.
- "Switch / match: the caret on a case or =>" (`caseMatch`): the plugin's rules (default), or any `case`, `break` or
  `=>` shows every keyword (rejected; only together with the trigger "keyword or brace").

The rules were checked headless with Playwright against the samples of the plugin's tests: `page.evaluate` sets `#src`
and `caret`, calls `render()` and reads `window.matchedShows`.
