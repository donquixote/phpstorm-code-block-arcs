# Switch and match

This file describes how the plugin draws a `switch` or `match`, and which parts of it are greyed out. It covers `switch`
and `match` in PHP, and `switch` in JavaScript and TypeScript. The rules and settings are the same for all of them.

The following example is used throughout this file:

```php
switch ($status) {
  case 'draft':
  case 'review':
    notify();
    break;
  case 'published':
    publish();
    break;
}
```

## Case groups and arms

A **case group** is a run of cases that share code because they fall through into each other. It ends at the statement
that leaves it, such as `break;` or `return`. The example has two case groups: `'draft'` with `'review'`, and
`'published'`.

A `match` has no fall-through. Each of its **arms** (`value => result`) stands alone, although one arm can list several
values.

Only one case group or arm is chosen when the code runs. The plugin therefore treats them like the branches of an `if` /
`else`: when the caret is in one of them, the others are excluded. Excluded branches have red arcs and greyed text.

## The two drawings

The setting "Switch and Match" offers two drawings (user decision):

- **One arc per case** is the default. Arcs fan out from the `switch` line to every case, so the code calls this drawing
  the "fan".
- **One arc per case group** draws a separate arc around each case group or arm, inside one arc around the whole
  `switch`. See "Parallel opening arcs" and "Joints" in `curve-shapes.md`.

One of the two drawings may be removed later. The greying rules at the end of this file apply to both.

## One arc per case

### Where the arcs go

Every arc starts at the line of the `switch` or `match` keyword. In a `switch`, one arc goes to each line that has case
labels. Two labels on the same line share an arc. In a `match`, one arc goes to the first value of each arm.

One more arc, the **outer arc**, goes to the closing `}`. The example therefore has four arcs: three to the cases and
the outer arc.

All arcs have the same limit for how far left they may reach. A short arc is a half circle. Longer arcs reach the limit
and continue as a vertical line, so they lie on top of each other there and look like one shared line.

There are no settings for the details of this drawing (user decision).

### Neutral and conditional parts

Most of each arc is **neutral**, because it says nothing about which case runs. This includes the start, the upper turn,
the vertical line and the whole outer arc (user decision). These parts are a thin, faint solid line in the color of the
`switch` as a whole. `try` and `finally` use the same line style, see "Non-conditional blocks and parts" in
`line-styles.md`.

Draw all neutral parts as a single path. Otherwise the transparent lines would look darker where they overlap.

Only the last turn, which leads into the case, is **conditional**. It is a solid line that grows thicker and stronger
towards the case (user decision). It starts with the width, opacity and color of the neutral line. It ends with the
width of the dots that other branches are drawn with, at full opacity and in the color of the case.

At its start, the turn can still lie on the vertical line of a longer arc. There it must add only the missing opacity,
because otherwise its start would look stronger than the line it comes from.

### States of the cases

The turn into a case has the state of its case group. In a `match`, it has the state of its arm. The state decides the
color: green is active (contains the caret), red is excluded, and blue is undecided. Unlike in other blocks, the caret
on a case label counts as inside its case group, see "Cases and arms" in `branches-and-states.md`.

There is one exception. If the case group that contains the caret has case labels on several lines, each of these lines
has its own state:

- With the caret on `case 'review':`, only `'review'` is green. `'draft'` is red, because the caret stands for a status
  that matched `'review'`.
- With the caret in `notify();`, both `'draft'` and `'review'` are blue, because either of them may have led there.

In both situations `'published'` is red. The complete rule is in "States of the parts" in `curve-shapes.md`.

### A head over several lines

The **head** is the part from the keyword to the closing parenthesis. If it spans several lines, it has its own arc from
the `switch` line to the line with the `)`. The arcs to the cases then start at the line with the `{`.

A **counter arc** connects the two. This is a small arc that bulges to the right, while all others bulge to the left. It
is also used when `)` and `{` are on the same line.

The upper and lower turn of the head's arc have the same radius (user decision). As a result, the head's arc and the
counter arc can meet at a slanted angle instead of horizontally. They still meet without a corner.

The setting for parameter lists and conditions over several lines does not affect this arc: in this drawing, it is
always there. The drawing with one arc per case group has no arc for the head.

### Match arms with values on several lines

An arm can list its values on several lines. Its arc from the `match` line ends at the first value. From there, a line
in the shape of a mirrored S leads down to the line with the last value and the `=>`. This also applies if there are
only two such lines.

The S continues the growing line. It keeps the width and opacity that the line has at its end, and the color of the arm.

### Blocks inside a case

An `if` or a loop inside a case has arcs of its own. They must stay to the right of the arc that passes them on its way
down. This is the arc to the first case of the next case group, or the outer arc if there is no next group.

## Greying of cases

The setting "Greying out cases that are excluded" has two values and applies to both drawings.

**Grey out the case and the code under it** is the default (user decision). Labels and code are decided separately:

- A case label is greyed if that case is excluded.
- The code under a label is greyed only if it cannot be reached. With the caret on `case 'draft':`, the label `'review'`
  is greyed, but `notify();` is not, because `'draft'` falls through into it.
- In a `match`, each line with values is treated like a case label. The `=>` is greyed only together with the result of
  the arm, so it stays readable as long as any value of the arm can match.

**Grey out only the code** never greys case labels, match values or the `=>`. It greys the code of excluded case groups
and the results of excluded arms.

With both values, the statement that ends an excluded case group, such as `break;`, is greyed with the code. The same
applies to the comma after an excluded arm.

## Rejected ideas

These ideas were tried in the prototype. The details are in `switch-match.history.md` and `switch-match.prototype.md`.

- "Rivers": the arcs of a case group flow together into one line that runs next to the group's code.
- Nested arcs that do not share a vertical line, with the arc to the last case outermost.
- A single vertical line with a branch to each case, where every turn has the same small radius.
- A dotted line for the turn into a case.
- Leaving out the outer arc.

## Where to find it in the code

A language adapter reports two blocks (`ArcsBlock`) for a `switch` or `match`:

- The **outer block** reaches from the keyword to the `}` and has a single branch. It is marked with
  `withCases(SWITCH)` or `withCases(MATCH)`.
- The **inner block** lies directly inside and has one branch per case group or arm. Its `caseGroups` flag is set.

Start reading in `CodeBlockArcsHighlighter`:

- `fan()` draws both blocks with one arc per case. Its Javadoc describes the geometry.
- `details()` computes the separate states in the caret's case group.
- `caseText()` applies the greying rules.

The settings are `switchArcs`, `caseGrey` and `caseJoints` in `CodeBlockArcsSettings`. `caseJoints` only affects the
drawing with one arc per case group.

`CodeBlockArcsFanTest` covers the drawing with one arc per case and the greying, with more caret positions than the
examples above. `CodeBlockArcsHighlighterTest` covers the drawing with one arc per case group.
