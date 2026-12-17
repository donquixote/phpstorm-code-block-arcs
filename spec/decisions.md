# General decisions, Twig split, naming

Product-level decisions from the planning discussion with the user.

## Decisions (from the planning discussion with the user)

- **One multi-language plugin** (not one plugin per language): the painting engine, colors and settings are shared;
  only block detection is per language. Language support is loaded through optional dependencies
  (`<depends optional="true" config-file="codeblockarcs-<lang>.xml">`), so the plugin installs in any IDE that has at
  least one supported language. Hence a generic name and id (the plugin id can never change once published).
- **Twig: handled here** (decided 2026-11-30, see "Twig: decided split" below; first plan was a separate Twig Arcs
  plugin). Twig's extra problem is the parallel HTML tag tree. PHP templates have
  the same interleaving (`<?php if ($x): ?><div class="a"><?php else: ?><div class="b"><?php endif; ?>`), which is
  fine here because only the PHP PSI is used.
- **Matching keywords: yes**, for all parts of a block including `{` and `}` (first planned as "not needed because
  of brace matching"; the user then asked for it, see feature 3 in matching-keywords.md). The adapter decides what to highlight.
- **Condition inference: yes, for every language** (user decision). Generic in the engine; adapters supply
  conditions (`ArcsCondition`: normalized key, negation, range, variables read), block kinds (`ArcsBlock.Kind`) and
  variable writes (`ArcsAssignment`). Known PHP limits: writes through references (`preg_match(..., $m)`), side
  effects of calls in conditions (`$this->isOk()` assumed stable unless `$this->... =` in between).
- **Settings**: everything global except an **on/off toggle per language**. Stored as a map language id → enabled
  (missing = enabled), so new languages or later per-language options don't change the stored format. Colors are
  shared by all languages (one color page). If per-language colors are ever wanted: add keys that fall back to the
  shared ones. Language-specific options (if any) go under that language's toggle, no general per-language system.
- No folding-based approach, no background tinting (see Twig Arcs history). The plugin must not touch folding.
- Written in **Java** (not Kotlin) to avoid Kotlin compiler / platform metadata version mismatches.

## Twig: decided split (2026-11-30)

- **Code Block Arcs handles Twig** like PHP: arcs, branch states, greying, matching tags (Twig: `highlights` = whole
  tags), condition inference (`not` handling as in Twig Arcs' `condition()`, LOOP = `for`, SCOPE = `macro`,
  assignments = `{% set %}`, variables = word tokens of the condition). Twig gets its on/off switch on the settings
  page like PHP. Technically a Twig adapter fits: Twig Arcs also uses only the Twig PSI and ignores the HTML tree.
  To port: Twig Arcs' block detection (`walk` / `toBlock` / `collectBlockTags`, see its AGENTS.md at tag
  `TWIG_ARCS_FINAL` for the Twig PSI shape: else/elseif statements nested, structural tags, ...).
- **The `{% %}` / `{{ }}` / `{# #}` backgrounds** are not part of Code Block Arcs. They become a separate small
  plugin **"Twig Tag Backgrounds"** (id `io.github.donquixote.twigtagbackgrounds`, repo
  `github.com/donquixote/phpstorm-twig-tag-backgrounds`, Marketplace
  `plugins.jetbrains.com/plugin/36828-twig-tag-backgrounds`): only a color page, no settings page, **no dependency** on Code Block Arcs; its description recommends Code Block Arcs for the
  structure visualization in Twig templates. The name "Twig Arcs" (never published) is retired.
- Why (user): people search Marketplace for "Twig" (the plugin's origin: Twig templates had no visual structure);
  each plugin's settings / color page should match its name (a Twig Arcs whose own settings were only backgrounds,
  with the arc settings in Code Block Arcs, was confusing).
- Rejected: (1) Twig Arcs depending on Code Block Arcs as an adapter: plugin dependencies have **no version
  constraints** in plugin.xml and update independently, so Twig Arcs 1.1 + Code Block Arcs 1.3 could break
  (`ArcsBlock` is a record: any new field changes its constructor); would need a frozen public API. (2) Two standalone
  plugins each bundling the engine: duplicate settings / color pages. (3) An empty "switch" or search-landing Twig
  plugin: Marketplace requires that a plugin "implements features which are related to its major functionality" and
  forbids metadata "trying to manipulate search results" (approval guidelines v1.3; empty pack plugins not covered
  explicitly).
- Only one plugin may draw arcs in Twig files: Twig Arcs must not be installed next to a Twig-capable Code Block
  Arcs (the user uninstalls Twig Arcs when switching).

## Naming (decided 2026-11-30)

Display name **"Code Block Arcs"** (user decision; a subtitle "Code Block Arcs: Matching Keyword & Branch
Highlighting" was chosen first and dropped: Marketplace approval guidelines v1.3, 1.2: the name "must be limited to
30 characters" and "must not contain the word Plugin or IntelliJ, or include JetBrains or the name of any JetBrains
product"; best practices: no feature descriptions in the name, tags are search filters, description with SEO keywords
but no keyword stuffing), short name "Code Block Arcs" (settings page, color page, README).
Plugin id `io.github.donquixote.codeblockarcs` (never change it once published), Java package the same, Gradle project
`codeblockarcs`, settings file `codeblockarcs.xml`, color keys `CODE_BLOCK_ARCS_*`, extension point
`io.github.donquixote.codeblockarcs.language`. GitHub repo `donquixote/phpstorm-code-block-arcs` ("phpstorm": the
user's IDE and PHP is the only language so far). Marketplace page `plugins.jetbrains.com/plugin/36837-code-block-arcs`. Formerly "Code Arcs" / `codearcs` (working name, never published).
Rejected: "Code Arcs" (should say "block"), Branch Arcs, Scallop, Cusp, Arced, cup/bowl/shell words (Twig Bowls was
rejected before; "shell" means a terminal), Menorah (religious / national symbol), Candelabra. Repo names with
"jetbrains" (company name) or "intellij" were considered; the Marketplace name must not contain "IntelliJ" / "JetBrains"
/ "Plugin". The plugin icon is Twig Arcs' icon (kept, see history.md).
