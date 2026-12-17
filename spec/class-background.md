# Class background

The class background is a faint color inside the arc of a class. It fills the space around the methods, while the
methods themselves keep the regular background. So the class level, such as properties and constants, is tinted, and
the methods stand out as areas with the regular background. It was the user's idea, and it is on by default.

```php
class Cart {
  private array $items = [];   // tinted

  /**
   * Adds an item.             // regular background
   */
  public function add($item) { // regular background
    $this->items[] = $item;
  }
}
```

The background exists only where a class has an arc. In a file with a single class, the class has no arc, so it has
no background either. Twig has no classes.

## Where the background goes

The background reaches from the arc of the class to the right edge of the editor. Vertically, it starts in the middle
of the line with the `class` keyword and ends in the middle of the line with the closing `}` (user decision). The code
on these two lines therefore has the background only on one half of its height. Where the arc lies in the gutter, the
background covers that part of the gutter too.

Each method inside the class has the regular background, from its arc to the right edge. It also starts and ends in the
middle of the method's first and last line. The same applies to the PHP attributes above a method, unless the setting
for attributes is "Not part of the arc". See "Attributes" in `curve-shapes.md`.

A doc comment directly above a method has the regular background too (user decision: doc comments look better on the
regular background). This also applies to other comments directly above a method, without an empty line between. The
regular background starts at the least indented line of the comment, so the space to its left stays tinted.

A class inside a method gets the background again, and its methods are cut out again.

## Settings and color

The setting "Classes" offers two values. It is shown if PHP or JavaScript is enabled:

- **Background inside class arcs** is the default.
- **No background** shows only the arc of the class.

The color is a single entry, "Class background (inside class arcs)", on the color scheme page "Code Block Arcs". The
color is opaque, with the faintness worked into its value (user decision). This is the convention in IntelliJ, and the
color picker then shows the real color. A transparent color would also get darker in nested classes. The default is
`#f5fdff` for light themes and `#2d363a` for dark themes.

The background is painted below the IDE's own backgrounds. The line with the caret, a selection and other highlighted
backgrounds are therefore drawn on top of it. In the gutter, the line with the caret is left out of the background,
because the IDE paints the gutter's caret line first.

## Rejected ideas

The details are in `class-background.history.md`.

- Cutting the code out of the half-height background on the first and last line of a class or method.
- Short hooks to the side along the class arc, which the class background replaced.

## Where to find it in the code

Start reading in `classTint()` in `CodeBlockArcsHighlighter`. It builds the area of the background from the outlines of
the classes and their methods, which `curves()` collects as `Region` records. `paintTint()` fills the area.

`TextTintPainter` paints the background in the text area, and `GutterTintPainter` in the gutter. The text area uses an
IDE interface that is marked as experimental, because only it allows painting below the other backgrounds. The plugin
verifier reports it, and the user decided to keep it.

The setting is `classBackground` in `CodeBlockArcsSettings`, and the color is `CodeBlockArcsColors.CLASS_BACKGROUND`.

Tests: `testClassBackground` and `testClassBackgroundSingleClass` in `CodeBlockArcsHighlighterTest`, and
`testClassBackgroundNested` in `CodeBlockArcsHighlighterJsTest`. They use the test hook `describeTint()`, whose Javadoc
explains its output.
