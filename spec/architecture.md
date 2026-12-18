# Architecture

This file describes how the plugin is built: how the parts work together, how the arcs are painted, and the rules for
the settings page. It ends with a list of the source and test files.

The details of each class and method are in their Javadoc. This file gives the overview and the decisions behind it.

## Overview

The plugin has a language-neutral **engine**, `CodeBlockArcsHighlighter`, and one **adapter** per language. The
adapter finds the blocks in a file. The engine does everything else: it computes the states, greys out text,
highlights matching keywords and paints the arcs.

The work runs in these steps:

1. When an editor opens, `CodeBlockArcsEditorListener` checks whether an adapter handles the file. If so, it adds
   listeners for the caret, for changes of the document and for horizontal scrolling. This happens even if the language
   is switched off, so that switching it on works without reopening the editor.
2. After each change of the caret or the document, the engine schedules a computation in the background. A new change
   replaces a computation that has not finished yet.
3. The background computation asks the adapter for the blocks of the file and builds a **model** from them: the blocks
   as a tree, ordered from outside to inside. The model is cached until the document changes. From the model and the
   caret, the engine computes the states of the branches, the matching keywords and the text to grey out.
4. On the UI thread, the engine adds highlighters for the matching keywords and the greyed text, and repaints the
   editor.
5. The arcs themselves are computed during painting, see "Painting".

When a setting changes, `refreshAll()` clears the caches of all editors and starts over.

The plugin can be unloaded and loaded while the IDE runs, when an update is installed without a restart. The IDE does
not tell `CodeBlockArcsEditorListener` about the editors that are open at that moment. So the listeners of each editor
belong to a service that the IDE disposes when it unloads the plugin, and disposing them also removes the painters and
highlighters (`CodeBlockArcsHighlighter.uninstall()`). When the plugin is loaded, a `DynamicPluginListener` adds the
listeners to the open editors. Without this, the old version kept running in the open editors, with classes from its
own class loader, and failed with a `ClassCastException` on the new version's adapters.

## Adapters

An adapter implements `ArcsLanguage` and is registered at the extension point
`io.github.donquixote.codeblockarcs.language`. Each adapter is registered in its own configuration file, which
`plugin.xml` loads only if the IDE has the plugin for that language. See "One plugin for all languages" in
`decisions.md`.

The adapter has an `id()`, which is the key of the language in the settings and must never change. `isApplicable()`
decides whether an editor gets arcs. It runs on the UI thread when the editor opens, so it must be fast and must not
use the syntax tree. `structure()` returns the blocks, the assignments of variables and the comments of a file. It
runs in the background.

Each block is an `ArcsBlock`. It describes a construct in terms that all languages share: its tags, its branches, its
kind for condition inference, and further facts that the topics of the spec need. The Javadoc of `ArcsBlock` documents
every field. The adapters themselves are described in `adapter-php.md`, `adapter-twig.md` and
`adapter-javascript.md`.

## Painting

The arcs are not part of the text. They are painted by highlighters that cover the whole document and draw on their
own:

- `TextPainter` paints the arcs in the text area, and `GutterPainter` the parts in the gutter.
- `AreaProbe` paints nothing. It makes the IDE show its area for drawings by plugins in the gutter, and reports where
  that area starts.
- `TextTintPainter` and `GutterTintPainter` paint the class background, see `class-background.md`.
- `GlowPainter` paints the glow of function arcs, see `line-styles.md`.

All arcs are computed in the coordinates of the editor's content. A negative x means that a point lies in the gutter.

The arcs are computed again for each paint, but only for the blocks that reach into the painted area. This gives the
same result as computing all of them, because an arc depends only on its own lines and on the arc of its parent, and
the parent of a visible block is visible too. Only the horizontal positions of the lines are cached.

Do not use internal APIs of the IDE. Experimental APIs are accepted where they are the only way, as for the order of
painting of the class background and the glow (user decision).

