# Line styles

Each kind of construct has its own line style for its arcs. The styles share a few rules, but the differences are
intentional: they let the reader tell the constructs apart at a glance. The colors of the arcs are described in
`branches-and-states.md`. This file also describes how far a nested arc may reach to the left.

## Style per construct

| Construct | Line |
|---|---|
| `if`, `elseif`, `else` | Round dots. The dots of an active branch are larger and closer together. |
| `catch` | Round dots, like an `if`. |
| `try`, `finally` | Thin, faint solid line, see "Non-conditional blocks and parts". |
| Loops | Double line by default, see "Loops as a double line". |
| Functions, methods, closures | Thin solid line. Optionally a glow and teeth, both on the outside (left). |
| Classes | Thin, very faint solid line. Optionally teeth that point inward, towards the methods. |
| `switch`, `match` as a whole | Thin, faint solid line. |
| Cases and arms | Depends on the setting "Switch and Match", see `switch-match.md`. With "One arc per case" (default): a solid line that grows thicker towards the case. With "One arc per case group": round dots. |
| Twig: `if`, and blocks with `else` | Round dots. |
| Twig: `for` | Like a loop. The `else` part of `for ... else` has dots. |
| Twig: `macro` | Like a function. |
| Twig: other blocks, such as `block` | Thin, faint solid line. |

Some arcs follow the style of the branch they belong to:

- The arc of a parameter list or condition over several lines has the style of its branch, see `curve-shapes.md`.
- The arc of PHP attributes above a function or class has the style of the function or class.
- A counter arc between two branches has the style of the block. Between two non-conditional parts, such as `try` and
  `finally`, it is a thin, faint solid line. Next to a `catch`, it has dots.

Dots are used only for branches that run under a condition. All other arcs are solid lines.

## Functions, methods and classes

The arcs of functions, methods, closures and classes are a thin solid line instead of dots (user decision). There are
many of them and they are long, so dotted arcs would draw more attention than the control structures inside them. The
line has the color of the state, like the dots. It is 1px wide, and 1.5px with the caret inside.

Function arcs are drawn at 60% opacity. Class arcs have the same shape but are fainter, at 35% (user decision). There is
no setting for these values (user decision). A Twig macro is drawn like a function.

### Width or opacity

To make a line fainter, lower its opacity and keep it 1px wide. Do not use a width below 1px. At a screen scaling of
100%, a line of 0.5px looks faint, but at 200% it becomes a crisp line in full color. At 150% it is in between, and
along a curve it looks uneven.

## Glow

The glow is a soft shadow in the color of the arc on its outside, to the left. It sets function arcs apart from the
other arcs. It is strongest next to the arc and fades out over one line height.

The setting "Function Arcs: Glow" has three values (user decision):

- **No glow.**
- **Glow on functions**: functions and closures, but not methods. A closure inside a method counts as a function.
- **Glow on functions and methods** is the default, so that users discover the feature. They can switch it off.

Where the glows of two functions overlap, as between two methods, they must not add up. Otherwise the space between the
methods becomes a block of strong color. The stronger of the two glows wins at each point.

The glow can be combined with the teeth.

## Teeth

Teeth are small triangles along a function arc, like the teeth of a shark. Their bases touch each other and form the
arc, so the line itself is not drawn. This includes the counter arcs and horizontal lines of the function. A function on
a single line keeps its line.

The setting "Function Arcs: Teeth" has three values (user decision):

- **No teeth.**
- **Teeth on functions and methods**, including closures. The teeth point to the outside, to the left.
- **Teeth on functions, methods and classes** is the default, so that users discover the feature. On class arcs the
  teeth point inwards, towards the methods.

The teeth have the color and opacity that the line would have.

### Teeth in sharp curves

Long teeth look wrong in a sharp curve, so a tooth is never longer than the radius of the curve where it sits. If it
points into the curve, as on a class arc, it is at most half the radius long (user decision).

