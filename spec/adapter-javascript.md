# JavaScript and TypeScript adapter

The JavaScript adapter finds the blocks in JavaScript and TypeScript files (`JsBlocks`, registered through
`JsArcsLanguage`). It works like the PHP adapter where the languages are alike, see `adapter-php.md`.

## Which files

One adapter handles all JavaScript dialects, with one switch "JavaScript and TypeScript" on the settings page (user
decision). This includes TypeScript, JSX, TSX and Flow. The id in the settings is `javascript`.

The adapter only handles files whose own language is a JavaScript dialect. JavaScript inside `<script>` in HTML, Twig
or PHP files gets no arcs, and neither do Vue or Svelte files (user decision for the first version).

## Which constructs get an arc

- `if` / `else if` / `else` as one conditional block, and the loops `for`, `for ... in`, `for ... of`, `while` and
  `do ... while`.
- `try` / `catch` / `finally`, and `switch` as two blocks, as in PHP.
- Every function with a `{ }` body: declarations, methods, function expressions and arrow functions (user decision).
  `x => x * 2` has no body and gets no arc.
- Classes, interfaces and enums, but only if the file has more than one, as in PHP (user decision).

These get no arc: bodies without braces, object literals, TypeScript namespaces and modules, and labeled statements.
A block on a single line is reported, but the engine draws no arc for it, see `branches-and-states.md`. Decorators get no arc of their own, so the PHP setting for attributes does not apply.

A function or class starts at its first modifier, such as `export async function` or `private m()`. Decorators and
code before the function on its line, such as `const f = ` or `xs.map(`, are not part of it. An arrow function starts
at its parameters.

A method has no `function` keyword, so its name is the keyword that triggers the matching keywords and exit points.
For an arrow function, it is the `=>`.

## Working with the JavaScript syntax tree

The JavaScript plugin is bundled with PhpStorm. Its plugin id is `JavaScript`, which is also the name in
`bundledPlugin("JavaScript")` in Gradle. Its PSI classes (the classes of the IDE's syntax tree) are in
`plugins/javascript-plugin/lib/javascript-plugin-frontend.jar`. There are no sources, so use `javap` to see the
signatures.

The tests in `JsBlocksTest` confirm these facts:

- `else if` is an else branch that is itself a `JSIfStatement`. The `else` keyword is a direct child of the outer `if`.
- The loops are `JSLoopStatement`, except `do ... while`, which is `JSDoWhileStatement`. The keyword is the first leaf.
- The `finally` keyword and its block are direct children of `JSTryStatement`.
- The braces of a `switch` are direct children of `JSSwitchStatement`. A case group ends at the last direct statement
  of a `JSCaseClause` if that is a `break`, `continue`, `return` or `throw`.
- Functions are `JSFunction`, with the body in `getBlock()`. Classes, interfaces and enums are `JSClass`. The braces
  of an interface are in its `TypeScriptObjectType` child.
- Decorators are `ES6Decorator` elements in the `JSAttributeList`.

To see the syntax tree of a construct, add a sample to `JsBlocksTest` and run
`./gradlew test -Dcodeblockarcs.dumpPsi=true`.

## Where to find it in the code

The class Javadoc of `JsBlocks` summarizes the rules, including the tags, the conditions and the assignments.
`toBlocks()` decides which method handles a construct. Incomplete code is handled by `strayBlock()`, see
`missing-tags.md`.

`JsBlocksTest` checks what the adapter reports for code samples, and `CodeBlockArcsHighlighterJsTest` runs the engine
with JavaScript samples.
