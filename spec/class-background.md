# Class background

The tint inside class arcs.

## Class background (decided 2026-12-08)

Optional, default on: a faint background inside class arcs that wraps the methods (user idea, replaced the side
hooks). From the middle of the class line to the middle of the closing line, from the class arc to the right edge;
the code on those two lines gets the half-height tint too (user: tried with the code cut out, not taken). Inside
the class arc, its direct SCOPE children (methods, closures) get the regular background inside their own arc
(again half of their first / last line); a class inside a method is tinted again. Doc comments (comment lines
directly above a class / method, no blank line between) get the regular background from their `/` column (the
least indented of their lines) to the right edge, down to the method's arc (user: "doc comments always look better
with white background"). Color: one opaque color key, opacity worked into it (user decision: IntelliJ convention, the
picker shows the real color; nested classes don't get darker): `#a8eeff` at 11% = `#f5fdff` on white, `#2d363a` on
Darcula's `#1e1f22`.
**In the plugin (2026-12-08):** setting `CodeBlockArcsSettings.classBackground` (default on; radio buttons under
"Classes", shown with PHP or JavaScript), color key `CodeBlockArcsColors.CLASS_BACKGROUND` (JBColor default, no
scheme XML). Engine: `curves(editor, state, regions)` collects each class / direct-SCOPE-child arc's left edge
(`Region`: pieces of all branches, without connectors); `classTint` builds an `Area` in pre-order (class: add,
function in a class: subtract, doc comment `Block.docLine` rect: subtract). Painting (verified with `javap` on
PS-261): text area `TextTintPainter` with `CustomHighlighterOrder.BEFORE_BACKGROUND` (the editor fills its default
background, then this, then caret row / selection / highlight backgrounds, which skip the default color; this order
is **experimental API**: verifyPlugin "Compatible, 3 usages of experimental API"; the stable `isForeground()` is
deprecated for removal and would paint after the other backgrounds, so an opaque tint would hide them; the
Marketplace report for 0.2.0 shows the same 3 usages: kept, user decision 2026-12-11, no guard / no translucent
fallback); gutter
`GutterTintPainter` on `TINT_LAYER` 0 (gutter line markers are painted sorted by layer, before icons, folding
markers and line numbers; the gutter's caret row is painted before them, so it is left out of the tint). Test hook
`describeTint` (per line: upper / lower half far right, point left of the first character). Rendering the test
editor into an image (`gutter.paint` / `contentComponent.paint` on a `BufferedImage`, after installing the
painters) works headless for a real look.
