# Twig adapter: history

- 2026-12-06: ported from Twig Arcs' `walk` / `toBlock` / `collectBlockTags` / `condition` (tag `TWIG_ARCS_FINAL`).
  Twig Arcs had no tests, so the tests are new, written from its documented behaviour.
- Twig Arcs also drew arcs for single-line blocks; here they get none, like PHP (user decision 2026-12-06).
