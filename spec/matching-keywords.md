# Matching keywords and exit points

Features 3 and 6 (features 1, 2, 4, 5: branches-and-states.md).

3. **Matching keywords** (rules: user decisions 2026-12-15, in the plugin and the prototype): with the caret on a
   *trigger* token (inside it or right next to it, as the IDE's "Identifier under caret"), what the block's rule shows
   gets `MATCHED_TAG` (falls back to `IDENTIFIER_UNDER_CARET_ATTRIBUTES`, see (b)). Only tokens trigger, never the
   line-based caret areas of feature 5 (indentation before a tag, the rest of the end tag's line, conditions /
   parameters / case values): those only decide which block / branch the caret is in (states, greying). (Before
   2026-12-15 the whole tag areas triggered: a misunderstanding when it was built; in a switch almost every click lit
   up every `case` and `break`.) Rules per construct:
   - **if / elseif / else, try / catch / finally, classes, Twig** (default, `ArcsBlock.matches` null): any of the
     block's `highlights` (keywords, braces / colons, end keyword; Twig: the whole tags; with `headArcs` also the `(`
     `)` of a head over several lines) shows all of them.
   - **Functions, loops** (feature 6): the main keyword (`function`, `for`, `foreach`, `while`, `do`; JS: a method's
     name, it has no keyword, an arrow function's `=>`, not `async`) or a brace / the end keyword (`endforeach;`)
     shows the keyword, the braces and the exit keywords. Not the modifiers, a PHP function's name, the parameters /
     condition, do-while's `while`, an exit keyword.
   - **Switch**: `switch` or a brace shows `switch`, the braces, every `case` / `default` and the switch's exits. A
     `case` / `default` shows itself and the exits reachable from it: up to the next group's first case (falling
     through the later cases of its group) or the switch's end. An exit keyword (the groups' `break;` etc.): nothing.
     The terminators are no longer in the switch's `highlights` (they are exits).
   - **Match**: `match` or a brace shows `match`, the braces and every `=>`; a `=>`: nothing (user decision).
   When two triggers qualify (`}}`): the one the caret is inside, then the one before the caret (as the IDE's brace
   matching), then the one after it; among those the shortest. The IDE's brace matching (layer 6001,
   `BraceHighlightingHandler.LAYER`) is painted over ours (`LAYER` = SELECTION − 1; user 2026-12-15): why braces
   trigger at all (user): at the end of a block the `}` shows the exits without scrolling up to its start, and the
   native brace pair alone is less useful with the block already green.
   Engine: `ArcsBlock.Match` (triggers, `withHighlights`, shows; `withMatches`, `withExits(extra, exits)`,
   `caseMatches` shared by PHP and JS), `Block.matches` (`Rule`), `matchedAt`, `Result.matched`. Tests:
   `CodeBlockArcsExitsTest`, `testMatchingKeywordsTrigger` / `testMatchingKeywordsAdjacentBraces`.
   Prototype (defaults = the plugin's): `rulesOf` / `matchedShows` in `render` (`window.matchedShows` for headless
   checks), `b.braces` / `b.exitEntry` from `exitPoints`. Settings with the variants tried: "Matching keywords: shown
   with the" (`matchTrigger`: keyword or brace / anywhere on a tag's lines, the old behaviour), "Exit keywords: shown
   with the caret" (`exitTrigger`: main keyword or a brace / only the main keyword, tried 2026-12-14 / also modifiers,
   name and braces; a saved "only the main keyword" becomes the new default), "Switch / match: the caret on a case or
   =>" (`caseMatch`: the rules above / any case, break or => shows every keyword; only with `matchTrigger` keyword or
   brace). Checked headless with Playwright (`page.evaluate`: set `#src`, `caret`, `render()`, read
   `window.matchedShows`) against the plugin tests' samples.
   (b) **Color**: "Matched brace" is fine for a
   single `}` but too strong for whole keywords (Light `#93d9d9`, Dark bold); inherit from
   `IDENTIFIER_UNDER_CARET_ATTRIBUTES` instead (Light `#edebfc`, Dark `#373b39`: the IDE's own usage / exit point
   highlighting, the same kind of feature). Done in the plugin and the prototype (user: "clearly better"; the
   "Matched brace" options were dropped from the prototype). Prototype setting "Matching keywords: color" (`matchColor`:
   "Identifier under caret", values from PhpStorm 2026.1's Light / Dark schemes, or custom). (c) PHP / JS keep the
   highlight (user decision 2026-12-15: with the new color and trigger it is useful; without it, the caret on `if`
   shows nothing, so finding the `elseif` / `else` of that `if` takes thought).
   PHP: keywords + braces / colons + end keyword (`if { } elseif { } else { }`), not the conditions. The user asked
   for this: the IDE's brace matching only pairs one brace, and in Drupal style the `{` is at the end of a long line.

6. **Exit points** (user request 2026-12-14, in the plugin and the prototype; triggers: see feature 3): a function's
   exit *keywords*: PHP `return`, `throw`, `yield` (+ the `from` of `yield from`), `exit`, `die`; JS `return`,
   `throw`, `yield` (+ the `*` of `yield*`, via `JSFunctionExitPoint`). Not those of nested functions / closures /
   classes. Loops the same with the `break` / `continue` that leave / continue them (PHP: `break n` counts loops and
   switches, as PHP does; JS: `getStatementToBreak()` / `getStatementToContinue()`, so labels work; so a plain
   `break;` in a child loop doesn't count, a `break 2;` / labeled break there does), also those that leave or
   continue a loop around it (`break 2;` / `continue 2;` in the loop itself: they leave it too; user 2026-12-14;
   the target contains the loop), and every `return` / `throw`
   (PHP also `exit` / `die`; not `yield`) inside them at any depth (user 2026-12-14: they leave the loop too).
   **Switch** the same as a loop (user 2026-12-14; a JS `continue` inside continues the loop around, so it counts;
   PHP counts the switch as a level for `continue` too). Not match. Nothing from the caret on an exit keyword: there
   the IDE's own `PhpHighlightExitPointsHandler` (`highlightUsagesHandlerFactory`, starts only on `return` / `throw` /
   `yield` / `yield from`) highlights whole statements incl. values; ours shows keywords only.
   Adapters: `PhpBlocks.exitKeywords` / `breakingExits` (loops and switch), `JsBlocks.functionExits` /
   `breakingExits` / `methodName`. Prototype: `exitPoints` in `parse` (on tokens: `bodies` records the braced bodies
   of functions, classes, loops and switches; no alternative syntax), checkbox `exitKeywords` (default on) under
   "Text". Tried in the IDE 2026-12-15 (with the old triggers).
