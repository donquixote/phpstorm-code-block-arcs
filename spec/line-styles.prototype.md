# Line styles: prototype

The prototype's settings for the topics of `line-styles.md`, including rejected variants that can still be selected.
The plugin's rules are in `line-styles.md`, removed variants in `line-styles.history.md`.

## Function, method and class arcs

"Function / method / class arcs → Line style": thin solid line (default, as in the plugin), and the alternatives that
were tried: thin dots, dots (the same as conditional arcs), dashes, sparse dots, faint dots.

## Classes compared to functions

- "Class arcs (vs functions)" (`classLine`): `same as functions` (as in the plugin), and rejected: `corner radius =
  line height` (with horizontal ends), `dashes`, `double line`. The corners are rejected because a class inside a
  function would cross the round arc of the function: a nested arc only keeps to the right of the leftmost point of its
  parent's arc.
- "Class arcs: color" (`classColorMode`): `state colors` (as in the plugin), and rejected: a color of its own, always or
  only when the class is not active.

## Glow

Section "Function glow":

- "On the outside (left) of" (`glowFor`, user request 2026-12-13): `no glow` (default), `only functions`, or
  `functions and methods`. With `only functions`, closures count as functions, also inside a method. Old saved
  settings are converted: `none` becomes "no glow", a color becomes "functions and methods".
- "Color" (`scopeGlow`): `arc color` or `class background color`. The arc color is the color of the branch's
  state, so it changes with the caret. Its opacity next to the arc is 0.25 by default. The class background color is
  opaque at the arc and never changes with the caret.
- "Fade": `soft (squared)` (default), where the opacity is opacity × (1 − d / width)², with d the distance from
  the arc. Or `S-curve (cosine)`, where it is (1 + cos(π · d / width)) / 2. The S-curve is flat at the arc, so the glow
  in the class background color really has the intensity of the class background next to the arc (user request).
- "Width": 1 (default), 1.5 or 2 line heights.

How it is painted:

- `drawGlow` in `drawCurves` draws strokes of growing width, clipped to the left of the arc. It runs in its own pass,
  `glowPass`, before the text. So glow and teeth can be combined.
- A block has one glow along its whole outline. This includes counter arcs, whose concave left side glows too, so
  there is no seam at a joint. It also includes the connectors at the open ends of the outline, so the glow reaches the
  code there.
- Overlapping glows, such as wide glows between two methods, combine by their maximum instead of adding up.
  `paintGlows` collects the glows of a pass and groups those that overlap vertically. Each group is painted on an
  offscreen layer, band by band: the widest band first, each band about 1.5px wide. Each glow's band first erases the
  layer and then paints the band's opacity.
- This is slow in the headless test browser, which renders in software: about 75 ms per render with a width of 1 line
  height, about 150 ms with 2, compared with 3 to 4 ms without glow. The prototype paints the whole document, not only
  the visible lines.
- The `try` arc has no glow for now (user).

## Teeth

Section "Function / class teeth", setting "Function arcs: teeth on the outside (left)":

- `none` (default).
- `dots`: at a distance of `teethOffset` (3.5px) from the arc, every `teethSpacing` (4px), with a size of `teethDot`
  (1.25px).
- `rays`: short ticks pointing outward, with a length of `teethRay` (3px).
- `rays, fading`: the same rays, in full color at the inner end and fading linearly to nothing at the outer end. A
  longer ray, such as 6px, shows the fade better.
- `triangles`, like a shark's teeth. By default (checkbox `teethJaw`, "bases touch and replace the arc line", user),
  they sit on the arc itself, with bases as wide as the spacing plus 0.3px of overlap. They are filled as one path, so
  the overlaps do not get darker. The function's line, connectors and joints are not drawn (`hideLine`): the row of
  triangles is the arc. Without the checkbox, the triangles float at the distance `teethOffset`, with a base as wide as
  the spacing and the tip `teethRay` further out.

How they are placed:

- The teeth run along the function's whole outline (`outlineParts`, `outlineJoints`, built into runs), including the
  connectors at the open ends and the concave side of counter arcs. They have the arc's state color at the opacity of
  function arcs. The code is `drawTeeth` and `flattenRuns` in `drawCurves`.