The length changes gradually along the arc, so that the teeth next to a sharp curve get longer step by step (user
decision). A shorter tooth is also narrower, and the narrower teeth sit closer together, so the row stays closed (user
decision).

### Room for the teeth

Teeth reach further than the line. A function therefore keeps more distance from the arc of the block around it, by the
length of a tooth. With teeth on classes, the same applies to everything directly inside a class.

## Non-conditional blocks and parts

Blocks and branches that run without a condition have a thin solid line instead of dots (user decision). These are:

- loops, except the `else` part of a `for ... else` in Twig,
- the arc around a whole `switch` or `match`, but not the arcs of its cases,
- `try` and `finally`, but not `catch`,
- the other Twig blocks with a single branch, such as `block` and `embed`.

The line has the same round shape as all other arcs. It differs from a function arc because it is fainter and has no
glow. It is always 1px wide and has an opacity of 30%, or 40% with the caret inside. There is no setting for it (user
decision).

A counter arc between two non-conditional parts, such as `try` and `finally`, is a thin line too. A counter arc next
to a `catch` stays dotted.

## Loops as a double line

The setting "Loops" draws the arc of a loop as a **double line** by default (user decision). These are two thin lines,
1px apart, with the same width and opacity as the single line. The other value, **single line**, draws loops like the
other non-conditional blocks.

The double line sets loops apart from `try`, `finally` and the arc around a `switch`, which always run once. A loop
can run several times or not at all.

A double line is wider than a single line, so the loop and the blocks inside it keep more distance from the arcs next
to them (user decision). Without this, two double lines could touch.

## Radius limited by the parent

The radius of a nested arc is at most the radius of the arc of the branch that contains it (user decision). There is no
setting for it. Without this rule, every arc would reach as far left as it could, so all of them would end up in the
gutter. With the rule and properly indented code, each nested arc stays one indentation step to the right of its
parent's arc.

A parent arc without room has a radius of 0 and is a straight vertical line. It sets no limit for the arcs inside it.

The rule limits how far left an arc may reach, not its shape. Therefore it also applies to counter arcs, heads over
several lines, open arcs and parallel opening arcs.

## Rejected ideas

The details are in `line-styles.history.md` and `line-styles.prototype.md`.

- For function arcs: thin, sparse or faint dots, and dashes.
- For class arcs: square corners, a double line, a color of their own, and short hooks to the side along the arc.
- For the glow: a linear fade, and glows that add up where they overlap.
- For the teeth: dots, rays, and triangles that float next to the arc.
- For non-conditional blocks: a straight bracket instead of the round arc.

## Where to find it in the code

Start reading in `paintCurves()` in `CodeBlockArcsHighlighter`. The enum `Line` lists the kinds of line, and the
constants at the start of the class hold the widths, opacities and sizes. Their comments give the details.

- `curves()` chooses the kind of line for each arc. It also applies the limits for the radius, the double line and the
  teeth.
- `paintGlow()` draws the glow, and `glows()` decides which functions get one.
- `teethShape()` builds the teeth, and `teeth()` decides which blocks get them.
- `doubleLine()` decides which arcs are a double line.

The language adapters mark non-conditional branches with `ArcsBlock.withNonConditional()` or `asNonConditional()`, and
classes with `ArcsBlock.asClass()`. The settings are `glow`, `teeth` and `loopLines` in `CodeBlockArcsSettings`.

The glow is painted with an IDE interface that is marked as experimental. The plugin verifier reports it, which is
expected.

Tests in `CodeBlockArcsHighlighterTest`:

- `testNonConditionalPartsAreThinLines` checks which arcs get which kind of line.
- `testLoopDoubleLineGetsRoom` and `testTeethReplaceTheFunctionLineAndGetRoom` check the extra distance.
- `testNestedRadiusAtMostTheParents` checks the radius limit.

Tests that check arcs switch the glow and the teeth off in `setUp` and restore the defaults in `tearDown`.
`CodeBlockArcsRenderTest` writes images of rendered samples when it runs with `-Dcodeblockarcs.render=<dir>`. Use it to
look at the glow and the teeth.
