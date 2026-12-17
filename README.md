_Note: This is totally vibe-coded (Claude), and will continue to be. Use at your own risk._

# Code Block Arcs

A plugin for PhpStorm (and other JetBrains IDEs with the PHP, Twig or JavaScript plugin) that shows the block structure of
code as arcs left of the code, and which branch of an `if` / `elseif` / `else` the code under the caret is in.
For PHP, including templates with the alternative syntax (`<?php if ($a): ?> ... <?php endif; ?>`), and for Twig
templates (`{% if %}`, `{% for %}`, `{% block %}`, `{% macro %}`, `{% apply %}`, ...: every tag with an end tag,
also tags from Drupal, Symfony or your own project, like `{% trans %}`). In Twig only the Twig tags count, so Twig and
HTML blocks may interleave (`{% if a %}<div class="a">{% else %}<div class="b">{% endif %}` on separate lines).
And for JavaScript and TypeScript files (also JSX / TSX; not yet `<script>` inside HTML, Twig or PHP files).

For backgrounds on Twig's `{% %}`, `{{ }}` and `{# #}` tags, see
[Twig Tag Backgrounds](https://plugins.jetbrains.com/plugin/36828-twig-tag-backgrounds).

## Features

- **Arcs for every block:** if/elseif/else (also `else if`), switch cases, try/catch/finally, for/foreach/while/do,
  functions, methods and closures (JavaScript: also arrow functions with a `{ }` body), classes (only in files with
  more than one). One arc per branch, so if/elseif/else reads like an inverted "3". Each construct has its own line
  style: dots for if/else and catch, thin solid lines for functions and classes, a double line for loops, ... The
  arcs use the indentation and the gutter, and nest. Single-line blocks get no arc.
- **Branch highlighting:** put the caret in a branch and it turns green; the branches that cannot run together with
  it turn red and their content is greyed out. Switch cases that fall through (no `break`/`return`/...) into or from
  the caret's case are not excluded. With the caret in a `catch`, the other catches are excluded. Blocks without a
  condition (functions, loops, `try` / `finally`) are green only while the caret is inside them, so the green arcs
  show where the code around the caret ends.
  Comment lines directly above a block or branch (no blank line in between) count as part of it: the caret in a
  function's doc comment makes the function active, a comment above `} else {` belongs to the `else` branch.
- **Same condition elsewhere:** other `if` blocks with the same condition are decided too. Branches that cannot run
  together with the caret's line turn red; branches that are taken turn green, or alternate green/blue if it is
  unknown whether the code gets there (e.g. inside another, undecided `if`). Respects `!` / `not`, assignments of
  the condition's variables in between (`{% set %}` in Twig), loops and functions (Twig: macros).
- **Matching keywords:** with the caret on one of a block's keywords or braces (e.g. on `else` or on `}`), all its
  keywords and braces are highlighted: `if`, `{`, `}`, `elseif`, `{`, `}`, `else`, `{`, `}` (alternative syntax:
  `if`, `:`, `else`, `:`, `endif`). Useful when the `{` sits at the end of a long line. In Twig the whole tags are
  highlighted: `{% if a %}`, `{% else %}`, `{% endif %}`.
  Functions and loops: with the caret on the main keyword (`function`, `foreach`, ...; JavaScript: also a method's
  name or an arrow function's `=>`) or on a brace, the keyword, the braces and the exit keywords are highlighted: a
  function's `return`, `throw`, `yield`, `exit`, `die` (only the keywords; nested closures have their own); a loop's
  `break` / `continue` that leave or continue it (`break 2`, labels), and every `return` / `throw` inside it, also
  in nested loops. `switch` the same, with every `case`; with the caret on a `case`: that case and the exits
  reachable from it (falling through to the end of its group). `match`: the caret on `match` or a brace highlights
  them and every `=>`. Nothing with the caret on an exit keyword: there the IDE's own exit point highlighting
  works.

- **Joints:** where a branch ends on another line than the next starts (Drupal-style `}` / `else`), a small
  counter arc joins the two arcs. Switch case groups and match arms can be joined the same way (setting).
- **Several cases, one group:** stacked or falling-through `case`s (and match arms with conditions on several lines)
  get one opening arc each and a shared closing arc.
- **Attributes** above functions and classes get their own arc, joined to the declaration's (setting).
- **Class background:** a faint background inside class arcs, around the methods; methods and doc comments keep the
  regular background (setting).
- **Parameter lists and conditions over several lines** (on by default, can be switched off): a function's parameter list or an
  `if` / `elseif` / loop condition gets its own arc; where `)` and `{` are on one line, it meets the body's arc in a
  point, like a heart turned sideways.
- **Loops** are drawn as a double line (two thin lines, 1px apart; setting: single line). Other blocks and parts
  that always run (`try`, `finally`, the outer arc of `switch` / `match`) get a single thin line, conditional ones
  dots.
- **While typing:** a block without its end (`if (...) {` without `}`, `{% if %}` without `{% endif %}`) still gets
  its arc, which runs down as an open vertical line to where the block's content ends; a stray end tag (`}`,
  `endif;`, `{% endif %}`) gets one coming down from where the enclosing code starts.

Folding is not touched.

## Settings

- Settings → Editor → **Code Block Arcs**: switch languages on/off; loops as a double or single line; class background on/off; own
  arcs for parameter lists and conditions over several lines on/off; for PHP: switch cases / match arms each on their own or
  connected like if / else, attributes (own arc / part of the declaration's arc / not part).
- Settings → Editor → Color Scheme → **Code Block Arcs**: curve colors (block without the caret, branch with the caret,
  excluded branches, branch taken if reached), class background, matching keywords, and the greyed-out text
  style. Clearing a color turns that effect off.

## Build

Requirements: JDK 21 (or let Gradle download one), internet access.

```sh
./gradlew test           # PHP, Twig and JavaScript block detection + engine (states, inference, matching)
./gradlew buildPlugin    # → build/distributions/codeblockarcs-<version>.zip
./gradlew runIde         # try it in a separate sandbox PhpStorm
./gradlew verifyPlugin   # check compatibility against real IDE builds
```

Install the zip: Settings → Plugins → ⚙ → *Install Plugin from Disk…*.
