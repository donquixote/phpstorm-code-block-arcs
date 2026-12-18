# PHP adapter

The PHP adapter finds the blocks in PHP files (`PhpBlocks`, registered through `PhpArcsLanguage`). This includes
templates in the alternative syntax, such as `<?php if ($a): ?> ... <?php endif; ?>`.

## Which constructs get an arc

- `if` / `elseif` / `else` as one conditional block. `else if` in two words continues the same chain.
- `for`, `foreach`, `while` and `do ... while` as loops.
- `try` / `catch` / `finally`.
- `switch` and `match`, as two blocks each, see below.
- Functions, methods and closures as scopes. Abstract methods have no body and no arc.
- Classes, interfaces, traits and enums, but only if the file has more than one, or if the class is in a
  `namespace Foo { }` with braces. One class per file is the norm, and an arc around the whole file adds nothing (user
  decision).

These get no arc: branches without braces or a colon such as `if ($a) foo();`, anonymous classes, namespaces and
`declare`. A block on a single line is reported, but the engine draws no arc for it, see `branches-and-states.md`.

## switch and match

A `switch` or `match` gives two blocks (user design). The outer block has a single branch, from the keyword to the
`}`. The inner block has one branch per case group or arm. See `switch-match.md` for how they are drawn.

A case group ends at the statement that leaves it: `break`, `continue`, `return`, `throw` or `exit`. This statement
must be the last direct statement of the case. A `return` inside an `if` does not end the group, because the code can
still fall through. A case that falls through belongs to the group of the next case.

A match arm ends at the comma after it. The last arm may have no comma, so its arc usually ends one line above the `}`.

## Working with the PHP syntax tree

The tests in `PhpBlocksTest` confirm these facts about the PSI (the IDE's syntax tree) of PhpStorm 2026.1.4:

- The braces of a body are the first and last children of a `GroupStatement`. For control structures, this is
  `ControlStatement.getStatement()` or `Else.getStatement()`. For functions, the `GroupStatement` is a child.
- In the alternative syntax, the `:` is a direct child of `If`, `ElseIf`, `Else` or the loop. The end keyword, such as
  `endif`, is a direct child of the construct. The end keywords are in `PhpTokenTypes.ALT_SYNTAX_END_KEYWORDS`.
- The braces of a `switch` are direct children of `PhpSwitch`. The `:` of a case is a direct child of `PhpCase`.
- `else if` in two words is an `Else` whose statement is an `If` without braces or colon.
- A default arm of a `match` is a `PhpDefaultMatchArm`, which is also a `PhpMatchArm`. The adapter collects the arms
  from `getMatchArms()` and `getDefaultMatchArm()`.
- `throw` is an expression, `PhpThrowExpression`. The class `PhpThrow` is deprecated.

The sources of the PHP API are in the IDE download, in `plugins/php/lib/php-openapi-src.jar`. In the Gradle cache, they
are under `~/.gradle/caches/<gradle>/transforms/*/transformed/extracted/`.

To see the syntax tree of a construct, add a sample to `PhpBlocksTest` and run
`./gradlew test -Dcodeblockarcs.dumpPsi=true`.

## Where to find it in the code

The class Javadoc of `PhpBlocks` summarizes the rules, including the tags, the conditions and the assignments. The
methods for each construct are `ifBlock()`, `tryBlock()`, `switchBlocks()`, `matchBlocks()`, `declarationBlock()` and
`classBlock()`. Incomplete code is handled by `strayBlock()`, see `missing-tags.md`.

`PhpBlocksTest` checks what the adapter reports for code samples.
