# Branches and states

This file describes the arcs of an ordinary block, what their colors mean, and which code is greyed out. It also defines
which positions of the caret count as being inside a block. The rules apply to all languages.

The following example is used in several places:

```php
if ($a) {
  foo();
} elseif ($b) {
  bar();
} else {
  baz();
}
```

## Blocks and branches

A **block** is a construct such as an `if` with all its `elseif` and `else` parts, a loop, a `try` with its `catch` and
`finally` parts, or a function. Each part is a **branch**. The example is one block with three branches. A loop or a
function usually has a single branch.

The code calls the parts that delimit the branches **tags**. In the example, the tags are `if ($a) {`,
`} elseif ($b) {`, `} else {` and the last `}`. The first three start a branch, and the last one is the **end tag**.

## The arcs

Every branch has its own arc to the left of the code, from the line where the branch starts to the line where it ends.
The arcs of an `if` with an `else` therefore look like a mirrored "3".

An arc is a half circle if there is enough room for it. Otherwise it has a quarter circle at each end and a vertical
line between them. The room consists of the indentation and a part of the gutter (the strip with the line numbers and
icons). In the gutter, the arcs use only the area that the IDE reserves for drawings by plugins.

An arc inside another block stays to the right of the arc of the branch that contains it. Its radius is also limited,
see "Radius limited by the parent" in `line-styles.md`.

A block whose first and last tag are on the same line gets no arc (user decision), as in
`if ($a) { foo(); } else { bar(); }`. Arcs are decorations per line and look awkward on a single line. Everything else
still works for such a block, because it is a decoration per token. Its excluded branch is greyed out, its matching
keywords and exit points are highlighted, and it takes part in condition inference. So the adapters report blocks on
one line like any other block, and only the painting skips them.

All arcs of a block start at the same horizontal position (user decision). This is the position of the block's leftmost
line among the lines where its arcs start or end. If another of these lines is indented further, a longer horizontal
line leads to it. The arc itself is not moved to the right.

Each kind of construct has its own line style. For example, the branches of an `if` are dotted, and a function has a
thin solid line. See "Style per construct" in `line-styles.md`. The drawing of a `switch` or `match` is described in
`switch-match.md`.

## States

The plugin treats the position of the caret as "this code is running". Every branch has a state, which decides the
color of its arc. What the state means depends on the kind of block (user decision):

- In a **conditional** block, the state says whether the branch runs together with the code at the caret. Conditional
  blocks are `if` / `elseif` / `else`, the cases of a `switch`, the arms of a `match`, and the `catch` parts of a `try`.
- In a **non-conditional** block or part, the state only says whether the caret is inside, or whether the block is
  unreachable. These are functions, classes, loops, `try`, `finally`, the arc around a whole `switch` or `match`, and
  Twig blocks such as `block`.

The blocks that contain the caret form the **control flow hierarchy** of the caret. It ends at the innermost function,
see "States stop at the function". In each of these blocks, the branch with the caret is green. When scrolling, these
green arcs show where the blocks around the caret end.

There are five states:

| State | Default color | Meaning |
|---|---|---|
| `DEFAULT`, undecided | blue | Nothing is known about this branch, or the caret is not inside it. |
| `ACTIVE` | green | The branch contains the caret. In a conditional block also: it certainly runs too. |
| `EXCLUDED` | red | The branch cannot run together with the code at the caret. Only in conditional blocks. |
| `INFERRED` | green and blue dots in turn | The branch runs if its block is reached. See "Condition inference". |
| `UNREACHABLE` | grey | The block lies inside an excluded branch. |

With the caret in `bar();`, the `elseif` branch of the example is active and the other two are excluded.

The colors can be changed in the color scheme settings, on the page "Code Block Arcs".

### Excluded code

The code inside an excluded branch is greyed out. The keywords, conditions and braces that delimit the branch keep their
normal colors. A `switch` or `match` has its own rules, see "Greying of cases" in `switch-match.md`.

By default, the greyed text looks like the IDE's "Unused symbol" style. The debugger uses the same style for code that
it predicts to be unreachable.

Keep the greyed text above the IDE's semantic highlighting, which colors things like `$this` and method calls. On the
same level, the semantic highlighting sometimes wins and parts of the excluded code stay colored. Warnings and errors
must still be visible on top of the greyed text.

### Blocks inside an excluded branch

Blocks inside an excluded branch have grey arcs, not red ones (user decision). Red means that a branch is the
alternative to the code at the caret. A block inside an excluded branch is not an alternative, it just cannot be
reached.

This state has its own entry in the color settings (user decision). Its default is the grey of the "Unused symbol"
style. The value is copied, because a color setting cannot inherit from a text style.

### States stop at the function

A function ends the control flow hierarchy, because its body runs when the function is called, not where it is declared.
Therefore only the innermost function, method, closure or class that contains the caret gets states, together with the
blocks inside it (user decision). The blocks around it behave as if the caret were outside of them, so none of their
branches is active or excluded.

```php
if ($a) {
  $f = function () {
    foo();
  };
} else {
  bar();
}
```