## Horizontal scrolling

When the editor is scrolled to the right, the part of an arc in the text area would scroll away, while the part in the
gutter stays. The setting "Horizontal Scrolling" offers two values (user decision):

- **Arcs stay in place** is the default. The part in the text area scrolls away with the code.
- **Arcs follow the code** draws the arcs again for the visible part of the code, as if the columns that are scrolled
  out did not exist.

The wording should make the two values easy to tell apart, without technical terms. Users can try both.

## Gutter width

The plugin uses the gutter as it is (user decision). With deep nesting at the same column, as in templates with
`<?php` at the start of every line, the arcs get squeezed.

## Settings page

The settings are on the page "Code Block Arcs" under Editor, and the colors on the page "Code Block Arcs" under
Editor | Color Scheme. The user defined these rules for the settings page:

- A choice between several values is a group of radio buttons. Each value has a line that explains what it does.
- A checkbox is only used for a plain on and off that needs no explanation, such as a language.
- An option for some languages only is shown under the heading of that language, or of the languages it applies to.
- The labels must make sense to a user who does not know the history of the design. Avoid terms such as "counter arc"
  or "internal API".

## Rejected ideas

The details are in `architecture.history.md`.

- Widening the gutter's area for plugins when the nesting is deep. It needs an internal API and only helps with nested
  blocks at the same column.

## Files

Main code in `src/main/java/io/github/donquixote/codeblockarcs/`:

- `ArcsLanguage`, `ArcsStructure`, `ArcsBlock`, `ArcsCondition`, `ArcsAssignment`, `ArcsTernary`: the interface between the adapters
  and the engine. `ArcsHeads` helps the adapters find the parentheses of a head over several lines.
- `CodeBlockArcsHighlighter`: the engine. `CodeBlockArcsEditorListener`: the listeners.
- `CodeBlockArcsSettings` and `CodeBlockArcsConfigurable`: the settings and their page.
- `CodeBlockArcsColors` and `CodeBlockArcsColorSettingsPage`: the colors and their page.
- `php/`, `twig/`, `javascript/`: one adapter each. `PhpArcsLanguage`, `TwigArcsLanguage` and `JsArcsLanguage`
  implement `ArcsLanguage`. `PhpBlocks`, `TwigBlocks` and `JsBlocks` find the blocks.

Resources in `src/main/resources/META-INF/`: `plugin.xml`, the configuration files `codeblockarcs-php.xml`,
`codeblockarcs-twig.xml` and `codeblockarcs-javascript.xml`, and `pluginIcon.svg`.

Tests in `src/test/java/io/github/donquixote/codeblockarcs/`:

- `php/PhpBlocksTest`, `twig/TwigBlocksTest`, `javascript/JsBlocksTest`: what each adapter reports for code samples.
- `CodeBlockArcsHighlighterTest`: the engine with PHP samples, such as states, caret areas and arcs.
  `CodeBlockArcsHighlighterTwigTest` and `CodeBlockArcsHighlighterJsTest` do the same with a few Twig and JavaScript
  samples. They are in the engine's package, because its test hooks are package-private.
- Per topic: `CodeBlockArcsShapesTest` and `CodeBlockArcsHeadsTest` (`curve-shapes.md`), `CodeBlockArcsFanTest`
  (`switch-match.md`), `CodeBlockArcsExitsTest` (`exit-points.md`), `CodeBlockArcsTernaryTest`
  (`branches-and-states.md`).
- `CodeBlockArcsRenderTest` writes images of rendered samples when it runs with `-Dcodeblockarcs.render=<dir>`.
- `ExamplesInspectionTest` lists the inspection problems of the exported prototype samples when it runs with
  `-Dcodeblockarcs.inspectExamples=<dir>` (`examples.md`).

The test hooks of the engine start with `describe`, such as `describe()` for the states and `describeCurves()` for the
arcs. They run in a real test editor, so the geometry of the arcs is tested too.
