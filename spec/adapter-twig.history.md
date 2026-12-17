# Twig adapter: history

- 2026-12-06: The adapter was ported from Twig Arcs (tag `TWIG_ARCS_FINAL`), from its methods `walk`, `toBlock`,
  `collectBlockTags` and `condition`. Twig Arcs had no tests, so the tests were written new, from its documented
  behaviour.
- 2026-12-06: Twig Arcs drew arcs for blocks on a single line. Here they get none, as in PHP (user decision).
