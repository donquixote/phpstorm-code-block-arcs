# Exit points

An **exit point** is a place where the code leaves a function, loop or `switch` before its end, or where a loop
continues with the next item. When the caret is on the main keyword or a brace of such a block, the plugin highlights
the keywords of its exit points.

```php
foreach ($items as $item) {
  if (!$item) {
    continue;
  }
  if ($item === $last) {
    return;
  }
}
```

With the caret on `foreach` or on one of its braces, the plugin highlights the words `continue` and `return`. Together
with them, it highlights `foreach` and its braces, see `matching-keywords.md`.

All rules in this file are user decisions. They apply to PHP, JavaScript and TypeScript. Twig has no exit points.

## When exit points are highlighted

Exit points appear together with the matching keywords of the block. The keywords and braces that trigger this are
described under "Triggers" in `matching-keywords.md`:

- In a function or loop, the main keyword and the braces show all exit points of the block. On the last `}`, this shows
  them without scrolling up to the start.
- In a `switch`, the keyword `switch` and its braces show all exit points. A `case` shows only some of them, see below.

With the caret on an exit point itself, the plugin highlights nothing. On a `return` or `throw`, the IDE has its own
highlighting, which marks whole statements. The plugin only highlights the keyword, not the value that follows it.

## Functions

The exit points of a function are:

- In PHP: `return`, `throw`, `yield`, `yield from`, `exit` and `die`.
- In JavaScript: `return`, `throw`, `yield` and `yield*`.

A `yield` counts as an exit point of a function, although the function can continue there later.

Exit points inside a nested function, closure or class belong to that one and not to the code around it. This also
applies to loops and `switch`.

## Loops and switch

A loop and a `switch` have the same exit points:

- Each `break` or `continue` that applies to the loop or `switch` itself.
- Each `break` or `continue` that applies to a loop or `switch` around it, such as `break 2;` in PHP or
  `continue outer;` with a label in JavaScript. It leaves the inner block on its way to the outer one.
- Each `return` and `throw`, and in PHP also `exit` and `die`, no matter how deeply nested. A `yield` is not included,
  because the loop continues after it.

A `break` that only leaves a nested loop is not an exit point of the outer loop.

The languages differ for a `continue` in a `switch`. In PHP, the `switch` counts as a loop, so a plain `continue`
applies to the `switch`. In JavaScript, it applies to the loop around the `switch`. It is an exit point of the `switch`
in both cases.

### A single case

A `case` or `default` shows only the exit points that can be reached from it. If the code falls through into the next
case, the exit points there are included:

```php
switch ($status) {
  case 'draft':
    notify();
  case 'review':
    check();
    break;
  default:
    return;
}
```

With the caret on the first `case`, the plugin highlights that `case` and the `break`. It does not highlight the
`return`, because the `break` comes first.

## match

A `match` has no exit points.

## Rejected ideas

The details are in `exit-points.history.md` and `exit-points.prototype.md`.

- Only the main keyword as the trigger, without the braces.
- Modifiers such as `public` and the name of a function as additional triggers.

## Where to find it in the code

- `exitKeywords()` and `breakingExits()` in `PhpBlocks` find the exit points in PHP. In `JsBlocks`, the methods are
  `functionExits()` and `breakingExits()`.
- `ArcsBlock.withExits()` connects the exit points of a function or loop with its keyword and braces.
- `ArcsBlock.caseMatches()` does the same for a `switch` and selects the exit points of each `case`.

`CodeBlockArcsExitsTest` covers the exit points and their triggers in PHP and JavaScript.
