# Matching keywords

When the caret is on a keyword or brace of a block, the plugin highlights the keywords and braces that belong together:

```php
if ($a) {
  foo();
}
else {
  bar();
}
```

With the caret on the `else`, the plugin highlights `if`, `else` and all four braces.

For functions, loops and `switch`, the plugin also highlights the **exit points**, such as `return` or `break`, at the
same time. Which ones these are is described in `exit-points.md`.

All rules in this file are user decisions.

## Why the plugin does this

The IDE already highlights the brace that matches the one at the caret, but this is not enough to see a whole block:

- It only shows one other brace. The `{` is often at the end of a long line, far from the keyword that starts the
  block.
- It does not show which `elseif` and `else` belong to an `if`.

## Triggers

A **trigger** is a keyword or brace that turns the highlighting on. It does so when the caret is inside it or directly
before or after it.

The surrounding code is not a trigger. The highlighting does not appear with the caret in a condition, in the
indentation before a keyword, or further to the right after the last `}`. The caret areas in `branches-and-states.md`
are larger, but they only decide which branch is active.

The caret can touch two triggers at once, as between the braces in `}}`. A trigger that contains the caret comes first,
then the one directly before the caret, then the one directly after it. The IDE's brace matching prefers the brace
before the caret, too.

## What is highlighted

### if, try and classes

Each keyword and brace of the block is a trigger, and each one highlights all of them. For an `if`, this includes the
keywords and braces of all `elseif` and `else` branches. The conditions are not included.

In the alternative syntax of PHP, the `:` and the end keyword such as `endif` take the place of the braces. This also
applies to loops.

### Twig

All Twig blocks follow the rule for `if`, including loops and macros. The whole tags are highlighted, for example
`{% if user %}`, `{% else %}` and `{% endif %}`, and the caret can be anywhere in such a tag.

A Twig block whose tags are all on one line, such as `{% if compact %}<hr>{% endif %}`, gets no arc, but its tags
still match. The IDE does not match Twig tags itself, unlike the braces in PHP and JavaScript. In PHP and JavaScript, a
block on one line gets neither an arc nor matching keywords, because the IDE's brace matching is enough there.

### Functions and loops

The triggers are the main keyword and the braces. They highlight the main keyword, the braces and the exit points.

The main keyword is `function`, `for`, `foreach`, `while` or `do`. Some functions in JavaScript have no `function`
keyword. In a method, the name takes its place, and in an arrow function, the `=>` does.

The other parts of the first line are not triggers. This applies to modifiers such as `public` or `async`, the name of a
function that has the `function` keyword, the parameters and the condition. The `while` at the end of a `do` loop is
not a trigger either.

### switch

The keyword `switch` and its braces highlight the `switch`, the braces, every `case` and `default`, and the exit points
of the whole `switch`.

A `case` or `default` highlights only itself and the exit points that can be reached from it. It does not highlight the
other cases.

### match

The keyword `match` and its braces highlight the `match`, the braces and every `=>`. The `=>` is not a trigger.

### Parentheses of a head over several lines

The parentheses around a parameter list or condition can be on different lines. If such a head has its own arc, its
parentheses are highlighted together with the keywords. See "Parameter lists and conditions over several lines" in
`curve-shapes.md` for the setting. For `switch` and `match`, the parentheses are highlighted even if the setting is off.

The parentheses are triggers only for `if`, not for functions, loops, `switch` and `match`.

## Appearance

By default, the highlighting looks like the IDE's "Identifier under caret" style. The IDE uses it for the usages of a
variable and for exit points, which are similar features. Exit points have the same style in the plugin. Users can
change it on the color scheme page "Code Block Arcs".

The IDE's brace matching is drawn on top of this highlighting, so the matching pair of braces stays visible.

## Rejected ideas

The details are in `matching-keywords.history.md` and `matching-keywords.prototype.md`.

- The IDE's "Matched brace" style as the default. It is too strong for whole keywords.
- Highlighting with the caret anywhere on the first line of a branch. In a `switch`, almost every click highlighted
  something.
- Every `case`, `break` or `=>` as a trigger that highlights all keywords of the `switch` or `match`.

## Where to find it in the code

The language adapters report the keywords and braces of a block in `ArcsBlock.highlights`. If `ArcsBlock.matches` is
null, each of them highlights all the others. Otherwise, `matches` contains the rules for the block. The Javadoc of
`ArcsBlock.Match` describes such a rule. The tags of a Twig block on one line are not a block. `TwigBlocks` reports
them in `ArcsStructure.matchOnly`, where each tag highlights all of them too.

- `ArcsBlock.withExits()` creates the rule for functions and loops, and `ArcsBlock.caseMatches()` creates the rules for
  a `switch`.
- `matchedAt()` in `CodeBlockArcsHighlighter` finds the trigger at the caret.
- `CodeBlockArcsColors.MATCHED_TAG` is the text style.

`CodeBlockArcsExitsTest` covers functions, loops, `switch` and `match`. `testMatchingKeywordsTrigger` and
`testMatchingKeywordsAdjacentBraces` in `CodeBlockArcsHighlighterTest` cover the triggers of the other blocks.
`testSingleLineBlockMatchesItsTags` in `CodeBlockArcsHighlighterTwigTest` covers Twig blocks on one line.
