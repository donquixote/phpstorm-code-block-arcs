# General decisions

This file collects the decisions about the plugin as a product: what it covers, how its settings are organized, what
it is called, and what it deliberately does not do. All of them were made by the user in the planning discussions.

## One plugin for all languages

Code Block Arcs is one plugin for all languages, not one plugin per language. The drawing, the colors and the settings
are shared. Only the detection of blocks is different for each language, in one **adapter** per language.

Each adapter is loaded only if the IDE has the plugin for its language. `plugin.xml` declares these plugins as optional
dependencies, with one extra configuration file per language (`codeblockarcs-php.xml` and so on). The plugin can
therefore be installed in any JetBrains IDE that supports at least one of the languages.

Every feature works in every language where it makes sense, including the matching keywords and the condition
inference. The engine implements each feature once. The adapter only supplies the facts about the code, such as the
blocks, the conditions and the assignments of variables.

## Twig

Code Block Arcs handles Twig templates in the same way as PHP. Only the Twig syntax tree of a template is used, and
the HTML in it is ignored. Twig blocks and HTML elements may therefore interleave, for example
`{% if a %}<div class="a">{% else %}<div class="b">{% endif %}` on separate lines. PHP templates have the same problem
with the alternative syntax, and the PHP adapter solves it in the same way.

The backgrounds of the Twig tags `{% %}`, `{{ }}` and `{# #}` are not part of this plugin. Do not add them here. They
are in a separate small plugin, **Twig Tag Backgrounds**:

- id `io.github.donquixote.twigtagbackgrounds`
- repository `github.com/donquixote/phpstorm-twig-tag-backgrounds`
- Marketplace `plugins.jetbrains.com/plugin/36828-twig-tag-backgrounds`

That plugin has only a color page and no settings page. It does not depend on Code Block Arcs, but its description
recommends it for the structure of Twig templates.

There are two reasons for the separate plugin. People search the Marketplace for "Twig", so a plugin with Twig in its
name helps them find the backgrounds. And each plugin's settings and color pages should match its name.

This plugin started as **Twig Arcs**, which was never published. The name is retired. Twig Arcs must not be installed
together with Code Block Arcs, because both would draw arcs in Twig files.

## Settings

The settings are global, with one exception: each language can be switched off. The languages are stored as a map from
the language id to "enabled", where a missing entry means enabled. New languages and later options per language
therefore don't change the stored format.

An option that only concerns some languages is shown under its own heading, and only if one of these languages is
enabled. An example is the heading "PHP" with the option for attributes. There is no general system of options per
language.

All languages share the colors, on one color page. If colors per language are ever wanted, add color keys that fall
back to the shared ones.

## What the plugin does not do

- It does not use or change code folding.
- It does not tint the background of blocks. This was rejected in Twig Arcs. The only background is the optional one
  inside classes, see `class-background.md`.

## Java

The plugin is written in Java, not in Kotlin. Kotlin can cause conflicts between the version of the Kotlin compiler and
the Kotlin metadata that the IDE expects.

## Naming

The plugin is called **Code Block Arcs**, without a subtitle. The same name is used on the settings page, on the color
page and in the README.

The Marketplace guidelines limit the name to 30 characters. It must not contain the word "Plugin" or "IntelliJ", and
not the name of JetBrains or of a JetBrains product. They also recommend not to describe features in the name. A
description with good search words is fine, but not a list of keywords.

The technical names:

- Plugin id `io.github.donquixote.codeblockarcs`. Never change it, because the Marketplace identifies the plugin by it.
- The Java package has the same name. The Gradle project is `codeblockarcs`, and the settings are stored in
  `codeblockarcs.xml`.
- Color keys start with `CODE_BLOCK_ARCS_`. The extension point for the adapters is
  `io.github.donquixote.codeblockarcs.language`.
- GitHub repository `donquixote/phpstorm-code-block-arcs`. It says "phpstorm" because that is the user's IDE and PHP
  was the first language.
- Marketplace page `plugins.jetbrains.com/plugin/36837-code-block-arcs`.

## Icon

The icon is the one of Twig Arcs, because it fits every language. `pluginIcon.svg` is also used for dark themes. The IDE
only knows this file and `pluginIcon_dark.svg`, not icons for different sizes.

The dots in the icon are 5.2 units apart. With 5.24, some renderers leave out the last dot of an arc, because it lies
0.01 units before the arc's end.

## Rejected ideas

The details are in `decisions.history.md`.

- A Twig Arcs plugin that depends on Code Block Arcs. The two plugins would update independently, and plugin.xml cannot
  require a version of the other plugin.
- Two plugins that each contain the whole engine. Their settings and color pages would be duplicates.
- An empty Twig plugin that only exists to be found in searches. The Marketplace guidelines forbid it.
- A subtitle in the name, such as "Matching Keyword & Branch Highlighting".
