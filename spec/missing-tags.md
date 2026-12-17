# Missing tags

Open arcs for unclosed blocks and stray end tags.

## Missing tags (user idea 2026-12-06, in the plugin)

While typing, a block often lacks its end (`if (...) {` without `}`, `{% if %}` without `{% endif %}`) or there is a
stray end tag (`}`, `endif;`, `{% endif %}`). Instead of no arc: **missing end** = the last branch's curve has its
top quarter circle and then a vertical line down to the bottom of the line where the block's content ends, open
there (no closing quarter, no connector); **missing start** = the mirror image, from the top of the line where the
enclosing content starts down to the stray tag. `ArcsBlock.openStart` / `openEnd` (`withOpen(...)`): the missing tag
is an empty placeholder tag (anchor = its offset) that has no tag area (the caret there is not "on" a tag, no matching
highlight; highlights contain only the real tags) and doesn't count for the block's alignment (`blockX`). Engine:
`outlineOpen`, `y0`/`y1` extended by half a line. Test hook `describeCurveEnds` ("turn" / "open" per end).
PHP: the parser keeps an unclosed construct (body `{` without `}`, error element "Expected: }"; alternative syntax
without `endif`) and lets it run to the end of the file; when nested, the inner block takes the outer block's `}`, so
the outer one is the open one. Placeholder at the end of its content (`contentEnd`, trailing whitespace trimmed). Not
for switch / match (still no arc). Stray `}` / `endif` = a leaf directly in a `GroupStatement` that it doesn't close
(`strayBlock`); from the first code of the group statement (after `<?php`) or after the previous stray end tag.
Twig: the parser builds no statement without an end tag: opening, else and elseif tags become loose children of the
enclosing statement (`looseTags`). Only tags that always need an end count (`NEEDS_END`, `NEEDS_END_NAMES`;
`{% block name %}` only without a value): an unclosed `{% trans %}` looks like a single tag otherwise. Loose tags pair
within a segment of the parent (between its own tags); a loose `{% endx %}` closes a loose `{% x %}` (the parser gives
up on a block containing a stray end tag, e.g. `{% block %}…{% endif %}…{% endblock %}`), any other `{% end… %}` is
stray (open start from the first content of the segment).
