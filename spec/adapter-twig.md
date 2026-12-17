# Twig adapter (`twig/TwigBlocks.java`)

Tests: `TwigBlocksTest` (detection), `CodeBlockArcsHighlighterTwigTest` (engine with Twig samples). Only the Twig PSI
(`getViewProvider().getPsi(TwigLanguage.INSTANCE)`) is used. PSI shape: `IF_STATEMENT`: `IF_TAG`, content,
`ELSEIF_STATEMENT` (`ELSEIF_TAG`, content, and the *following* elseif / else statements nested inside it),
`ELSE_STATEMENT`, `ENDIF_TAG`; `for ... else` the same; other statements: opening tag, content, structural end tag. A
block = an element whose first child is a tag (composite starting with `STATEMENT_BLOCK_START`) and that ends with a
structural end tag (`TwigTag.isStructural()`, name `end...`); no end tag (incomplete code: see missing-tags.md).
**Tags the Twig plugin doesn't know by name** (`apply`, `cache`, `guard`, Drupal `trans`, project tags): the Twig
parser pairs any `{% x %}` with a later `{% endx %}` into a generic `TWIG_STATEMENT` (debug name `TWIG_STATEMENT_TAG`)
with the in-between tags as children (generic `TAG` type, or `ELSE_TAG`); `genericBlock()` makes a block of it. Branch
tags inside: `else` / `elseif` and the names in `MIDDLE_TAGS` (`plural`); other tags inside are content (can't tell a
branch tag from a single tag without the tag's PHP token parser). An unpaired unknown tag is a single `TAG`. Tags =
whole `{% %}` tags = highlights; anchors = tag starts; `fallsThrough` null (also `for ... else`: exclusive). Kinds:
`IF_STATEMENT` CONDITIONAL (an if / elseif without condition → OTHER), `FOR_STATEMENT` LOOP, `MACRO_STATEMENT` SCOPE,
rest OTHER (`block`, `embed`, `set ... endset`, `with`, ...). Conditions: text after the tag name up to `%}`,
whitespace-normalized, outer parentheses removed, `not X` a negation only if X is a single operand; variables = all
word tokens (incl. `and`, `is`: harmless). Assignments: `SET_TAG`, `{% set a, b = ... %}` gives both. Comments:
`COMMENT_BLOCK`. Single-line blocks (first and last tag on one line) get no arc, like PHP (user decision). Settings id
`twig`, file type `TwigFileType`.
