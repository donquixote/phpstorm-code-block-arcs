package io.github.donquixote.codeblockarcs.php;

import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiFile;
import com.intellij.psi.impl.DebugUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.jetbrains.php.lang.PhpLanguage;
import io.github.donquixote.codeblockarcs.ArcsBlock;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Block detection for PHP. Each case lists the blocks as "tag | tag | ... (fallsThrough)", with the tag texts.
 * Set -Dcodeblockarcs.dumpPsi=true to print the PSI tree of each sample (useful when a construct is not detected).
 */
public class PhpBlocksTest extends BasePlatformTestCase {

    public void testIfElseIfElse() {
        assertBlocks("""
                <?php
                if ($a) {
                  foo();
                } elseif ($b) {
                  bar();
                } else {
                  baz();
                }
                """, "if ($a) { | } elseif ($b) { | } else { | }");
    }

    public void testDrupalStyleElseOnOwnLine() {
        assertBlocks("""
                <?php
                if ($a) {
                  foo();
                }
                else {
                  baz();
                }
                """, "if ($a) { | }\nelse { | }");
    }

    public void testElseIfTwoWordsIsOneChain() {
        assertBlocks("""
                <?php
                if ($a) {
                  foo();
                } else if ($b) {
                  bar();
                } else {
                  baz();
                }
                """, "if ($a) { | } else if ($b) { | } else { | }");
    }

    public void testAlternativeSyntaxTemplate() {
        assertBlocks("""
                <div>
                <?php if ($a): ?>
                  <p>a</p>
                <?php elseif ($b): ?>
                  <p>b</p>
                <?php else: ?>
                  <p>c</p>
                <?php endif; ?>
                <?php foreach ($items as $item): ?>
                  <li><?= $item ?></li>
                <?php endforeach; ?>
                </div>
                """,
                "<?php if ($a): ?> | <?php elseif ($b): ?> | <?php else: ?> | <?php endif; ?>",
                "<?php foreach ($items as $item): ?> | <?php endforeach; ?>");
    }

    public void testLoopsAndFunctions() {
        assertBlocks("""
                <?php
                function f($x) {
                  foreach ($x as $y) {
                    echo $y;
                  }
                  while ($x) {
                    $x--;
                  }
                  do {
                    $x++;
                  } while ($x < 3);
                  for ($i = 0; $i < 3; $i++) {
                    echo $i;
                  }
                }
                """,
                "function f($x) { | }",
                "foreach ($x as $y) { | }",
                "while ($x) { | }",
                "do { | }",
                "for ($i = 0; $i < 3; $i++) { | }");
    }

    public void testMethodsAndClosures() {
        assertBlocks("""
                <?php
                class A {
                  public function m(): void {
                    $f = function () {
                      return 1;
                    };
                  }
                  abstract function n();
                }
                """,
                "public function m(): void { | }",
                "function () { | }");
    }

    public void testModifiersStartTheDeclarationTag() {
        withAttributes(io.github.donquixote.codeblockarcs.CodeBlockArcsSettings.ATTRIBUTES_EXCLUDE, () -> assertBlocks("""
                <?php
                class A {
                  #[Attr]
                  /** Doc. */
                  public static function m() {
                    return 1;
                  }
                }
                final class B {
                }
                $f = static function () {
                  return 2;
                };
                """,
                "class A { | }",
                "public static function m() { | }",
                "final class B { | }",
                "static function () { | }"));
    }

    private static final String ATTRIBUTES = """
            <?php
            /**
             * Doc.
             */
            #[AsService(id: 'a')]
            final class A {
              /** Doc. */
              #[Override]
              #[Pure] public function m() {
                return 1;
              }
            }
            class B {
            }
            """;

    public void testAttributesSeparateArcByDefault() {
        // own first branch for the attribute lines (not exclusive), joined to the declaration
        assertBlocks(ATTRIBUTES,
                "#[AsService(id: 'a')] | #[AsService(id: 'a')]\nfinal class A { | } (through: true false)",
                "#[Override] | #[Override]\n  #[Pure] public function m() { | } (through: true false)",
                "class B { | }");
    }

    public void testAttributesIncluded() {
        withAttributes(io.github.donquixote.codeblockarcs.CodeBlockArcsSettings.ATTRIBUTES_INCLUDE, () -> assertBlocks(ATTRIBUTES,
                "#[AsService(id: 'a')]\nfinal class A { | }",
                "#[Override]\n  #[Pure] public function m() { | }",
                "class B { | }"));
    }

    private static void withAttributes(String mode, Runnable test) {
        io.github.donquixote.codeblockarcs.CodeBlockArcsSettings settings = io.github.donquixote.codeblockarcs.CodeBlockArcsSettings.getInstance();
        settings.setAttributes(mode);
        try {
            test.run();
        } finally {
            settings.setAttributes(io.github.donquixote.codeblockarcs.CodeBlockArcsSettings.ATTRIBUTES_SEPARATE);
        }
    }

