# Branches, states, greying, inference, caret areas

Features 1, 2, 4 and 5 (features 3 and 6: matching-keywords.md).

The same visualization as Twig Arcs, for other languages, starting with PHP:

1. **Curves**: every block gets dotted curves left of its tags (the lines where branches start/end), **one curve per
   branch**, so if/elseif/else looks like an inverted "3". A branch curve is a half circle if it fits between the tag
   and the left limit, otherwise a vertical line at the limit with a quarter circle at each end. Available space =
   indentation + gutter up to its LEFT free painters area; nested curves stay `NEST_STEP` right of the curve of the
   parent *branch* they are in, and their radius is at most that curve's (see "Radius limited by the parent" in line-styles.md). All
   branches of a block start at the same x (user decision 2026-11-30): the leftmost
   of the block's tag / end / opening lines; a tag further right (e.g. one `case` indented more) gets a longer
   horizontal connector instead of an arc shifted right. Round dots: `DOT` 1.5px + `DOT_GAP` 2.5px; caret's
   branch `DOT_ACTIVE` 2.5px + `DOT_GAP_ACTIVE` 1.5px. Colors: `DEFAULT` blue = blocks without the caret,
   `ACTIVE` green = caret's branch, `OPPOSITE` red = excluded branches.
   **States stop at function level** (user decision 2026-12-12): only the blocks up
   to the innermost function / method / closure / class around the caret get states (engine: `aroundFunction`;
   prototype: `home` in its state code); blocks around it (the enclosing function or class, an `if` around a closure) behave as if the caret
   were outside them: no green branch, nothing red or greyed, no inference facts. So only the current function is
   green, not the function or class it is in. **Except the class of a method** (user decision 2026-12-13): with the
   caret in a method, its class is active too (its direct parent; nothing around that class, and not with the caret
   in a closure inside the method).

2. **Greyed text**: content of excluded branches gets `EXCLUDED_TEXT` (falls back to `NOT_USED_ELEMENT_ATTRIBUTES`).
   Blocks inside an excluded branch are unreachable: their arcs are grey (the greyed text's color), not red (user
   decision 2026-12-12; red means "the alternative to what runs here", and a nested block is no alternative, just
   unreachable; low opacity was tried as well). Engine: state `UNREACHABLE` (prototype: `'unr'`), color key
   `UNREACHABLE` "Blocks inside excluded branches (unreachable)" (user decision: an own key), default the greys of
   "Unused symbol" (`#808080` / `#6f737a`; a color key can't inherit from a text style). The greyed text keeps
   `EXCLUDED_TEXT` → "Unused symbol": that is also what the debugger uses for code it predicts to be unreachable
   (`DfaAssistBase`, PHP debugger setting "Gray out blocks of code that are predicted to be unreachable"), so no
   new text style (user question 2026-12-13). Before: all red (Twig Arcs' inference commit `3b15fcc`, never a user
   decision).
   The greyed text is on layer `ADDITIONAL_SYNTAX + 1` (fixed 2026-12-14): on `ADDITIONAL_SYNTAX` itself, the IDE's
   semantic highlighting (PHP's `$this`, method / function calls, parameters) sometimes won, so e.g.
   `$this->log(...)` in an excluded branch stayed black. Below warnings / errors, so those still show.
   **try/catch/finally** (user decisions): caret in `try`: catches blue (default). Caret in a
   `catch`: that catch *and the try* are green, other catches **red** (excluded, content greyed; user decision
   2026-12-12; `ArcsBlock.alternatives` marks the catches). Caret in `finally`: the try green too (the user
   only specified catch; finally follows the same logic, "the try certainly ran"). **`finally` is green whenever the
   try is known to run**: caret in try / any catch / finally, or caret *after* the block when `certainlyReached`
   holds for it (its own branch is the caret's, or all enclosing blocks up to that one are certainly taken ifs; so a
   try inside a loop or an undecided if before the caret stays blue; caret before the try: blue, an early return could
   skip it). After the block the try turns green as well (user decision; also after a try/catch without finally),
   via `alwaysRuns` = [try, …, finally]. The user allowed this simplification of "finally is active if the parent
   branch is active and the try will be reached".
   Generic: `ArcsBlock.alsoActive` (per branch, another branch shown active too), `ArcsBlock.alwaysRuns` (per branch,
   runs whenever the block is reached). `certainlyReached` only counts the
   caret's own branch, not an also-active one (an exception may have left the try early).

4. **Condition inference** (ported from Twig Arcs, for every language): the caret's branch in a CONDITIONAL block
   gives facts (earlier conditions false, own condition true). Other CONDITIONAL blocks with the same condition key
   are decided branch by branch: known true → `INFERRED` ("taken if reached": dots alternate between `INFERRED`
   color/`DOT_ACTIVE` and `DEFAULT` color/`DOT`), rest and known-false → excluded; unknown → stop. It becomes `ACTIVE`
   (*certainly taken*) when every enclosing block up to the first one containing the caret is a CONDITIONAL whose
   branch around it is certainly taken, and that caret block's branch around it is the caret's branch. Facts only
   apply between blocks with the same `scope` (nearest enclosing LOOP or SCOPE block) and not across an
   `ArcsAssignment` of a variable of the condition. Blocks with `fallsThrough` (switch, try) neither give nor take
   facts. The condition texts are not highlighted (user decision 2026-12-14: the pale yellow background of
   `MATCHED_CONDITION`, "Condition that decided another block", was distracting and looked like an error; removed
   with its color key and the `colorSchemes/*.xml` that only held its default; the prototype keeps it as the
   checkbox "Highlight the matching conditions", now off by default).

5. **Caret-sensitive areas** (user rules; they decide which block / branch the caret is in, **not** when the matching
   keywords show: see feature 3 in matching-keywords.md): a tag preceded only by indentation counts from the start of its line
   (caret in the indentation before `if`, `} else {`, `case`, `}`, `public static function`, `final class`: on that
   tag / in that branch / in the block; for declarations the tag starts at the first modifier on the keyword's line,
   `PhpBlocks.declarationStart`, so `public` etc. count; anything else before it on the line, e.g. an attribute
   `#[Pure] public function` or `$f = static function`, is not part of the tag, so the caret there is not on the
   declaration (user decision); attributes / doc comments on lines above don't count either); the
   end tag counts to the end of its line (caret after the final `}` or after a group's `break;` on that line: still
   inside). Where the previous part ends on one line and the next starts on another (`}` / `else`, `break;` /
   `case`, `,` / next arm), the next branch starts at its keyword line, so the caret after the `}` or `break;` is in
   the part that ends there. Lines in between belong to **no** part (user: a blank line after a case's `break;` is
   not part of the case): the caret there is not inside the block, like after its final `}` (no states, no matching
   highlight there anyway; the enclosing switch stays active). **Except comment lines directly above a keyword line** (no blank
   line between; user decision): they belong to the part below (`else` branch, case group, arm), and comment lines
   directly above a block's first line (`if`, a function's doc comment, ...) belong to the block. Engine:
   `Block` `caretRange` / `bounds` / `gaps`, `holds()`, `branchAt()` uses `bounds`, `leadLine()` with the
   adapter's comment ranges (`ArcsStructure.comments`). Prototype: `caretAreas()`, `holds()`.
