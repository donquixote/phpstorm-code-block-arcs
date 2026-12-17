# General decisions: history

## Twig

The first plan was a separate plugin Twig Arcs. On 2026-11-30 it was decided to handle Twig in Code Block Arcs, and to
move the tag backgrounds into Twig Tag Backgrounds. That plugin was extracted on 2026-12-01. These alternatives were
rejected:

1. Twig Arcs as an adapter that depends on Code Block Arcs. In plugin.xml, a dependency on another plugin has no
   version constraint, and both plugins update independently. Twig Arcs 1.1 with Code Block Arcs 1.3 could break,
   because `ArcsBlock` is a record and every new field changes its constructor. It would need a frozen public API.
2. Two standalone plugins that each contain the engine. Their settings and color pages would be duplicates.
3. An empty Twig plugin that only switches the feature on or helps people find it. The Marketplace requires that a
   plugin "implements features which are related to its major functionality", and forbids metadata "trying to
   manipulate search results" (approval guidelines v1.3). Empty plugins that only bundle other plugins are not covered
   explicitly.

## Naming

- 2026-11-30: The name was decided. The working name was "Code Arcs" (`codearcs`), which was never published.
- A subtitle, "Code Block Arcs: Matching Keyword & Branch Highlighting", was chosen first and dropped because of the
  Marketplace guidelines.
- Rejected names: "Code Arcs", because the name should say "block"; Branch Arcs; Scallop; Cusp; Arced; words for cups,
  bowls or shells, because Twig Bowls had been rejected before and "shell" means a terminal; Menorah, because it is a
  religious and national symbol; Candelabra.
- Repository names with "jetbrains" (a company name) or "intellij" were considered.

## Icon

- 2026-12-07: The icon of Twig Arcs was kept. The distance between the dots of both arcs changed from 5.24 to 5.2. The
  arc is 26.21 long, which is 5 × 5.2421. Fewer or bigger dots and solid lines were compared and not taken.
