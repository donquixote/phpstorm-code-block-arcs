# Possible future work

- More languages (Python, Java, ...): new adapter + `codeblockarcs-<lang>.xml` + optional `<depends>`. Indentation
  languages (Python) have no end tag: the end anchor would be the last line of the block.
- JavaScript: `<script>` in HTML / Twig / PHP (injected), Vue / Svelte single-file components, decorator arcs like
  PHP attributes.
- Smarter inference: `isset`/`empty` equivalences, `===`/`!==` of the same operands, `&&`/`||` parts. Keep it
  opaque-equality until there's a real need.
- The S curve of a switch's head instead of the heart for functions / conditions too (check a parameter list much
  longer than the body, and a body that is just `{}`).
- Remove one of the two switch / match drawings (see `switch-match.md`).
- Ideas from Twig Arcs: keyboard action to jump between matching tags / keywords.
