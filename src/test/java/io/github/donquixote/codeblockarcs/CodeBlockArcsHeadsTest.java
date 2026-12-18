package io.github.donquixote.codeblockarcs;

import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.javascript.JsArcsLanguage;
import io.github.donquixote.codeblockarcs.php.PhpArcsLanguage;

import java.util.List;

/**
 * Own arcs for parameter lists and conditions over several lines (setting {@code headArcs}, see
 * {@link ArcsBlock.Head}): a branch drawn as head + body, meeting in a point (a sideways heart) where {@code )} and
 * {@code {} share a line, joined by a counter arc where they don't. Curves as in {@link CodeBlockArcsHighlighter#describeCurves}.
 */
public class CodeBlockArcsHeadsTest extends BasePlatformTestCase {

    private static final String IF = """
            <?php
            if (
              $a
              && $b
            ) {
              x();
            }
            elseif (
              $c
            ) {
              <caret>y();
            }
            """;

    // Teeth and glow are on by default; these tests check the curves, which the teeth would replace (and move: they
    // get room), so they run without both. The settings service is shared by all tests: restore the defaults.
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        CodeBlockArcsSettings.getInstance().setGlow(CodeBlockArcsSettings.GLOW_NONE);
        CodeBlockArcsSettings.getInstance().setTeeth(CodeBlockArcsSettings.TEETH_NONE);
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            CodeBlockArcsSettings.getInstance().setHeadArcs(true); // the defaults
            CodeBlockArcsSettings.getInstance().setGlow(CodeBlockArcsSettings.GLOW_METHODS);
            CodeBlockArcsSettings.getInstance().setTeeth(CodeBlockArcsSettings.TEETH_CLASSES);
        } finally {
            super.tearDown();
        }
    }

    public void testOnByDefault() {
        assertTrue(new CodeBlockArcsSettings().isHeadArcs());
    }

    public void testIfElseif() {
        // each branch in two parts: the head in its condition's state (the first one was evaluated: active), the body
        // in the branch's state; the } / elseif joint as before
        assertEquals("""
                ACTIVE 1.50-4.50
                EXCLUDED 4.50-6.50
                ACTIVE 7.50-9.50
                ACTIVE 9.50-11.50
                DEFAULT 6.50-7.50""", curves("test.php", IF));
    }

    public void testCaretInFirstBody() {
        // the elseif's condition is not evaluated: excluded like its body
        assertEquals("""
                ACTIVE 1.50-4.50
                ACTIVE 4.50-6.50
                EXCLUDED 7.50-9.50
                EXCLUDED 9.50-11.50
                DEFAULT 6.50-7.50""", curves("test.php", IF.replace("<caret>y();", "y();").replace("  x();", "  <caret>x();")));
    }

    public void testCaretInCondition() {
        // in the first condition: only its arc is active
        assertEquals("""
                ACTIVE 1.50-4.50
                DEFAULT 4.50-6.50
                DEFAULT 7.50-9.50
                DEFAULT 9.50-11.50
                DEFAULT 6.50-7.50""", curves("test.php", IF.replace("<caret>y();", "y();").replace("$a", "$<caret>a")));
        // in the elseif's condition: the first condition was evaluated, the first body excluded, the second neutral
        assertEquals("""
                ACTIVE 1.50-4.50
                EXCLUDED 4.50-6.50
                ACTIVE 7.50-9.50
                DEFAULT 9.50-11.50
                DEFAULT 6.50-7.50""", curves("test.php", IF.replace("<caret>y();", "y();").replace("$c", "$<caret>c")));
    }

    public void testSwitchedOff() {
        CodeBlockArcsSettings.getInstance().setHeadArcs(false);
        assertEquals("""
                EXCLUDED 1.50-6.50
                ACTIVE 7.50-11.50
                DEFAULT 6.50-7.50""", curves("test.php", IF));
    }

    public void testParenthesesMatched() {
        PsiFile file = myFixture.configureByText("test.php", IF.replace("<caret>y();", "y();").replace(") {\n  x", ")<caret> {\n  x"));
        PhpArcsLanguage language = new PhpArcsLanguage();
        String described = CodeBlockArcsHighlighter.describe(language, language.root(file), myFixture.getEditor().getDocument(),
                myFixture.getCaretOffset());
        assertTrue(described, described.contains("matched: if ( ) { } elseif ( ) { }"));
    }

    public void testHeartPoint() {
        // ")" and "{" on one line: the head's curve ends where the body's starts, at the ") {" line's middle, left of
        // the text, and neither turns into a connector there
        PsiFile file = myFixture.configureByText("test.php", """
                <?php
                        function f(
                          $a,
                          $b
                        ): int {
                          return 1;
                        }
                """);
        PhpArcsLanguage language = new PhpArcsLanguage();
        List<float[]> points = CodeBlockArcsHighlighter.describeCurvePoints(language, language.root(file), myFixture.getEditor(), 0);
        assertEquals(3, points.size());
        float[] head = points.get(0);
        float[] body = points.get(1);
        assertEquals(head[2], body[0], 0.01f);
        assertEquals(head[3], body[1], 0.01f);
        assertEquals(4.5f * myFixture.getEditor().getLineHeight(), head[3], 0.01f);
        // head[0]: where the head's connector ends (the tag gap before "function"); the point is further left, short
        // of the code by the cut
        assertTrue(head[2] + " < " + head[0], head[2] < head[0] - 1);
    }

    public void testFunctions() {
        // f: heart; g: ") {}" stays one arc; h: ")" and "{" on separate lines: counter arc between the parts
        assertEquals("""
                DEFAULT 1.50-4.50
                DEFAULT 4.50-6.50
                DEFAULT 7.50-9.50
                DEFAULT 10.50-13.50
                DEFAULT 14.50-16.50
                DEFAULT 13.50-14.50""", curves("test.php", """
                <?php
                function f(
                  $a,
                  $b
                ): int {
                  return 1;
                }
                function g(
                  $a
                ) {}
                function h(
                  $a,
                  $b
                )
                {
                  return 2;
                }
                """));
    }

    public void testLoopsAndAttributes() {
        // foreach split; a method with an attribute above: attribute arc, head, body (caret inside: all green)
        assertEquals("""
                ACTIVE 3.25-3.75
                ACTIVE 4.50-6.50
                ACTIVE 6.50-12.50
                ACTIVE 3.75-4.50
                ACTIVE 7.50-9.50
                ACTIVE 9.50-11.50""", curves("test.php", """
                <?php
                class A {}
                class B {
                  #[Attr]
                  public function m(
                    $items
                  ) {
                    foreach (
                      $items as $item
                    ) {
                      <caret>$item->save();
                    }
                  }
                }
                """).replaceAll("(?m)^\\S+ 2\\.50-13\\.50\\n?", "").strip());
    }

    public void testJavaScript() {
        // (caret at the start: on the if's tag, so no states)
        assertEquals("""
                DEFAULT 0.50-3.50
                DEFAULT 3.50-5.50
                DEFAULT 6.50-8.50
                DEFAULT 8.50-10.50""", curves("test.js", """
                if (
                  a
                  && b
                ) {
                  x();
                }
                items.forEach((
                  item
                ) => {
                  item.save();
                });
                """));
    }

    private String curves(String name, String code) {
        PsiFile file = myFixture.configureByText(name, code);
        ArcsLanguage language = name.endsWith(".js") ? new JsArcsLanguage() : new PhpArcsLanguage();
        return CodeBlockArcsHighlighter.describeCurves(language, language.root(file), myFixture.getEditor(),
                myFixture.getCaretOffset());
    }
}
