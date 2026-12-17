# PHP adapter

The PHP adapter finds the blocks in PHP files, including templates in the alternative syntax such as
`<?php if ($a): ?> ... <?php endif; ?>`. It is `PhpBlocks`, registered through `PhpArcsLanguage`. This file describes
which constructs get an arc, what the adapter reports for them, and how to work with the PHP syntax tree (PSI, the
IDE's tree of the elements in a file).

The concepts used here, such as tags, branches and kinds of block, are explained in `branches-and-states.md`.

## Which constructs get an arc

| Construct | Kind | Notes |
|---|---|---|
| `if`, `elseif`, `else`, `else if` | conditional | One block for the whole chain. `else if` in two words continues the chain. |
| `for`, `foreach`, `while`, `do ... while` | loop | |
| `try`, `catch`, `finally` | other | See "try, catch and finally" in `branches-and-states.md`. |
| `switch`, `match` | other | Two blocks each, see below. |
| Functions, methods, closures | scope | Abstract methods have no body and no arc. |
| Classes, interfaces, traits, enums | scope | Only if the file has more than one, or if the class is in a `namespace Foo { }` with braces. |

The **kind** decides how the block takes part in condition inference: a loop or a function (scope) limits it, and
only conditional blocks are decided by it.

These constructs get no arc:

- A block on a single line, such as `if ($a) { return; }`. The IDE's brace matching is enough there.
- A branch without braces or a colon, such as `if ($a) foo();`.
- A single class outside a namespace with braces. One class per file is the norm, and an arc around the whole file
  adds nothing (user decision).
- Anonymous classes, namespaces and `declare`.

If the adapter fails on an unexpected shape of the syntax tree, that construct gets no arc, but the rest of the file
does.

## Tags

A tag reaches from the keyword, or from the `}` that closes the previous branch, up to the `{` or `:` that opens the
body. The end tag is the last `}`, or the end keyword such as `endif;`. In a template, a `<?php` before and a `?>` after
a tag on the same line belong to it.

A function or class starts at its first modifier, such as `public` or `final`. See "Functions and classes" in
`branches-and-states.md`. Attributes above it depend on a setting, see "Attributes" in `curve-shapes.md`.

## switch and match

A `switch` or `match` gives two blocks (user design). The **outer block** has a single branch, from the keyword to the
`}`. The **inner block** has one branch per case group or arm. See `switch-match.md` for how they are drawn.

A **case group** starts at its first `case` and ends at the statement that leaves it: `break`, `continue`, `return`,
`throw` or `exit`. This statement must be the last direct statement of the case. A `return` inside an `if` does not
end the group, because the code can still fall through. A case that falls through belongs to the group of the next
case.

A **match arm** starts at its first value and ends at the comma after it. The last arm may have no comma. Its arc then
ends at the end of the arm, usually one line above the `}`.

## Conditions and assignments

For condition inference, the adapter reports the condition of each `if` and `elseif`. Outer parentheses and a `!` that
negates the whole condition are removed. The rest is compared token by token, so differences in whitespace don't
matter.

The adapter also reports the writes to variables, for example plain assignments, `[$a, $b] = ...`, `$a++` and
`unset($a)`. For `$a->b = ...` or `$a[] = ...`, the variable `$a` counts as assigned. The limits of this are listed under
"Limits" in `branches-and-states.md`.

## Matching keywords

The keywords, braces, colons and end keywords of a block are its matching keywords, but not its conditions. For
`else if`, both words count. The rules for `switch`, `match`, functions and loops are in `matching-keywords.md`. In a
`switch` or `match`, only the outer block has rules.

## Incomplete code

An unclosed block and a stray `}` or `endif;` are described in `missing-tags.md`.

## Working with the PHP syntax tree

The tests in `PhpBlocksTest` confirm these facts about the PSI of PhpStorm 2026.1.4:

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

To see the tree of an unknown construct, add a sample to `PhpBlocksTest` and run
`./gradlew test -Dcodeblockarcs.dumpPsi=true`. The test then prints the PSI tree of each sample.

## Where to find it in the code

`PhpBlocks.collect()` walks the syntax tree. Its class Javadoc summarizes the rules of this file. The methods for each
construct are `ifBlock()`, `tryBlock()`, `switchBlocks()`, `matchBlocks()`, `declarationBlock()` and `classBlock()`.
`strayBlock()` handles stray end tags.

`PhpBlocksTest` checks the tags, matching keywords, conditions and assignments that the adapter reports for code
samples.
