# Matching keywords and exit points

Features 3 and 6 (features 1, 2, 4, 5: `branches-and-states.md`). All rules are user decisions.

## Matching keywords (feature 3)

With the caret on a *trigger* token (inside it or right next to it, as the IDE's "Identifier under caret"), what the
block's rule shows gets `MATCHED_TAG`. Only tokens trigger, never the line-based caret areas of feature 5 (indentation
before a tag, the rest of the end tag's line, conditions / parameters / case values): those only decide which block /
branch the caret is in (states, greying).

Why at all, although the IDE matches braces: the IDE only pairs one brace, in Drupal style the `{` is at the end of a
long line, and finding the `elseif` / `else` of an `if` takes thought. Why braces trigger: at the end of a block the `}`
shows the exits without scrolling up to its start, and the native brace pair alone is less useful with the block
already green.

Rules per construct:

- **if / elseif / else, try / catch / finally, classes, Twig** (default, `ArcsBlock.matches` null): any of the
  block's `highlights` shows all of them: keywords, braces / colons, end keyword, not the conditions; Twig: the whole
  tags; with `headArcs` also the `(` `)` of a head over several lines.
- **Functions, loops**: the main keyword (`function`, `for`, `foreach`, `while`, `do`; JS: a method's name, it has no
  keyword, an arrow function's `=>`, not `async`) or a brace / the end keyword (`endforeach;`) shows the keyword, the
  braces and the exit keywords (feature 6). Not triggers: the modifiers, a PHP function's name, the parameters /
  condition, do-while's `while`, an exit keyword.
- **Switch**: `switch` or a brace shows `switch`, the braces, every `case` / `default` and the switch's exits. A
  `case` / `default` shows itself and the exits reachable from it: up to the next group's first case (falling
  through the later cases of its group) or the switch's end. An exit keyword (the groups' `break;` etc.): nothing.
- **Match**: `match` or a brace shows `match`, the braces and every `=>`; a `=>`: nothing.

When two triggers qualify (`}}`): the one the caret is inside, then the one before the caret (as the IDE's brace
matching), then the one after it; among those the shortest.

**Color**: `MATCHED_TAG` falls back to `IDENTIFIER_UNDER_CARET_ATTRIBUTES` (Light `#edebfc`, Dark `#373b39`), the IDE's
own usage / exit point highlighting, the same kind of feature. Rejected: "Matched brace", too strong for whole
keywords. **Layer**: the IDE's brace matching (layer 6001, `BraceHighlightingHandler.LAYER`) is painted over ours
(`LAYER` = SELECTION − 1).

Engine: `ArcsBlock.Match` (triggers, `withHighlights`, shows; `withMatches`, `withExits(extra, exits)`,
`caseMatches` shared by PHP and JS), `Block.matches` (`Rule`), `matchedAt`, `Result.matched`. Tests:
`CodeBlockArcsExitsTest`, `testMatchingKeywordsTrigger` / `testMatchingKeywordsAdjacentBraces`.

## Exit points (feature 6)

Only the exit *keywords* are shown, not their values. Nothing with the caret on an exit keyword itself: there the IDE's
own `PhpHighlightExitPointsHandler` (starts only on `return` / `throw` / `yield` / `yield from`) highlights whole
statements.

- **Function**: PHP `return`, `throw`, `yield` (+ the `from` of `yield from`), `exit`, `die`; JS `return`, `throw`,
  `yield` (+ the `*` of `yield*`, via `JSFunctionExitPoint`). Not those of nested functions / closures / classes.
- **Loop**:
  - the `break` / `continue` that leave / continue it (PHP: `break n` counts loops and switches, as PHP does; JS:
    `getStatementToBreak()` / `getStatementToContinue()`, so labels work). A plain `break;` in a child loop doesn't
    count, a `break 2;` / labeled break there does;
  - those that leave or continue a loop around it (`break 2;` / `continue 2;` in the loop itself: they leave it too);
  - every `return` / `throw` (PHP also `exit` / `die`; not `yield`) inside it at any depth.
- **Switch**: the same as a loop (a JS `continue` inside continues the loop around, so it counts; PHP counts the switch
  as a level for `continue` too).
- **Match**: none.

Adapters: `PhpBlocks.exitKeywords` / `breakingExits` (loops and switch), `JsBlocks.functionExits` / `breakingExits` /
`methodName`.
