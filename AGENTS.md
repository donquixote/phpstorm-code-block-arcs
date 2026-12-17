# AGENTS.md: Code Block Arcs (JetBrains plugin, PHP first)

Context for coding agents continuing work on this project. Read this first, then `README.md`.

Repo `github.com/donquixote/phpstorm-code-block-arcs` (git remote `origin`), Marketplace
`plugins.jetbrains.com/plugin/36837-code-block-arcs`; locally `~/projects/phpstorm/plugins/twig-block-tree`. This git
history used to hold **Twig Arcs**, the Twig-only predecessor (never released; repo
`github.com/donquixote/phpstorm-twig-arcs`, git remote `twig-arcs`, left at its state before the split). Code Block
Arcs was developed in an untracked subdirectory `code-arcs/` and replaced Twig Arcs here on 2026-12-04; the last Twig
Arcs state is tagged `TWIG_ARCS_FINAL`. Everything needed to continue is in this file and `spec/`; the Twig Arcs
AGENTS.md (`git show TWIG_ARCS_FINAL:AGENTS.md`) has more design history of the shared painting engine and the Twig
PSI shape.

## What the plugin does (short)

Dotted arcs left of every code block (one per branch: if / elseif / else, try / catch, switch cases, ...), colored
by the caret: green = the caret's branch, red = excluded branches (their text greyed), blue = unknown. Plus matching
keywords / exit points under the caret, condition inference between blocks, and optional styles (function glow and
teeth, class background, double lines for loops). One multi-language plugin: a shared engine
(`CodeBlockArcsHighlighter`) and one adapter per language (PHP, Twig, JavaScript / TypeScript). Written in Java.

## Specification (`spec/`)

The detailed rules and the user's decisions are in `spec/*.md`. Read only the files that concern the task; when
changing behaviour, update the matching file in the same commit. A reference like `see "Glow"` names a heading or a
bold paragraph title: grep `spec/` for it.

- `spec/decisions.md`: general decisions (one plugin for all languages, settings model, Java, no folding), the Twig
  split (Twig Tag Backgrounds is a separate plugin), naming (plugin id, package, repo; never change the id).
- `spec/architecture.md`: engine, painting, caching, horizontal scrolling, settings UI rules, `ArcsBlock` fields;
  list of source and test files.
- `spec/branches-and-states.md`: curves (feature 1), states and greying incl. try / catch / finally (2), condition
  inference (4), caret-sensitive areas (5).
- `spec/matching-keywords.md`: matching keywords and their triggers (3), exit points (6).
- `spec/curve-shapes.md`: tangential joints, counter-arc joints (`}` / `else` on separate lines), parameter lists /
  conditions over several lines (heart), attributes, parallel opening arcs.
- `spec/line-styles.md`: function / method / class arcs, glow, teeth, non-conditional blocks, loops as a double line,
  radius limited by the parent, classes vs functions.
- `spec/class-background.md`: the tint inside class arcs.
- `spec/switch-match.md`: one arc per case (the fan), per-group drawing, greying of cases.
- `spec/missing-tags.md`: open arcs while typing (missing end / stray end tag).
- `spec/adapter-php.md`, `spec/adapter-twig.md`, `spec/adapter-javascript.md`: block detection per language, PSI
  facts, how to dump a PSI tree.
- `spec/prototype.md`: `prototype/index.html`, the browser mockup for trying visual variants (how it works, samples,
  headless screenshots with Playwright, settings of topics without their own prototype file).
- `spec/<topic>.prototype.md` (so far `line-styles`, `curve-shapes`): the prototype's settings and the variants tried
  and rejected for that topic. Keep the plugin's rules in `<topic>.md` and prototype details here; read these only
  when working on the prototype or reconsidering a decision.
- `spec/future-work.md`: ideas not started.
- `spec/history.md`: done log and old status notes.

## Open questions (next session)

None at the moment.

In a fresh yolobox: `sudo apt-get install -y openjdk-21-jdk-headless` (no JDK in the image; run `sudo apt-get update`
first if the package is not found; Node is there for prototype checks).

## Target environment

- PhpStorm **2026.1.4** (build PS-261.26222.71), Linux (Fedora, KDE, Wayland), new UI. Drupal is a main use case
  (Drupal coding standard: `}` and `else {` on separate lines, handled via anchors).
- Build: Gradle 9.9.2 wrapper, IntelliJ Platform Gradle Plugin 2.20.1 (settings plugin), Java toolchain 21,
  `phpstorm("2026.1.4")`, `bundledPlugin("com.jetbrains.php")` + `("com.jetbrains.twig")` + `("JavaScript")`, `testFramework(Platform)` + JUnit 4,
  `sinceBuild = 261`, no `untilBuild`.
- Change notes (`<change-notes>` in `plugin.xml`, the IDE's "What's new"): one entry per released version, newest
  first; a new feature goes into the entry of the next version, never into an already released one.
- Version = git tag (`build.gradle.kts`: `git describe --tags --match "v[0-9]*" --dirty`, `v` stripped). Release:
  tag `vX.Y.Z`, then `buildPlugin`; a zip name with a suffix (`-3-gabc1234`, `-dirty`) is not a release. `v0.1.0` =
  `0c6b388`, the Marketplace upload of 2026-12-04.
- yolobox: the image had no JDK; `sudo apt-get install -y openjdk-21-jdk-headless` made Gradle work. The PhpStorm
  download is cached in `~/.gradle` (shared with Twig Arcs).
