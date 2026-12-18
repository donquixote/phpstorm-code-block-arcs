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

Arcs left of every code block (one per branch: if / elseif / else, try / catch, switch cases, ...), each construct in
its own line style (dots for if / else, solid lines for functions, loops, ...), colored by the caret: green = the
caret's branch, red = excluded branches (their text greyed), blue = unknown. Plus matching keywords / exit points under
the caret, condition inference between blocks, and optional styles (function glow and teeth, class background, double
lines for loops). One multi-language plugin: a shared engine (`CodeBlockArcsHighlighter`) and one adapter per language
(PHP, Twig, JavaScript / TypeScript). Written in Java.

## Specification (`spec/`)

Read only the files that concern the task. A topic has up to three files:

- `spec/<topic>.md`: exactly what the plugin does now, with the reasons. "(user decision)" / "(user)" means: ask
  before changing it. "Rejected: ..." lists ideas not to suggest again without a new argument.
- `spec/<topic>.history.md`: superseded behaviour, old defaults, and discarded ideas with the reasons. Read it only
  when reconsidering a decision.
- `spec/<topic>.prototype.md`: the prototype's settings for the topic, including rejected variants that can still be
  selected there. Read it only when working on the prototype.

When changing behaviour, update `<topic>.md` in the same commit, so it describes only the new state; what it replaces
and why goes into `<topic>.history.md` (create it if needed). No dates or "before: ..." in `<topic>.md`.

Follow `spec/spec-writing-style.md` when writing or changing these files. All files in `spec/` follow it.

Topics:

- `decisions`: general decisions (one plugin for all languages, settings model, Java, no folding), the Twig split (Twig
  Tag Backgrounds is a separate plugin), naming (never change the plugin id), icon.
- `architecture`: how engine and adapters work together, painting, caching, horizontal scrolling, settings page rules;
  list of source and test files.
- `branches-and-states`: blocks and their arcs, states and greying incl. try / catch / finally, condition inference,
  caret areas.
- `matching-keywords`: matching keywords and braces under the caret, and what triggers them.
- `exit-points`: `return`, `break` etc. highlighted with the keyword or brace of a function, loop or switch.
- `curve-shapes`: tangential joints, counter-arc joints (`}` / `else` on separate lines), parameter lists / conditions
  over several lines (heart), attributes, parallel opening arcs.
- `line-styles`: function / method / class arcs, glow, teeth, non-conditional blocks, loops as a double line, radius
  limited by the parent.
- `class-background`: the tint inside class arcs.
- `switch-match`: one arc per case (the fan), per-group drawing, greying of cases.
- `missing-tags`: open arcs while typing (missing end / stray end tag).
- `adapter-php`, `adapter-twig`, `adapter-javascript`: block detection per language, PSI facts, how to dump a PSI tree.

Other files: `spec/prototype.md` (`prototype/index.html`, the browser mockup for trying visual variants: how it works,
samples, headless screenshots, settings without their own topic file), `spec/examples.md` (rules for the samples' code,
so that the IDE shows no inspection problems in them, and how to check that), `spec/future-work.md` (ideas not started),
`spec/history.md` (project timeline).

## After every commit or tag (user rule)

- Whenever you commit or create a tag, also run `./gradlew buildPlugin`, so that `build/distributions/` has the zip of
  the new state. If another process holds Gradle's lock on `.gradle/`, add
  `--offline --project-cache-dir <a temporary directory>`.
- Whenever you commit, also re-export the files in `examples/`: run `node prototype/export-examples.js`. The directory
  is not tracked by git. It holds the prototype's samples as files to open in the IDE, plus a few files of the user's
  own, such as `php/showcase.php`, which the script does not touch.
- The script overwrites an example only if it is missing or equals a version of its sample from the prototype, now or
  in an earlier commit. A file that matches no version was edited by hand: the script keeps it and lists it. Then ask
  the user, for each such file, whether to copy the edit into the prototype's sample or to overwrite the file
  (`--overwrite <file>`).
- A new sample in the prototype needs an entry in `FILES` in the script. The script stops with a message otherwise.
- Do not push commits or tags. The agent runs isolated in a container (yolobox) and cannot push; the user pushes.
  When there is something to push, name it, e.g. "`git push origin main v0.5.1`".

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
