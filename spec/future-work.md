# Possible future work

Ideas that have not been started.

- **More languages**, such as Python or Java. Each needs a new adapter, a file `codeblockarcs-<lang>.xml` and an
  optional `<depends>` in `plugin.xml`. Languages that use indentation for blocks, such as Python, have no end tag, so
  the end anchor would be the last line of the block.
- **JavaScript:** code in `<script>` in HTML, Twig or PHP files (injected code), Vue and Svelte files, and arcs for
  decorators like the arcs for PHP attributes.
- **Smarter inference:** equivalences of `isset` and `empty`, `===` and `!==` with the same operands, and the parts of
  `&&` and `||`. Conditions are compared as opaque text for now, which should stay so until there is a real need.
- **The S shape** of a `switch` head for functions and conditions too, instead of the heart. This needs a check with a
  parameter list that is much longer than the body, and with a body that is just `{}`.
- **One drawing for `switch` / `match`:** remove one of the two drawings, see `switch-match.md`.
- **From Twig Arcs:** a keyboard action to jump between matching tags or keywords.
- **Evaluated case values in `switch` / `match`** (user idea, not to be built for now): the values of the cases or
  arms up to the one that matches are evaluated, and all later ones are not. Values can have side effects, so with the
  caret on `5 => 3` in the following code, `print 'x'` and `print 'y'` would stay normal. `print 'z'`, `default` and
  all results other than `3` would be greyed out. Today every value of an excluded case or arm is greyed, see "Greying
  of cases" in `switch-match.md`.

  ```php
  match (5) {
    print 'x' => 1,
    print 'y' => 2,
    5 => 3,
    print 'z' => 4,
    default => 5,
  };
  ```
- **Evaluated conditions in `if` / `elseif`** (user idea, not to be built for now), the same thought as for the case
  values above. With the caret in the first branch, the conditions of the later `elseif` parts are never evaluated, so
  they could be greyed out too. Today only the content of the excluded branches is greyed. With the caret in the
  condition of an `elseif`, the first branch has certainly not run, so it could be greyed out. Today the caret on a tag
  gives the block no states, see "Caret areas" in `branches-and-states.md`.

  ```php
  if ($a) {
    foo();
  } elseif ($b) {
    bar();
  }
  ```

  With the caret in `foo();`, `$b` would be greyed as well. With the caret in `$b`, `foo();` would be greyed.
