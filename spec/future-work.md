# Possible future work

Ideas that have not been started.

- **More languages**, such as Python or Java. Each needs a new adapter, a file `codeblockarcs-<lang>.xml` and an
  optional `<depends>` in `plugin.xml`. Languages that use indentation for blocks, such as Python, have no end tag, so
  the end anchor would be the last line of the block.
- **JavaScript:** code in `<script>` in HTML, Twig or PHP files (injected code), Vue and Svelte files, and arcs for
  decorators like the arcs for PHP attributes.
- **Smarter inference:** equivalences of `isset` and `empty`, `===` and `!==` with the same operands, and the parts of
  `&&` and `||`. Conditions are compared as opaque text for now, which should stay so until there is a real need.
- **The S shape** of a `switch` head for functions and conditions too, instead of the heart. This needs a check with a
  parameter list that is much longer than the body, and with a body that is just `{}`.
- **One drawing for `switch` / `match`:** remove one of the two drawings, see `switch-match.md`.
- **From Twig Arcs:** a keyboard action to jump between matching tags or keywords.