With the caret in `foo();`, the closure is active. Both branches of the `if` are undecided, and `bar();` is not greyed.

There is one exception: with the caret in a method, the class of the method is active too (user decision). This does not
apply to anything around the class. It also does not apply if the caret is in a closure inside the method.

## try, catch and finally

The `try` and `finally` parts are non-conditional, and the `catch` parts are conditional. The following rules apply
(user decision):

| Caret | `try` | `catch` with the caret | Other `catch` parts | `finally` |
|---|---|---|---|---|
| in the `try` | active | – | undecided | active |
| in a `catch` | active | active | excluded | active |
| in the `finally` | active | – | undecided | active |

The `try` and the `finally` are active with the caret anywhere in the block, also in a `catch`. With the caret after
the block, they are undecided. Only one `catch` can run, so with the caret in one of them, the others are excluded.

## Condition inference

The branch that contains the caret tells the plugin which conditions are true and which are false. The plugin applies
this knowledge to other `if` blocks with the same condition:

```php
if ($a) {
  foo();
} else {
  bar();
}
if (!$a) {
  one();
}
if ($b) {
  if ($a) {
    two();
  }
}
```

With the caret in `foo();`, `$a` is true:

- `if (!$a)` is excluded, so `one();` is greyed out.
- `if ($b)` is undecided, because nothing is known about `$b`.
- The inner `if ($a)` is inferred. It runs if the code gets there, but that depends on `$b`.

With the caret in `bar();`, `$a` is false. Then `if (!$a)` is active, and the inner `if ($a)` is excluded.

In a longer chain, the caret's branch means that its own condition is true and all conditions before it are false. The
branches of the other block are decided from top to bottom, up to the first condition that is unknown.

### Inferred or active

A branch that is known to be chosen is active only if its block is certainly reached. That is the case if every block
around it is an `if` whose branch is active too. This is checked outwards, up to the first block that also contains the
caret. There, both must be in the same branch. In all other cases the branch is only inferred.

The plugin does not check whether a `return` between the two blocks prevents the second one from running.

### Limits

Two conditions are the same if their text is the same, apart from whitespace, outer parentheses and a negation of the
whole condition. The plugin does not understand the logic inside a condition. For example, it draws no conclusion from
`$a && $b` about `$a`.

The knowledge is not used in these situations:

- A variable of the condition is assigned between the two blocks.
- One of the two blocks is inside a loop or function that does not contain the other one, because the condition may have
  a different value there. An `if` that contains only one of them does not matter.

A `switch`, `match` or `try` neither provides knowledge about conditions nor uses it.

Some changes of a value are not noticed, so the plugin may draw a wrong conclusion:

- A variable changed through a reference, as in `preg_match($pattern, $text, $matches)`.
- A method call in a condition, such as `$this->isOk()`. The plugin assumes that it returns the same value both times.
  Only an assignment such as `$this->x = ...` between the two blocks stops the inference.

## Ternaries

A ternary `a ? b : c` has two branches, `b` and `c`. With the caret in one branch, the other branch is greyed out like
an excluded branch (user decision). The branch with the caret keeps its normal colors. Ternaries get no arcs.

```php
$title = $node ? $node->label() : 'Untitled';
```

With the caret in `'Untitled'`, `$node->label()` is greyed out, and the other way round. With the caret in the
condition `$node` or outside the ternary, nothing is greyed.

- The short ternary `a ?: b` has only one branch, so nothing is greyed.
- Ternaries nest. In `a ? b : (c ? d : e)` with the caret in `d`, both `b` and `e` are greyed out.
- As with blocks, the states stop at the function. With the caret in a closure in a branch, nothing is greyed, because
  the closure runs when it is called.
- Ternaries do not take part in the condition inference, and a ternary does not decide other ternaries.

The setting "Grey out the other branch of a ternary" switches this off. It is on by default (user decision).

## Caret areas

These rules decide which branch the caret is in, for the states and the greying. They depend on what the arc stands for
(user decision). The matching keywords have triggers of their own, see `matching-keywords.md`.

### If / elseif / else

The arcs of an `if` stand for its branches. So the states need the caret in the **content** of a branch: between the end
of its tag and the start of the next tag, both ends included. Ternaries follow the same rule. Directly after the `{` of
`if ($a) {`, the caret is in the first branch. The caret in a condition has a rule of its own, see "Conditions" below.
On the rest of a tag, nothing in that block is active or excluded, and nothing is greyed. This includes the keyword,
the braces, the indentation before them and the rest of their line. The blocks around it keep their states.

Some consequences:

- In the Drupal code style, the tag reaches from the `}` to the `{` of `else {`. The lines between them, such as a
  comment, belong to no branch.
- After the last `}`, the caret is outside the block.

### Conditions

Each condition of an `if` or `elseif` has a state of its own, apart from the state of its branch (user decision). Only
the conditions that are evaluated run together with the code at the caret:

- With the caret in a branch, the conditions up to the caret's branch were evaluated. They are active, also those of
  the excluded branches before it. The conditions after it are never evaluated. They are excluded and greyed out like
  the excluded branches.
- With the caret in a condition, between its parentheses (Twig: in the expression of the tag), the conditions before it
  were evaluated and were false. So their branches are excluded, and these conditions are facts for the condition
  inference. The caret's condition and the conditions before it are active. The caret's branch and the branches after
  it are undecided, because they depend on the value of the caret's condition.

In the example, the caret in `foo();` greys out `$b`, `bar();` and `baz();`. The caret in `$b` greys out `foo();`, and
the caret in `$a` greys out nothing.

A block that is decided by the condition inference follows the same rules. Its conditions up to the chosen branch have
the state of that branch (inferred or active), and the later ones are excluded. A block with no chosen branch, such as
an `if` without `else` whose branch is excluded, has undecided conditions.

A condition over several lines has an arc of its own, see "Parameter lists and conditions over several lines" in
`curve-shapes.md`. This arc has the state of the condition. So with the caret in the body, both arcs of the branch are
green. With the caret in the condition, only the condition's arc is green.

### All other blocks

The arc of a function, class, loop, `try` / `catch` / `finally`, `switch` or `match` stands for the whole construct. So
the caret anywhere on it counts, including its head, keyword and braces. The same areas apply to the case groups of a
`switch` and the arms of a `match`, where the caret on a case label has a rule of its own, see "States of the cases" in
`switch-match.md`.

If only whitespace precedes a tag, the tag counts from the start of its line. The caret in the indentation before a
`foreach` is therefore already in the loop. The end tag counts to the end of its line. The caret after the last `}` on
the same line is still in the block.

A function or class starts at its first modifier, such as `public` or `final`. Anything else before it on the same line
does not belong to it. Examples are the attribute in `#[Pure] public function` and the assignment in
`$f = static function`. PHP attributes on separate lines above the function or class belong to it unless the setting
for attributes is "Not part of the arc". See "Attributes" in `curve-shapes.md`.

One branch can end on a different line than the next one starts. Examples are `}` and `catch` in the Drupal code style,
`break;` and the next `case`, or two arms of a `match`.

- The line where the first branch ends belongs to that branch, also after its `}` or `break;`.
- An empty line between them belongs to no branch. The caret there counts as outside of the block. In a `switch`, the
  `switch` as a whole stays active, but none of its cases is.
- A comment directly above the next tag, with no empty line between them, belongs to the branch below. The rule also
  applies above the first line of a block. The caret in the doc comment of a function is therefore in the function.

## Rejected ideas

The details are in `branches-and-states.history.md`.

- Red or semi-transparent arcs for the blocks inside an excluded branch.
- A separate text style for unreachable code.
- A background on the conditions that decided another block. It was distracting and looked like an error.
- Non-conditional blocks and parts that are always blue, even with the caret inside.
- `try` and `finally` that stay active with the caret after the block. They told the reader little.

## Where to find it in the code

Start reading in `CodeBlockArcsHighlighter`:

- `branchStates()` computes the states, including the condition inference. Its Javadoc describes the order of the steps.
- `aroundFunction()` finds the blocks that get no states because the caret is in a function inside them.
- `certainlyReached()` distinguishes active from inferred, and decides whether a `try` before the caret has run.
- `excludedText()` collects the text to grey out. `EXCLUDED_TEXT_LAYER` is its level among the highlightings.
- `ternaryText()` collects the greyed ternary branches. The adapters report the ternaries as `ArcsTernary`. PHP and
  JavaScript take them from the syntax tree. The Twig syntax tree has no element for a ternary, so `TwigBlocks`
  scans the tokens of each tag.
- `Block.stateBranch()` finds the branch that holds the caret, with the rule for the kind of block. `buildModel()`
  computes the areas of all blocks other than an `if`, see the Javadoc of the `Block` record.
- `Block.conditionAt()` finds the condition that holds the caret. `branchStates()` returns the states of the branches
  and of the conditions together, as `States`.
- `curves()` builds the arcs. It skips a block on one line (`Block.isSingleLine()`).

The language adapters report the blocks as `ArcsBlock` and the conditions as `ArcsCondition`. The special rules for
`try` come from the fields `fallsThrough`, `alsoActive`, `alwaysRuns` and `alternatives`. The colors are in
`CodeBlockArcsColors`.

`CodeBlockArcsHighlighterTest` covers the states, the inference and the caret areas with PHP samples, such as
`testCaretInCondition`, `testConditionsAfterCaretBranchGreyed` and `testCaretOnHeadOfNonConditionalBlock`.
`CodeBlockArcsHeadsTest` covers the colors of the arcs of conditions over several lines.
`CodeBlockArcsHighlighterTwigTest` and `CodeBlockArcsHighlighterJsTest` do the same for a few samples in Twig and
JavaScript. `CodeBlockArcsTernaryTest` covers the ternaries in all three languages. `testNoCurvesForSingleLineBlocks`
and `testSingleLineBlock`, in the first two of these tests, cover blocks on one line.
