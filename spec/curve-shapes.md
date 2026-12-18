# Curve shapes

This file describes the shape of the arcs in special situations: how two arcs meet, and how one branch is drawn with
more than one arc. The basic arc and the meaning of its color are described in `branches-and-states.md`. The drawing of
a `switch` or `match` is described in `switch-match.md`.

A **branch** is one part of a block, such as the `if` or the `else` part. Each branch normally has one arc that bulges
to the left, from the line where the branch starts to the line where it ends.

## Tangential joints

Wherever two parts of an arc meet, they must meet **tangentially**: at the same point and in the same direction, without
a visible corner (user decision). This applies to every pair of parts, for example a turn and a vertical line, or a turn
and the horizontal line that leads to the code.

Calculate the position and radius of a turn from this condition. For two circles, this means that the joint lies on the
line through both centers. If no radius fits, use a smaller radius or add a straight piece. Do not accept a corner.

There are only two intentional corners:

- The point where the arc of a parameter list or condition meets the arc of the body. See "Parameter lists and
  conditions over several lines".
- The point where the arcs of two branches meet on the same line, for example at `} else {`.

Check this rule for every new shape. Corners appear most easily if there is little height, for example in short case
groups, in a case directly below the `switch` line, or if the last value of a match arm is on the line where the arm
ends.

## Joints

This section is about branches where one ends on a different line than the next one starts. The most common case is the
Drupal code style, where `}` and `else` are on separate lines:

```php
if ($a) {
  foo();
}
else {
  bar();
}
```

A **counter arc** connects the two arcs. It is a half circle that bulges to the right, from the line with the `}` to the
line with the `else` (user decision). The same joint is used between the attributes of a function or class and its
declaration, and between a head and a body on separate lines. Both are described below.

The radius of a counter arc is at most half a line. If the distance is longer, a vertical line connects its two turns.
The counter arc stays to the left of the code, with a gap of 2px between its dots and the code (user decision).

A counter arc is blue unless the branches above and below it have the same state. In that case it has their color (user
decision).

The setting "With one arc per case group" also offers this joint between the case groups of a `switch` and the arms of a
`match`, as "Connected, like if / else". The default is "Each case group on its own", without a joint. The setting has
no effect on the default drawing of `switch` and `match`.

## Parameter lists and conditions over several lines

The **head** of a branch is the part in parentheses: the parameter list of a function, or the condition of an `if` or a
loop. If it spans several lines, it is hard to see where the body starts. The head and the body therefore have one arc
each:

```php
if (
  $a
  && $b
) {
  foo();
}
```

The first arc goes from the line with the `if` to the line with the `)`. The second arc goes from the line with the `{`
to the end of the branch. How they meet depends on the code style:

- If `)` and `{` are on the same line, the two arcs meet in a point to the left of the code, at a right angle. The shape
  looks like a heart on its side, so the code calls it a "heart".
- If `)` and `{` are on different lines, a counter arc connects the two arcs.

The branch has only one arc if its body does not continue below the line with the `{`, as in `) {}`.

In a function or loop, the two arcs always have the same state. In an `if` or `elseif`, the head's arc has the state of
the condition, which can differ from the branch's state, see "Conditions" in `branches-and-states.md`. Do not turn the
head into a branch of its own. That would break the states, the greying and the condition inference.

The setting is the checkbox "Own arc for a parameter list or condition over several lines", which is on by default (user
decision). It applies to `if`, `elseif`, `while`, `for`, `foreach`, functions, methods and closures in PHP, and to their
counterparts in JavaScript and TypeScript. It does not apply to `catch`, `do`, classes or Twig. A `switch` or `match`
has its own rule for the head, see `switch-match.md`.

With this setting, the `(` and `)` of such a head are highlighted together with the other matching keywords of the
block.

## Attributes

PHP attributes such as `#[Pure]` can be on separate lines above a function or class. A setting in the "PHP" section
offers three ways to draw them:

- **Own arc, connected to the declaration's arc** is the default (user decision). One arc covers all lines with
  attributes, and a counter arc connects it to the arc of the function or class.
- **Part of the declaration's arc** draws a single arc that starts at the first attribute.
- **Not part of the arc** starts the arc at the line with the `function` or `class` keyword.