- Room is reserved for them (user). A function's nesting limit grows by the reach of the teeth (`teethExtent`), both
  from the left edge of the arcs' area and from the parent's arc. The nesting step stays between them, so opposite
  tips are 3px apart.
- In sharp curves, long teeth look wrong (user). So rays and triangles are at most as long as the radius of the curve
  where they sit, and at most half of it on the inside of the curve, where they point towards its center. `flattenRuns`
  keeps the radius and center of its piece for every point; straight pieces have no limit.
- The length changes smoothly (user): from one tooth to the next, it grows by at most 0.5px per pixel along the line
  (`TEETH_GROWTH`, with a forward and a backward pass along each outline). So next to a sharp curve, the teeth get
  longer step by step. The reserved room still counts the full length. The lengths are computed on samples every 0.5px
  along the outline, not only at the teeth.
- A shortened triangle is narrower too, in proportion, so it keeps its shape, but at least 1/4 of its full width (user
  request 2026-12-13). When the bases touch (`teethJaw`), the narrower teeth also sit closer together, so the row stays
  closed and still replaces the line: smaller teeth, and more of them, like at the back of a jaw. Floating triangles
  keep their spacing.

An experiment, kept in the prototype only (user), with defaults that leave the teeth as they were: teeth on the arc of
a parameter list over several lines, or of attributes on their own lines (user). With triangles, the select
`teethLeaves`, "Triangles: on the arc of a parameter list or of attributes", gives them another shape. The base stays
that of the triangle, and the arc's body keeps its triangles. The counter arc below the attributes gets the shape of
the attributes. With small teeth the difference was not strong enough (user), so three sliders shape them:

- `teethCurve`, "Triangles: sides curved inward" (default 0 = straight; 0.5 was used while trying it): the triangles
  get concave sides and look pointier, like thorns. It applies to all triangles, also without leaves or bumps (user:
  one slider; the plugin might later couple the choices). Each side is a quadratic Bézier curve whose control point is
  the middle of the straight side, moved towards the triangle's axis by `teethCurve` × 1/4 of the base. That takes
  `teethCurve` / 3 off the triangle's area.
- `teethLeafHeight`, "Leaves / bumps: height, relative to the triangles" (default 0.75): leaves and bumps are shorter
  than the triangles. The room reserved for the teeth stays that of the triangles.
- `teethFullness`, "Leaves / bumps: fullness" (default 0.5), read by each shape in its own way (user): for leaves, how
  far the sides bulge (the handles of their Bézier curves, from 0.3 to 0.8 of the leaf); for bumps with a head, the
  waist's width relative to the head (0.2 to 0.8); for flat bumps, the width of the top (0 to 0.48 of the base). A
  full leaf's base handle ends no higher than its tip handle, else a short leaf's sides would bend back and forth.

The values of `teethLeaves`:

- `flower leaves, pointed`: the two sides start perpendicular to the curve at the ends of the base, then
  bend towards each other and meet at the tip like an arch. Perpendicular to the curve means its normal at the end of
  the base, not the tooth's normal. On the concave side of a counter arc, two neighbouring leaves then start along the
  same line and bend apart, so they do not overlap, where triangles would. On a convex curve the sides spread outwards
  and overlap the neighbouring leaf a little. Each side is one cubic Bézier curve. The sides meet at 120°. A sharper
  tip would make the sides bend back and forth, because a leaf is wider than it is high.
- `flower leaves, round (half ellipse)`: the same, with a round top instead of a tip.
- `bumps with a head (sides start along the arc)` (user): like a mushroom. Each side starts tangential to the curve at
  the end of the base, goes in to a waist, out to the head's widest point and round over the top; three cubic Bézier
  curves per side, mirrored. In a box of base width 1 and bump height 1: the waist is at 0.3 of the height and as wide
  as the head × the fullness ratio (half at the default), the head is widest at 0.6. A factor f sets both widths (head
  f × 2 wide). The area is linear in f (the heights are fixed), so `bumpScaleFor` gets f for the triangle's area (with
  its curved sides, at the triangle's full height) from two areas computed once per frame (`bumpArea`, the integral of
  x dy along the curves), without searching. f stays between 0.1 and 0.3, so a head is at most 0.6 of the base wide
  and neighbouring heads keep a gap: at 0.75 the heads almost touched and the row looked like a chain. With the
  default height (0.75 of the triangle) the cap applies, so the bumps are lighter than the triangles; a taller bump
  needs a smaller head. On a sharp curve the base follows the curve, so the bump stands rotated and looks skewed,
  though it is symmetric about its axis.
