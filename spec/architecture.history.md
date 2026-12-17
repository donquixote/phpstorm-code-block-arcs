# Architecture: history

- The engine `CodeBlockArcsHighlighter` was copied from Twig Arcs' `TwigArcsHighlighter` (2026-11-29): painting and
  inference unchanged at first, Twig PSI and tag backgrounds removed.
- 2026-11-30: widening the gutter's left free painters area for deep nesting was removed with its setting. It needed
  `EditorGutterComponentEx.reserveLeftFreePaintersAreaWidth` (internal + experimental API, the only `verifyPlugin`
  problem) and only helps with nested blocks at the same column.
- 2026-12-11: painting skips blocks outside the painted area; before, every paint computed all curves of the file.
- 2026-12-11: the option for horizontal scrolling. Variants compared: `prototype.md`.
