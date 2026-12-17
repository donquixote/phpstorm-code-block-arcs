# JavaScript / TypeScript adapter

## JavaScript / TypeScript adapter (`javascript/JsBlocks.java`, 2026-12-07)

User decisions (2026-12-07): **every function with a `{ }` body** gets an arc (declarations, methods, function
expressions, arrow functions / callbacks; `x => x * 2` has no body → none); **TypeScript in the same adapter, one
settings switch** "JavaScript and TypeScript" (id `javascript`; all `JSLanguageDialect`s: JS, TS, JSX, TSX, also
Flow etc.); **no `<script>`** in HTML / Twig / PHP (injected JS; only files whose own language is a JS dialect, so
no Vue / Svelte either); **classes as in PHP**: only when the file has more than one (`JSClass`: class declarations,
class expressions, TS interfaces and enums, counted when they have braces).
Plugin dependency id `JavaScript` (bundled in PhpStorm; optional `<depends>` → `codeblockarcs-javascript.xml`),
Gradle `bundledPlugin("JavaScript")`. PSI classes are in `plugins/javascript-plugin/lib/javascript-plugin-frontend.jar`
(no sources there; `javap` for signatures, `-Dcodeblockarcs.dumpPsi=true` with `JsBlocksTest` for trees).
Blocks: `JSIfStatement` (`else if` = an else branch that is a `JSIfStatement`: flattened into one chain, keywords
`else` + `if`; the `else` keyword is a direct child of the outer if), loops (`JSLoopStatement`: for / for-in / for-of /
while, `JSDoWhileStatement`; keyword = first leaf) LOOP, `JSTryStatement` like PHP (`finally` keyword and block are
direct children of the try), `JSSwitchStatement` outer + inner case-group block like PHP (braces direct children of
the switch; terminator = last direct `JSStatement` of a `JSCaseClause` being break / continue / return / throw),
`JSFunction` with `getBlock()` and `JSClass` SCOPE. Declaration tags start at the first code leaf of the element
outside decorators (`ES6Decorator` in the `JSAttributeList`): `export async function`, `static m()`, `private m()`;
an arrow function starts at its parameters (`async (x) => {`, `x => {`); `const f = ` / `xs.map(` are not part of the
tag (like PHP's `$f = static function`). Decorators get no arc of their own (PHP's attribute setting does not apply).
An interface's braces are in its `TypeScriptObjectType` child. Highlights: keywords (`function`, `class`,
`interface`, `enum`, `=>`), braces, `else` + `if`, `case` / `default`, terminators.
Conditions: `!` (`JSPrefixExpression` with `EXCL`) and parentheses unwrapped, key = leaf tokens; variables = unqualified
reference names + `this`. Assignments: `JSAssignmentExpression` (also `+=`, destructuring `[a, b] = `), initialized
`JSVariable`s and for-of / for-in variables, `++` / `--`; base name (`a.b = ` → `a`, `this.x = ` → `this`).
Missing tags: a `JSBlockStatement` without `}` (parser: `PsiErrorElement` "Missing }") → open end at the end of the
content (nested: both open); a stray `}` (a direct child of the file, or of a block it doesn't close) → open start
from the first code of its parent. Not done: object literals, TS namespaces / modules, labels.
