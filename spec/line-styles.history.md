# Line styles: history

Superseded and discarded ideas for the topics of `line-styles.md`. Rejected variants that can still be selected in the
prototype are in `line-styles.prototype.md`.

## Functions, methods, classes

- 2026-11-29: the thin solid line came into the plugin, after the user asked for an alternative style for the many
  long function arcs. Width or opacity: the user didn't mind which, since perceived weight is about the same (below
  acuity, width × contrast is what counts); the technical argument (screen scaling) decided for opacity.
- 2026-12-08: class arcs became fainter than function arcs (before: the same).
- Tried for class arcs, rejected and removed from the prototype:
  - square corners, and corners with smaller radii: the arcs' curves were added to stand out from the editor's
    straight lines. Corners in general (one variant is still in the prototype): a class inside a function would cross
    the function's round curve, since a nested curve only keeps right of its parent's *leftmost* x;
  - side hooks (`__|__|__` along the class arc): replaced by the class background;
  - a `)` / `]` curve along a doc comment;
  - arcs ending between lines instead of in the middle of the first / last line.

## Glow

- 2026-12-12 prototype, 2026-12-13 plugin. It started from the wish that try / finally look like ordinary code (idea:
  a straight bracket instead of a bulge), which would clash with function arcs; the glow was to set those apart.
- Linear fade: removed, the squared one is clearly better (user).
- Adding overlapping glows up: gave a saturated block between two methods; now their maximum.
- 8 bands per glow: visible as rings; now bands of about 1.5px.
- Painted after the class background in the gutter (`GutterTintPainter`): the class background covered the glow of
  methods (seen in a render).
- Prototype: one setting with `none` and the colors, where methods got no glow with `class background color` while
  class backgrounds were on; split into "on what" and "color".

## Teeth

- 2026-12-12 prototype (first called "crown"), 2026-12-13 plugin.
- Default until 2026-12-14: functions and methods only; now classes too (user decision).
- Prototype setting `teethBase` (base width), removed 2026-12-13: it only applied to floating triangles.

## Non-conditional blocks and parts

- 2026-12-12 prototype, 2026-12-13 plugin. Before: dots like conditional blocks.
- A straight bracket instead of the round curve: tried and rejected (user).
- The prototype's sub-pixel 0.75px was not ported (see "Width or opacity" in `line-styles.md`).

## Loops as a double line

- User idea 2026-12-14, same day in prototype and plugin and made the default. Before: a single line like the other
  non-conditional blocks (still available).

## Radius limited by the parent

- User idea 2026-12-12, in the plugin 2026-12-13. Before: every nested arc used all the room up to the left limit, so
  they all reached into the gutter.
