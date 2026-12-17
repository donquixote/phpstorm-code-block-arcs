# General decisions, Twig split, naming

Product-level decisions from the planning discussion with the user.

## Decisions (from the planning discussion with the user)

- **One multi-language plugin** (not one plugin per language): the painting engine, colors and settings are shared;
  only block detection is per language. Language support is loaded through optional dependencies
  (`<depends optional="true" config-file="codeblockarcs-<lang>.xml">`), so the plugin installs in any IDE that has at
  least one supported language. Hence a generic name and id (the plugin id can never change once published).
- **Twig: handled here** (see "Twig" below). Twig's extra problem is the parallel HTML tag tree. PHP templates have
  the same interleaving (`<?php if ($x): ?><div class="a"><?php else: ?><div class="b"><?php endif; ?>`), which is
  fine here because only the PHP PSI is used.
- **Matching keywords: yes**, for all parts of a block including `{` and `}` (see `matching-keywords.md`). The adapter
  decides what to highlight.
- **Condition inference: yes, for every language** (user decision). Generic in the engine; adapters supply
  conditions (`ArcsCondition`: normalized key, negation, range, variables read), block kinds (`ArcsBlock.Kind`) and
  variable writes (`ArcsAssignment`). Known PHP limits: writes through references (`preg_match(..., $m)`), side
  effects of calls in conditions (`$this->isOk()` assumed stable unless `$this->... =` in between).
- **Settings**: everything global except an **on/off toggle per language**. Stored as a map language id → enabled
  (missing = enabled), so new languages or later per-language options don't change the stored format. Colors are
  shared by all languages (one color page). If per-language colors are ever wanted: add keys that fall back to the
  shared ones. Language-specific options (if any) go under that language's toggle, no general per-language system.
- No folding-based approach (the plugin must not touch folding), no background tinting of blocks (rejected in Twig
  Arcs); the only background is the optional one of classes (`class-background.md`).
- Written in **Java** (not Kotlin) to avoid Kotlin compiler / platform metadata version mismatches.

## Twig

- **Code Block Arcs handles Twig** like PHP: arcs, branch states, greying, matching tags (Twig: `highlights` = whole
  tags), condition inference (LOOP = `for`, SCOPE = `macro`,
  assignments = `{% set %}`, variables = word tokens of the condition). Twig gets its on/off switch on the settings
  page like PHP. Only the Twig PSI is used, the HTML tree is ignored. See `adapter-twig.md`.
- **The `{% %}` / `{{ }}` / `{# #}` backgrounds** are not part of Code Block Arcs: don't add them here. They are a
  separate small plugin **"Twig Tag Backgrounds"** (id `io.github.donquixote.twigtagbackgrounds`, repo
  `github.com/donquixote/phpstorm-twig-tag-backgrounds`, Marketplace
  `plugins.jetbrains.com/plugin/36828-twig-tag-backgrounds`): only a color page, no settings page, **no dependency**
  on Code Block Arcs; its description recommends Code Block Arcs for the structure visualization in Twig templates.
  The name "Twig Arcs" (never published) is retired.
- Why (user): people search Marketplace for "Twig" (the plugin's origin: Twig templates had no visual structure);
  each plugin's settings / color page should match its name (a Twig Arcs whose own settings were only backgrounds,
  with the arc settings in Code Block Arcs, was confusing).
- Rejected (reasons in `decisions.history.md`): a separate Twig Arcs plugin depending on this one, two standalone
  plugins each bundling the engine, an empty Twig plugin only to be found in searches.
- Only one plugin may draw arcs in Twig files: Twig Arcs must not be installed next to a Twig-capable Code Block
  Arcs (the user uninstalls Twig Arcs when switching).

## Naming

Display name **"Code Block Arcs"** (user decision), also on the settings page, the color page and in the README. No
subtitle: Marketplace approval guidelines v1.3, 1.2: the name "must be limited to
30 characters" and "must not contain the word Plugin or IntelliJ, or include JetBrains or the name of any JetBrains
product". Best practices: no feature descriptions in the name, tags are search filters, description with SEO keywords
but no keyword stuffing.
Plugin id `io.github.donquixote.codeblockarcs` (never change it once published), Java package the same, Gradle project
`codeblockarcs`, settings file `codeblockarcs.xml`, color keys `CODE_BLOCK_ARCS_*`, extension point
`io.github.donquixote.codeblockarcs.language`. GitHub repo `donquixote/phpstorm-code-block-arcs` ("phpstorm": the
user's IDE; PHP was the first language). Marketplace page `plugins.jetbrains.com/plugin/36837-code-block-arcs`.

Icon: Twig Arcs' icon, it fits every language (user decision). `pluginIcon.svg` is also used on dark themes; the IDE
knows only it and `pluginIcon_dark.svg`, no per-size icons. Dot spacing 5.2: at 5.24 renderers drop the arc's last dot,
which then sits 0.01 before the arc's end.
