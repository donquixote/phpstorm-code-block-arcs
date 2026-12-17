# General decisions, Twig, naming: history

## Twig

The first plan was a separate Twig Arcs plugin; decided 2026-11-30 to handle Twig here, with the backgrounds in Twig Tag
Backgrounds (extracted 2026-12-01). Rejected:

1. Twig Arcs depending on Code Block Arcs as an adapter: plugin dependencies have **no version constraints** in
   plugin.xml and update independently, so Twig Arcs 1.1 + Code Block Arcs 1.3 could break (`ArcsBlock` is a record: any
   new field changes its constructor); would need a frozen public API.
2. Two standalone plugins each bundling the engine: duplicate settings / color pages.
3. An empty "switch" or search-landing Twig plugin: Marketplace requires that a plugin "implements features which are
   related to its major functionality" and forbids metadata "trying to manipulate search results" (approval guidelines
   v1.3; empty pack plugins not covered explicitly).

## Naming

- Decided 2026-11-30. Formerly "Code Arcs" / `codearcs` (working name, never published).
- A subtitle "Code Block Arcs: Matching Keyword & Branch Highlighting" was chosen first and dropped because of the
  Marketplace guidelines.
- Rejected names: "Code Arcs" (should say "block"), Branch Arcs, Scallop, Cusp, Arced, cup/bowl/shell words (Twig Bowls
  was rejected before; "shell" means a terminal), Menorah (religious / national symbol), Candelabra.
- Repo names with "jetbrains" (company name) or "intellij" were considered.

## Icon

- 2026-12-07: kept. Both arcs' dot spacing 5.24 → 5.2 (arc length 26.21 = 5 × 5.2421). Variants compared and not taken:
  fewer / bigger dots, solid lines.
