# Possible future work

## Possible future work

- More languages (Python, Java, ...): new adapter + `codeblockarcs-<lang>.xml` + optional `<depends>`. Indentation
  languages (Python) have no end tag: the end anchor would be the last line of the block.
- JavaScript: `<script>` in HTML / Twig / PHP (injected), Vue / Svelte single-file components, decorator arcs like
  PHP attributes.
- Smarter inference: `isset`/`empty` equivalences, `===`/`!==` of the same operands, `&&`/`||` parts. Keep it
  opaque-equality until there's a real need.
- Ideas from Twig Arcs: keyboard action to jump between matching tags / keywords.
