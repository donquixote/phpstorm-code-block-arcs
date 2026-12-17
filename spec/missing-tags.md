# Missing tags

While the user types, a block is often incomplete. An `if (...) {` may not have its `}` yet, or a `{% if %}` its
`{% endif %}`. The other way round, an end tag such as `}`, `endif;` or `{% endif %}` may be left over after a deletion.
The plugin still draws an arc for such a block, which is open on the side of the missing tag (user idea).

A **tag** is the part of the code that starts or ends a branch, for example `if ($a) {` or the final `}`. See
`branches-and-states.md`.

## Missing end

```php
if ($a) {
  foo();
} else {
  bar();
```

The arc of the last branch starts as usual. It then runs down as a vertical line to the bottom of the line where the
content of the block ends, here the line with `bar();`. It stays open there, without a turn back to the code.

The caret at the end of this content is still inside the block. Nothing marks the end, so there is no matching keyword
for it either.

## Missing start

```php
function f() {
  foo();
}
bar();
}
```

The second `}` closes nothing. Its arc is the mirror image of a missing end. It comes down as a vertical line and
turns into the `}`. The line starts at the top of the first line of code in the block or file around it, here the line
with `function f() {`. A second stray
end tag starts below the first one.

The arc of a stray end tag has dots, because it is not known what kind of block it ends. The stray tag is its only
matching keyword.

## Which block is open

The language plugins of the IDE decide which tags belong together. The plugin follows their decision, so the result
differs between the languages:

- In PHP, an inner block takes the `}` that was meant for the block around it. The outer block is then the open one.
  A missing end keyword of the alternative syntax, such as `endif;`, also gives an open end.
- In JavaScript, both the inner and the outer block are open.
- In Twig, an opening tag without its end tag is open up to the next tag of the block around it, for example up to
  `{% endblock %}`. An end tag without its opening tag reaches up to the previous tag of the block around it.

A `switch` or `match` without its `}` gets no arc in PHP.

In Twig, an unclosed opening tag counts only if the tag always needs an end tag. A `{% trans %}` without
`{% endtrans %}`, for example, counts. A `{% block title 'Title' %}` does not, because a `block` tag with a value has
no end tag.

## Where to find it in the code

The language adapters report an incomplete block as a normal `ArcsBlock` with an empty placeholder in place of the
missing tag. `withOpen()` marks it with the fields `openStart` or `openEnd`. The placeholder is not a tag for the caret
and does not count when the arcs of the block are aligned.

- `outlineOpen()` in `CodeBlockArcsHighlighter` draws the open arcs.
- PHP: `strayBlock()` and `contentEnd()` in `PhpBlocks`.
- JavaScript: `strayBlock()` and `contentEnd()` in `JsBlocks`.
- Twig: `looseTags()` in `TwigBlocks`. Its class Javadoc describes how the Twig parser handles tags without a partner.
  The tags that always need an end tag are in `NEEDS_END` and `NEEDS_END_NAMES`.

Tests:

- `testCurvesMissingEnd`, `testCurvesMissingStart` and `testMissingEndIsNoTag` in `CodeBlockArcsHighlighterTest`. The
  test hook `describeCurveEnds()` tells whether each end of an arc turns or stays open.
- `testMissing...` and `testStray...` in `PhpBlocksTest`, `TwigBlocksTest` and `JsBlocksTest`.
- `testMissingEndTag` in `CodeBlockArcsHighlighterTwigTest`.
