# Line styles: history

Variants that can still be selected in the prototype are in `line-styles.prototype.md`.

## Functions, methods and classes

- 2026-11-29: The thin solid line came into the plugin, after the user asked for another style for the many long
  function arcs. The user did not mind whether it was made fainter by width or by opacity, because both look about
  equally strong: for lines this thin, the eye sees width times contrast. The technical argument decided for opacity,
  see "Width or opacity" in `line-styles.md`.
- 2026-12-08: Class arcs became fainter than function arcs. Before, they were the same.
- These styles for class arcs were tried, rejected and removed from the prototype:
  - Square corners, and corners with smaller radii. The arcs are round so that they stand out from the straight lines
    of the editor. Corners also have a problem in general, which is why the one variant still in the prototype is
    rejected too: a class inside a function would cross the round arc of the function, because a nested arc only keeps
    to the right of the leftmost point of its parent's arc.
  - Short hooks to the side along the class arc (`__|__|__`). The class background replaced them.
  - A `)` or `]` shaped line along a doc comment.
  - Arcs that end between two lines instead of in the middle of the first and last line.

## Glow

- 2026-12-12 in the prototype, 2026-12-13 in the plugin. It started from the wish that `try` and `finally` look like
  ordinary code, for example with a straight bracket instead of an arc. That would have looked like a function arc, so
  the glow was meant to set function arcs apart.
- A linear fade was removed. The user found the squared fade clearly better.
- Overlapping glows used to add up, which made a block of strong color between two methods. Now the stronger one
  wins.
- Each glow used to have 8 bands, which were visible as rings. Now the bands are about 1.5px wide.
- In the gutter, the glow used to be painted after the class background, in `GutterTintPainter`. The class background
  then covered the glow of methods, which a rendered image showed.
- In the prototype, one setting held both "none" and the colors. With the color "class background color" and the
  class background on, methods got no glow. The setting was split into "on what" and "color".

## Teeth

- 2026-12-12 in the prototype, first called "crown", 2026-12-13 in the plugin.
- 2026-12-14: The default changed from functions and methods to functions, methods and classes (user decision).
- 2026-12-13: The prototype setting `teethBase` for the width of a tooth was removed. It only applied to floating
  triangles.

## Non-conditional blocks and parts

- 2026-12-12 in the prototype, 2026-12-13 in the plugin. Before, they had dots like conditional blocks.
- A straight bracket instead of the round arc was tried and rejected (user).
- The prototype's width of 0.75px was not ported, see "Width or opacity" in `line-styles.md`.

## Loops as a double line

- 2026-12-14: The user's idea came into the prototype and the plugin on the same day, as the default. Before, loops
  had a single line like the other non-conditional blocks, which is still available.

## Radius limited by the parent

- The user's idea from 2026-12-12 came into the plugin on 2026-12-13. Before, every nested arc used all the room up to
  the left limit, so all of them reached into the gutter.