    public void testClassWithDocCommentAndAttribute() {
        withAttributes(io.github.donquixote.codeblockarcs.CodeBlockArcsSettings.ATTRIBUTES_EXCLUDE, () -> assertBlocks("""
                <?php
                /**
                 * Doc.
                 */
                #[AsService(id: 'a')]
                final class A {
                  /** Doc. */
                  #[Override]
                  #[Pure] public function m() {
                    return 1;
                  }
                }
                class B {
                }
                """,
                "final class A { | }",
                "public function m() { | }",
                "class B { | }"));
    }

    public void testTryCatchFinally() {
        assertBlocks("""
                <?php
                try {
                  foo();
                } catch (A $e) {
                  bar();
                } finally {
                  baz();
                }
                """, "try { | } catch (A $e) { | } finally { | } (through: true true true)");
    }

    public void testSwitch() {
        assertBlocks("""
                <?php
                switch ($a) {
                  case 1:
                    foo();
                    break;
                  case 2:
                  case 3:
                    bar();
                    return;
                  default:
                    baz();
                }
                """,
                "switch ($a) { | }",
                "case 1: | break;\n  case 2: | return;\n  default: | baz();");
    }

    public void testSwitchReturnInsideIfFallsThrough() {
        assertBlocks("""
                <?php
                switch ($a) {
                  case 1:
                    if ($b) {
                      return;
                    }
                  case 2:
                    foo();
                    break;
                }
                """,
                "switch ($a) { | }",
                "case 1: | break;",
                "if ($b) { | }");
    }

    public void testSwitchHighlights() {
        PsiFile file = myFixture.configureByText("test.php", """
                <?php
                switch ($a) {
                  case 1:
                    foo();
                    break;
                  default:
                    bar();
                }
                """);
        String text = file.getText();
        for (ArcsBlock b : PhpBlocks.collect(file.getViewProvider().getPsi(PhpLanguage.INSTANCE)).blocks()) {
            assertEquals("switch { case default }",
                    b.highlights().stream().map(r -> r.substring(text)).collect(Collectors.joining(" ")));
        }
    }

    public void testMatch() {
        assertBlocks("""
                <?php
                $x = match ($a) {
                  1, 2 => 'a',
                  3 => foo(
                    $b
                  ),
                  default => 'c',
                };
                $y = match ($a) {
                  1 => 'a',
                  default => 'b'
                };
                """,
                "match ($a) { | }",
                "1, 2 => | ,\n  3 => | ,\n  default => | ,",
                "match ($a) { | }",
                "1 => | ,\n  default => | ");
    }

    public void testMatchHighlights() {
        PsiFile file = myFixture.configureByText("test.php", """
                <?php
                $x = match ($a) {
                  1, 2 => 'a',
                  default => 'c',
                };
                """);
        String text = file.getText();
        for (ArcsBlock b : PhpBlocks.collect(file.getViewProvider().getPsi(PhpLanguage.INSTANCE)).blocks()) {
            assertEquals("match { => => }",
                    b.highlights().stream().map(r -> r.substring(text)).collect(Collectors.joining(" ")));
        }
    }

    public void testSingleClassNoArc() {
        assertBlocks("""
                <?php
                namespace Foo;
                class A {
                  function f() {
                    return 1;
                  }
                }
                """, "function f() { | }");
    }

    public void testTwoClassesGetArcs() {
        assertBlocks("""
                <?php
                interface I {
                  function f();
                }
                final class A implements I {
                  function f() {
                    return new class {
                      function g() {
                        return A::class;
                      }
                    };
                  }
                }
                """,
                "interface I { | }",
                "final class A implements I { | }",
                "function f() { | }",
                "function g() { | }");
    }

    public void testClassInBracedNamespace() {
        assertBlocks("""
                <?php
                namespace Foo {
                  class A {
                    function f() {
                      return 1;
                    }
                  }
                }
                """,
                "class A { | }",
                "function f() { | }");
    }

    /** A block on one line is reported like any other (the engine draws no arc for it); an unbraced body is skipped. */
    public void testSingleLineReportedAndUnbracedSkipped() {
        assertBlocks("""
                <?php
                if ($a) { return; }
                if ($b)
                  foo();
                """, "if ($a) { | }");
    }

    public void testHighlightsAndConditions() {
        PsiFile file = myFixture.configureByText("test.php", """
                <?php
                if (!($a->isOk())) {
                  foo();
                }
                else if ($b && !$c) {
                  bar();
                }
                else {
                  baz();
                }
                """);
        ArcsBlock b = PhpBlocks.collect(file.getViewProvider().getPsi(PhpLanguage.INSTANCE)).blocks().get(0);
        String text = file.getText();
        assertEquals("if { } else if { } else { }",
                b.highlights().stream().map(r -> r.substring(text)).collect(Collectors.joining(" ")));
        assertEquals(ArcsBlock.Kind.CONDITIONAL, b.kind());
        assertEquals("$a -> isOk ( ) true [a]", cond(b.conditions().get(0)));
        assertEquals("$b && ! $c false [b, c]", cond(b.conditions().get(1)));
        assertNull(b.conditions().get(2));
    }

