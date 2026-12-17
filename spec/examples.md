# Example code in the prototype's samples

The prototype's samples (`SAMPLES` in `prototype/index.html`) are also exported to `examples/` and opened in the IDE
(see `prototype.md`). There, an inspection warning in the code distracts from the arcs, and in a screenshot it looks
like sloppy code. So the samples must show no inspection problems in a fresh PhpStorm, except where a problem is the
point of the sample (user decision).

## Rules for the code

- Use only what PHP, JavaScript / TypeScript and Twig offer themselves, or what the sample declares. Do not call
  functions, classes, filters or attributes of a framework such as Drupal or Symfony (user decision), even in a sample
  in Drupal style. PHP attributes are built-in ones such as `#[Override]`, `#[ReturnTypeWillChange]` and
  `#[AllowDynamicProperties]`.
- Instead of a call to an undefined helper such as `do_a()`, write `print 'a';`, or call a method on a parameter. A
  parameter without a type, or with the type `object`, may have any method.
- Use every variable, parameter and function. A value that is only there for the arcs can be used with `print $x;`, or
  put into the return value. In JavaScript, global functions, classes and their members count as unused unless the
  file uses them. Each JavaScript sample therefore ends with a few lines that use everything, under the comment "Uses
  everything above, so that the IDE doesn't mark it as unused."
- Give PHP functions a return type, because the IDE asks for one.
- Mark an intended fall-through in a `switch` with `// no break` in PHP and `// falls through` in JavaScript. PhpStorm
  ignores other wordings such as `// fall through`.
- Do not use `$this` outside a class, and do not write a leading `\` before a class name in a file without a
  namespace.
- Avoid code that the IDE would rewrite, such as a `switch` that only assigns one variable (the IDE suggests `match`)
  or a property that could be `readonly`.
- Add JSDoc types only where the IDE cannot otherwise resolve a property, as in `runQueue` in "JavaScript: loops".

## Problems that are intended

- The missing-tags samples ("Missing tags (while typing)", "Twig: missing tags") contain half-open blocks. The parse
  errors there, and an undefined variable that follows from the missing line, are the point of the sample.
- Several classes in one PHP file are intended, because a class only gets an arc if the file has more than one (see
  `adapter-php.md`). The IDE reports "Another class is declared in this file" and "Class name doesn't match the
  containing file name" for them.
- Twig tags of Drupal, such as `{% trans %}` with `{% plural %}`, stay, because the plugin supports them. The Twig
  plugin does not report them.

## Checking the samples

`ExamplesInspectionTest` runs every inspection that a fresh PhpStorm enables for PHP, JavaScript / TypeScript and
Twig, with PHP 8.4 and PHP's built-in functions and classes. It prints each warning and error. Run it after changing a
sample:

```
node prototype/export-examples.js
./gradlew test --tests '*ExamplesInspectionTest' -Dcodeblockarcs.inspectExamples=$PWD/examples \
  -Dcodeblockarcs.inspectReport=/tmp/inspections.txt
```

The report should only list the intended problems above. It also lists `php/showcase.php` and other files of the
user's own in `examples/`, which these rules do not cover.

The test is not a full IDE. For example, the IDE may resolve a property through other files of the project, so a sample
can still show a problem in the real IDE.