- `bumps with a flat top (tried before)`: the sides start tangential to the curve and rise to a flat top, so that a
  bump does not look like a triangle (user). The top is a straight line of 0.24 × 2 × `teethFullness` (0.24 at the
  default) of the base's width at the full height. Each side is one cubic Bézier curve, an S from the end of the base
  (along the curve) to the end of the top (level), so the sides join the top smoothly. A bump has the same area as the
  triangle (with its curved sides, at the triangle's full height), so that the row has the same weight (user). For
  that, the sides stay low near the base and rise steeply near the top: the handle along the base is longer than the
  one at the top. The area under such a side is linear in the two handle lengths, so the base handle is computed
  directly from the top handle (0.2 of the side's width), without searching. The user first called them pimples. A
  round top was tried first: it looked too much like the triangles. Then a wider flat top with equal handles: heavier
  than the triangles.
- `triangles, as on the body` (default).

Cost: a leaf is two cubic Bézier curves, a bump with a head six, added to the path that already holds all triangles,
and filled with it; its control points come from the samples along the outline, which the triangles need anyway. In
the plugin that would be `Path2D.curveTo` instead of `lineTo`: a little more work for the antialiased fill, nothing
that grows with the file.

Which outline pieces get this shape: `leafOp` in `drawCurves` marks the ops of a run, and `flattenRuns` passes the mark
on to every point. A drawn branch is a parameter list if the next drawn branch is its body (`tg[k + 1].head`), and
attributes if it is the first branch of a declaration with its own attribute arc (`b.attrSplit`). This also applies to
the inward teeth of a class with attributes.

Class arcs (user): the checkbox `classTeeth`, "Class arcs: the same teeth, pointing inward (right)", off by default in
the prototype. It puts the same teeth on the right side of the class's arc, pointing at the class's members, with the
opacity and color of class arcs (`classAlpha`, `classColorMode`). With triangles that replace the line, the class's
line is replaced too. The arcs of the members keep clear of the teeth: their nesting limit grows by `teethExtent`.

## Non-conditional blocks and parts

Section "Non-conditional blocks and parts": `dots (as conditional)` or `thin solid line` (default).

The thin line is 0.75px wide, and 1px with the caret inside. Function arcs are 1px and 1.5px. Its opacity is 40%
(`ncAlpha`), and 60% for function arcs. The user asked for a less intense line, and the opacity was lowered rather than
the width, see "Width or opacity" in `line-styles.md`. A counter arc between two non-conditional parts is a thin solid
line too, while the one from `try` to `catch` stays dotted. The code is `nonCond` and `ncLine` in `drawCurves`.

## Loops as a double line

Setting "Loops" (`loopLines`): `single line (as other non-conditional blocks)` or `double line` (default).

- The double line is two solid lines with the width and opacity of the thin line, `loopGap` (1px by default) apart.
- It is drawn as one wide stroke whose middle is erased on an offscreen layer (`dblStroke`), so it follows every
  shape. The path calls are recorded while `drawCurves` runs. The pieces of a branch are painted together
  (`dblFlush`), so their joints do not get darker.
- The double line needs more room (user). The nesting limit of the loop and of the blocks inside it grows by
  (`ncWidthActive` + `loopGap`) / 2 (`dblExtra`), so double lines that are squeezed together keep the nesting step
  between them.
- Sample "Loops", also in the untracked file `examples/php/loops.php`: kinds of loops, nested loops, loops and
  conditions, headers over several lines, loops around `try`, and loops in a closure.

## Radius limited by the parent

A checkbox under "Curves" (`radiusLimit`), off by default in the prototype. It is also implemented as a nesting limit
(`radii` in `drawCurves`).