    public void testAlternativeSyntaxHighlights() {
        PsiFile file = myFixture.configureByText("test.php", """
                <?php if ($a): ?>
                  x
                <?php else: ?>
                  y
                <?php endif; ?>
                """);
        ArcsBlock b = PhpBlocks.collect(file.getViewProvider().getPsi(PhpLanguage.INSTANCE)).blocks().get(0);
        String text = file.getText();
        assertEquals("if : else : endif",
                b.highlights().stream().map(r -> r.substring(text)).collect(Collectors.joining(" ")));
    }

    public void testAssignments() {
        PsiFile file = myFixture.configureByText("test.php", """
                <?php
                $a = 1;
                $b->x = 2;
                $c[] = 3;
                $d++;
                unset($e);
                [$f, $g] = h();
                echo $z;
                """);
        String names = PhpBlocks.collect(file.getViewProvider().getPsi(PhpLanguage.INSTANCE)).assignments().stream()
                .map(io.github.donquixote.codeblockarcs.ArcsAssignment::variable).distinct().sorted()
                .collect(Collectors.joining(" "));
        assertEquals("a b c d e f g", names);
    }

    public void testMissingClosingBrace() {
        // The while takes the function's }: the function is the one left open, up to the end of its content.
        assertBlocks("""
                <?php
                function f() {
                  if ($a) {
                    foo();
                  }
                  while ($b) {
                    bar();
                }
                """,
                "function f() { |  (open end)",
                "if ($a) { | }",
                "while ($b) { | }");
    }

    public void testMissingClosingBraceOfElse() {
        PsiFile file = myFixture.configureByText("test.php", """
                <?php
                if ($a) {
                  foo();
                } else {
                  bar();
                """);
        ArcsBlock b = PhpBlocks.collect(file.getViewProvider().getPsi(PhpLanguage.INSTANCE)).blocks().get(0);
        String text = file.getText();
        assertEquals("if ($a) { | } else { |  (open end)", describe(b, text));
        assertEquals("bar();", text.substring(text.lastIndexOf('\n', b.tags().get(2).getStartOffset() - 1) + 3,
                b.tags().get(2).getStartOffset()));
        assertEquals("if { } else {", b.highlights().stream().map(r -> r.substring(text)).collect(Collectors.joining(" ")));
        assertEquals(ArcsBlock.Kind.CONDITIONAL, b.kind());
    }

    public void testMissingEndif() {
        assertBlocks("""
                <?php if ($a): ?>
                  x
                <?php else: ?>
                  y
                """, "<?php if ($a): ?> | <?php else: ?> |  (open end)");
    }

    public void testStrayClosingBrace() {
        // The function ends at the first }, the second one closes nothing: from the first code (the function) to it.
        assertBlocks("""
                <?php
                function f() {
                    foo();
                  }
                  bar();
                }
                baz();
                """,
                "function f() { | }",
                " | } (open start)");
    }

    public void testStrayEndKeywords() {
        // Each stray end keyword reaches up to the previous one.
        assertBlocks("""
                <p>a</p>
                <?php endif; ?>
                <p>b</p>
                <?php endforeach; ?>
                """,
                " | <?php endif; ?> (open start)",
                " | <?php endforeach; ?> (open start)");
    }

    private static String cond(io.github.donquixote.codeblockarcs.ArcsCondition c) {
        return c.key() + " " + c.negated() + " " + c.variables();
    }

    private void assertBlocks(String php, String... expected) {
        PsiFile file = myFixture.configureByText("test.php", php);
        PsiFile root = file.getViewProvider().getPsi(PhpLanguage.INSTANCE);
        if (Boolean.getBoolean("codeblockarcs.dumpPsi")) {
            System.out.println(DebugUtil.psiToString(root, true, true));
        }
        List<ArcsBlock> blocks = new java.util.ArrayList<>(PhpBlocks.collect(root).blocks());
        blocks.sort(Comparator.comparingInt(b -> b.range().getStartOffset()));
        String text = root.getText();
        List<String> actual = blocks.stream().map(b -> describe(b, text)).collect(Collectors.toList());
        assertEquals(String.join("\n---\n", expected), String.join("\n---\n", actual));
        for (ArcsBlock b : blocks) {
            for (TextRange tag : b.tags()) {
                assertTrue("tag inside block range", b.range().contains(tag));
            }
        }
    }

    private static String describe(ArcsBlock b, String text) {
        String tags = b.tags().stream().map(t -> t.substring(text)).collect(Collectors.joining(" | "))
                + (b.openStart() ? " (open start)" : "") + (b.openEnd() ? " (open end)" : "");
        if (b.fallsThrough() == null) {
            return tags;
        }
        StringBuilder through = new StringBuilder();
        for (boolean t : b.fallsThrough()) {
            through.append(through.isEmpty() ? "" : " ").append(t);
        }
        return tags + " (through: " + through + ")";
    }
}
