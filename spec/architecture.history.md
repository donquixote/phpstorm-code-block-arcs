# Architecture: history

- 2026-11-29: The engine `CodeBlockArcsHighlighter` was copied from `TwigArcsHighlighter` in Twig Arcs. Painting and
  inference stayed the same at first. The Twig syntax tree and the tag backgrounds were removed.
- 2026-11-30: A setting that widened the gutter's area for plugins was removed. It was meant for deep nesting, but it
  needed `EditorGutterComponentEx.reserveLeftFreePaintersAreaWidth`, an internal and experimental API, and was the only
  problem that the plugin verifier reported. It also only helped with nested blocks at the same column.
- 2026-12-11: Painting skips the blocks outside the painted area. Before, every paint computed all arcs of the file.
- 2026-12-11: The setting for horizontal scrolling was added. The variants that were compared are in `prototype.md`.