With the default, both arcs are active whenever the caret is in the attributes or in the declaration. They are not
active if the caret is below the declaration. This differs from `finally`, which can stay active for code that follows
it. Reaching the code below a function does not mean that the function ran.

An attribute on the same line as the keyword, as in `#[Pure] public function`, is never part of the arc.

## Parallel opening arcs

This section applies to the drawing of `switch` and `match` with one arc per case group, which is not the default.
"States of the parts" below also applies to the default drawing.

A case group can be entered at several places if it contains several cases. The following example has one case group
with three cases:

```php
switch ($step) {
  case 'a':
    do_a();
  case 'b':
    do_b();
  case 'c':
    do_c();
    break;
}
```

The case group has one **opening arc** for each line with case labels. All of them join one shared line, which ends with
a single turn at the `break;`. A match arm with values on several lines is drawn in the same way.

The radius of the turns is half the distance between the last opening and the end of the group. With this radius, the
last opening arc continues into the final turn without a corner. The radius has no other upper limit, so long groups
have large turns (user decision).

The last value of a match arm can be on the line where the arm ends. The final turn then ends half a line lower, so that
there is room for it. The turns are very small in this situation, which is accepted (user decision).

### States of the parts

With the caret in a case group, the plugin shows which case may have led to the caret. Each opening arc therefore has
its own state, and so does each section of the shared line between two openings (user decision).

The table uses the example above. "Section a" is the shared line from the opening of `'a'` to the opening of `'b'`, and
so on. The last section includes the final turn.

| Caret | Opening a | Opening b | Opening c | Section a | Section b | Section c |
|---|---|---|---|---|---|---|
| in `do_a();` | active | excluded | excluded | active | active | active |
| on `case 'b':` | excluded | active | excluded | excluded | active | active |
| in `do_b();` | undecided | undecided | excluded | undecided | active | active |

The rules behind the table are:

- With the caret on a case label, the code was entered at that case. All other openings are excluded.
- With the caret in the code below a case, the code was entered at that case or at an earlier one. These openings are
  undecided, unless only the first case is possible. Later openings are excluded.
- From the opening at or above the caret downwards, the shared line is active, because the code runs on to the end of
  the group.

In a match arm, a line with values counts as a case label, and the result counts as the code below the last one.

In the default drawing, each line with case labels has an arc of its own and no shared line. Only the states of the
openings are used there. The arc to a match arm has the state of the whole arm.

## Rejected ideas

These ideas were compared in the prototype. The details are in `curve-shapes.prototype.md` and
`curve-shapes.history.md`.

- For `}` and `else` on separate lines: a small arc that bulges to the left, a counter arc that is cut off where it
  meets the other arcs, no joint at all, and an arc of the `if` that runs on to the `else` line.
- For a case group with several cases: a single opening arc for the whole group, a separate arc from each case to the
  end of the group, and "side rivers", where the later cases flow into the arc of the first case.

## Where to find it in the code

Start reading in `curves()` in `CodeBlockArcsHighlighter`. It decides which shape each branch gets and calls the method
for that shape:

| Shape | Method |
|---|---|
| Arc with a counter arc at one or both ends | `outlineXY()` |
| Counter arc | `counterPath()` |
| Arc that ends in the point of a heart | `outlineHeart()` |
| Case group with several openings | `outlineMulti()` and `multiCurves()` |

`details()` computes the states of the openings and sections.

The language adapters report the lines that the arcs connect. The fields `anchors`, `endAnchors`, `heads` and `labels`
of `ArcsBlock` are documented in its Javadoc. `ArcsHeads.find()` finds the parentheses of a head, and
`PhpBlocks.declarationBlock()` handles the attributes.

The settings are `headArcs`, `attributes` and `caseJoints` in `CodeBlockArcsSettings`.

Tests:

- `CodeBlockArcsShapesTest` checks the geometry of single shapes, including the tangential joints.
- `CodeBlockArcsHeadsTest` covers parameter lists and conditions over several lines.
- `CodeBlockArcsHighlighterTest` covers the joints, the attributes and the parallel opening arcs. See
  `testFallThroughOpeningStates` for the states in the table.
