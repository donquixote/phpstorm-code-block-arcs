# Twig adapter

The Twig adapter finds the blocks in Twig templates (`TwigBlocks`, registered through `TwigArcsLanguage`). It uses only
the Twig syntax tree and ignores the HTML, see "Twig" in `decisions.md`.

## Which tags form blocks

Every Twig tag with an end tag forms a block, such as `{% if %}`, `{% for %}`, `{% block %}` or
`{% set %} ... {% endset %}`. A single tag such as `{% include %}` forms none. A block whose first and last tag are on
the same line gets no arc, as in PHP (user decision). Its tags still match, see `matching-keywords.md`.

`if` is conditional, `for` is a loop, `macro` is a scope like a function, and all other blocks have the kind "other".

Tags that the Twig plugin does not know by name, such as `apply`, `trans` in Drupal or a project's own tags, form
blocks too. The Twig parser pairs any `{% x %}` with a later `{% endx %}`. Inside such a block, `else`, `elseif` and
`plural` start a branch, and any other tag is content. Twig cannot tell whether an unknown tag starts a branch, so
`plural` is listed by name, for Drupal's `{% trans %} ... {% plural n %} ... {% endtrans %}`.

## Tags and conditions

A tag is the whole `{% ... %}`, and the tags are also the matching keywords. Twig has no exit points.

A leading `not` negates the whole condition only if it applies to a single operand. `not a and b` means
`(not a) and b`, so the adapter keeps it as one opaque condition. The other details are in the class Javadoc of
`TwigBlocks`.

Incomplete code, such as an `{% if %}` without `{% endif %}`, is described in `missing-tags.md`.

## Where to find it in the code

The class Javadoc of `TwigBlocks` summarizes the rules and shows the shape of the syntax tree. `toBlock()` handles the
known tags, `genericBlock()` the unknown ones, and `looseTags()` the incomplete code.

To see the syntax tree of a template, add a sample to `TwigBlocksTest` and run
`./gradlew test -Dcodeblockarcs.dumpPsi=true`.

Tests: `TwigBlocksTest` checks what the adapter reports, and `CodeBlockArcsHighlighterTwigTest` runs the engine with
Twig samples. The adapter was ported from Twig Arcs, which had no tests, so the tests were written from its documented
behaviour.
