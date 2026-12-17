# Branches, states, greying, inference, caret areas

Features 1, 2, 4 and 5 (features 3 and 6: `matching-keywords.md`).

## Curves (feature 1)

Every block gets dotted curves left of its tags (the lines where branches start/end), **one curve per branch**, so
if/elseif/else looks like an inverted "3". A branch curve is a half circle if it fits between the tag and the left
limit, otherwise a vertical line at the limit with a quarter circle at each end. Available space = indentation + gutter
up to its LEFT free painters area; nested curves stay `NEST_STEP` right of the curve of the parent *branch* they are
in, and their radius is at most that curve's (see "Radius limited by the parent" in `line-styles.md`).

All branches of a block start at the same x (user decision): the leftmost of the block's tag / end / opening lines; a
tag further right (e.g. one `case` indented more) gets a longer horizontal connector instead of an arc shifted right.

Round dots: `DOT` 1.5px + `DOT_GAP` 2.5px; caret's branch `DOT_ACTIVE` 2.5px + `DOT_GAP_ACTIVE` 1.5px. Not every curve
is dotted, see `line-styles.md`. Switch / match are drawn differently, see `switch-match.md`.

## States and greyed text (feature 2)

Colors: `DEFAULT` blue = blocks without the caret, `ACTIVE` green = the caret's branch, `OPPOSITE` red = excluded
branches. The content of excluded branches gets `EXCLUDED_TEXT` (falls back to `NOT_USED_ELEMENT_ATTRIBUTES`, "Unused
symbol": also what the debugger uses for code it predicts to be unreachable, so no text style of its own).

The greyed text is on layer `ADDITIONAL_SYNTAX + 1` (`EXCLUDED_TEXT_LAYER`): on `ADDITIONAL_SYNTAX` itself, the IDE's
semantic highlighting (PHP's `$this`, method / function calls, parameters) sometimes wins. It is below warnings /
errors, so those still show.

**Unreachable**: blocks inside an excluded branch have grey arcs, not red (user decision): red means "the alternative to
what runs here", and a nested block is no alternative, just unreachable. State and color key `UNREACHABLE` "Blocks
inside excluded branches (unreachable)" (user decision: an own key), default the greys of "Unused symbol" (`#808080` /
`#6f737a`; a color key can't inherit from a text style). Rejected: red, low opacity.

**States stop at function level** (user decision): only the blocks up to the innermost function / method / closure /
class around the caret get states (`aroundFunction`). Blocks around it (the enclosing function or class, an `if`
around a closure) behave as if the caret were outside them: no green branch, nothing red or greyed, no inference
facts. **Except the class of a method** (user decision): with the caret in a method, its class is active too (its
direct parent; nothing around that class, and not with the caret in a closure inside the method).

### try / catch / finally (user decisions)

- Caret in `try`: the catches stay blue.
- Caret in a `catch`: that catch *and the try* are green, other catches **red** (excluded, content greyed;
  `ArcsBlock.alternatives` marks the catches).
- Caret in `finally`: the try is green too ("the try certainly ran").
- **`finally` is green whenever the try is known to run**: caret in try / any catch / finally, or caret *after* the
  block when `certainlyReached` holds for it (its own branch is the caret's, or all enclosing blocks up to that one
  are certainly taken ifs). So a try inside a loop or an undecided if before the caret stays blue. Caret before the
  try: blue, an early return could skip it.
- After the block the try turns green as well (also after a try/catch without finally), via `alwaysRuns` =
  [try, …, finally]. The user allowed this simplification of "finally is active if the parent branch is active and the
  try will be reached".

Generic: `ArcsBlock.alsoActive` (per branch, another branch shown active too), `ArcsBlock.alwaysRuns` (per branch, runs
whenever the block is reached). `certainlyReached` only counts the caret's own branch, not an also-active one (an
exception may have left the try early).

## Condition inference (feature 4)

For every language: the caret's branch in a CONDITIONAL block gives facts (earlier conditions false, own condition
true). Other CONDITIONAL blocks with the same condition key are decided branch by branch: known true → `INFERRED`
("taken if reached": dots alternate between `INFERRED` color/`DOT_ACTIVE` and `DEFAULT` color/`DOT`), rest and
known-false → excluded; unknown → stop. It becomes `ACTIVE` (*certainly taken*) when every enclosing block up to the
first one containing the caret is a CONDITIONAL whose branch around it is certainly taken, and that caret block's
branch around it is the caret's branch.

Facts only apply between blocks with the same `scope` (nearest enclosing LOOP or SCOPE block) and not across an
`ArcsAssignment` of a variable of the condition. Blocks with `fallsThrough` (switch, try) neither give nor take facts.
The condition texts are not highlighted. Rejected: a background on them (user: distracting, looked like an error).

## Caret-sensitive areas (feature 5)

User rules; they decide which block / branch the caret is in, **not** when the matching keywords show (see
`matching-keywords.md`).

- **Start of a line**: a tag preceded only by indentation counts from the start of its line. So the caret in the
  indentation before `if`, `} else {`, `case`, `}`, `public static function`, `final class` is on that tag / in that
  branch / in the block.
- **Declarations**: the tag starts at the first modifier on the keyword's line (`PhpBlocks.declarationStart`), so
  `public` etc. count. Anything else before it on the line, e.g. an attribute `#[Pure] public function` or
  `$f = static function`, is not part of the tag, so the caret there is not on the declaration (user decision).
  Attributes / doc comments on lines above don't count either.
- **End tag**: counts to the end of its line (caret after the final `}` or after a group's `break;` on that line: still
  inside).
- **Previous part ends on another line than the next starts** (`}` / `else`, `break;` / `case`, `,` / next arm): the
  next branch starts at its keyword line, so the caret after the `}` or `break;` is in the part that ends there.
- **Lines in between** belong to **no** part (user: a blank line after a case's `break;` is not part of the case): the
  caret there is not inside the block, like after its final `}`; the enclosing switch stays active.
- **Except comment lines directly above a keyword line**, no blank line between (user decision): they belong to the
  part below (`else` branch, case group, arm), and comment lines directly above a block's first line (`if`, a
  function's doc comment, ...) belong to the block.

Engine: `Block` `caretRange` / `bounds` / `gaps`, `holds()`, `branchAt()` uses `bounds`, `leadLine()` with the
adapter's comment ranges (`ArcsStructure.comments`).
