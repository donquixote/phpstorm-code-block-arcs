# PHP adapter

## PHP adapter (`php/PhpBlocks.java`)

Kinds: `If` CONDITIONAL, loops LOOP, `Function` and `PhpClass` SCOPE, try/switch/match OTHER. Conditions: `getCondition()` with
`ParenthesizedExpression` and `!` (`UnaryExpression` with `opNOT`) unwrapped; key = leaf tokens joined by spaces
(so whitespace differences don't matter); variables = names of `Variable`s in it. A CONDITIONAL with a missing
condition (broken code) becomes OTHER. Assignments: `Variable.isWriteAccess()`, `AssignmentExpression` /
`MultiassignmentExpression` targets, `++`/`--`, `unset()`, each recorded as its base variable (`$a->b = ` → `a`).
Highlights: `}` closing the previous branch, the keywords (`else` + `if` for `else if`), `{` or `:`, the last `}` or
`endif`; switch: `switch`, `{`, every `case`/`default`, `}` (the groups' terminators are exits); match: `match`, `{`,
every `=>`, `}`. The outer block of a switch / match has the matching rules (feature 3), the inner one none.

Blocks: `If` (+ `ElseIf`, `Else`; `else if` = an `Else` whose statement is an `If` without braces/colon, flattened
into one chain; the nested `If` gives no block of its own), `For`/`ForeachStatement`/`While`, `DoWhile`, `Try`
(+ `Catch`, `Finally`; all `fallsThrough` = true, nothing excluded; `alsoActive` = the try for every catch and
the finally; `alwaysRuns` = the finally), `PhpSwitch` and `PhpMatchExpression`: two blocks each (user design, 2026-11-29): an outer one-branch
block from the header (`switch (...) {` / `match (...) {`) to `}`, and an inner exclusive block (`fallsThrough` null)
with one branch per **case group** / **arm**. A case group starts at its first `case` and ends at the break / continue
/ return / throw / exit that is the case's last *direct* statement (not inside an if); a case that may fall through
belongs to the next group (so fall-through needs no special state handling any more). Group tags: first `case`
through its colon; later groups from the previous group's terminating statement through the colon of their first
case; end tag = the last group's terminating statement (or last statement). A match arm starts at its first
condition and ends at the comma after it, or a virtual (empty) comma at its end; arm tags: previous arm's comma
through `=>`. So the last arm's arc typically ends one line before the closing `}`. One-line arms are branches on a
single line: the engine draws a small half circle for them (like a single-line block). `PhpDefaultMatchArm` is a
`PhpMatchArm`; arms are collected from `getMatchArms()` + `getDefaultMatchArm()`, deduplicated, sorted.
`PhpClass` (class / interface / trait / enum, not anonymous): only when the file has more than one, or the class is
in a braced `namespace Foo { }` (user rule; one class per file is the norm and its arc would add nothing). Tags
keyword through `{`, `}`. Namespaces themselves get no arc. `Function` (functions, methods, closures; abstract
methods have no body → none).
Skipped: a single class outside a braced namespace, anonymous classes, namespaces, declare, unbraced bodies (`if ($a) foo();`),
single-line blocks (anchors of first and last tag on one line). Incomplete code: see missing-tags.md.

Tags: braced syntax: from the `}` closing the previous branch (or the keyword) through the `{`; end tag = last `}`.
Alternative syntax: keyword through `:`, end tag `endif` through `;`. A `<?php` before / `?>` after on the same
line is included. Any RuntimeException for one construct is swallowed (no arc for it, not none for the file).

PHP PSI facts (verified by `PhpBlocksTest`, PS 2026.1.4): braces are the first/last children of a `GroupStatement`
body (`ControlStatement.getStatement()`, `Else.getStatement()`; for functions a `GroupStatement` child); the
alternative syntax `:` is a direct child of `If`/`ElseIf`/`Else`/loop; `endif`/`endforeach`/... is a direct child of
the construct (`PhpTokenTypes.ALT_SYNTAX_END_KEYWORDS`); a switch's `{`/`}` are direct children of `PhpSwitch`; a
case's `:` is a direct child of `PhpCase`. `PhpThrow` is deprecated (throw is an expression, `PhpThrowExpression`).
Sources of the PHP OpenAPI are in the IDE download: `plugins/php/lib/php-openapi-src.jar` (in the Gradle cache under
`~/.gradle/caches/<gradle>/transforms/*/transformed/extracted/`). For an unknown shape, run
`./gradlew test -Dcodeblockarcs.dumpPsi=true` with a sample in `PhpBlocksTest` to print the PSI tree.
