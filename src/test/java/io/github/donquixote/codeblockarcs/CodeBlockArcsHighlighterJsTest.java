package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.editor.Document;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.javascript.JsArcsLanguage;

/**
 * Engine behaviour (branch states, inference, matching) driven through the JavaScript adapter. Format as in
 * {@link CodeBlockArcsHighlighterTest}.
 */
public class CodeBlockArcsHighlighterJsTest extends BasePlatformTestCase {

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
            CodeBlockArcsSettings.getInstance().setGlow(CodeBlockArcsSettings.GLOW_METHODS); // the defaults
            CodeBlockArcsSettings.getInstance().setTeeth(CodeBlockArcsSettings.TEETH_CLASSES);
        } finally {
            super.tearDown();
        }
    }

    public void testCaretBranchAndExcluded() {
        assertStates("test.js", """
                if (a) {
                  x();
                } else if (b) {
                  <caret>y();
                } else {
                  z();
                }
                """, """
                1: EXCLUDED ACTIVE EXCLUDED
                matched:
                conditions:""");
    }

    public void testMatchedOnElse() {
        assertStates("test.js", """
                if (a) {
                  x();
                }
                el<caret>se {
                  y();
                }
                """, """
                1: EXCLUDED ACTIVE
                matched: if { } else { }
                conditions:""");
    }

    public void testSameConditionInferred() {
        assertStates("test.js", """
                if (!a) {
                  <caret>x();
                }
                if (a) {
                  y();
                } else {
                  z();
                }
                a = f();
                if (a) {
                  w();
                }
                """, """
                1: ACTIVE
                4: EXCLUDED ACTIVE
                10: -
                matched:
                conditions: [!a] [a]""");
    }

    public void testFunctionIsAScope() {
        assertStates("test.ts", """
                if (a) {
                  <caret>x();
                }
                const f = (p: number) => {
                  if (a) {
                    y();
                  }
                };
                """, """
                1: ACTIVE
                4: -
                5: -
                matched:
                conditions:""");
    }

    public void testCatchMakesTryActive() {
        assertStates("test.js", """
                try {
                  t();
                } catch (e) {
                  <caret>c();
                } finally {
                  z();
                }
                """, """
                1: ACTIVE ACTIVE ACTIVE
                matched:
                conditions:""");
    }

    public void testStatesStopAtTheInnermostClosure() {
        assertStates("test.js", """
                function outer(items) {
                  return items.map((item) => {
                    return item.children.filter(function (child) {
                      if (child.ok) {
                        <caret>return true;
                      }
                      return false;
                    });
                  });
                }
                """, """
                1: -
                2: -
                3: ACTIVE
                4: ACTIVE
                matched:
                conditions:""");
    }

    public void testNonConditionalPartsAreThinLines() {
        PsiFile file = myFixture.configureByText("test.js", """
                function f(list, a) {
                  for (const x of list) {
                    x();
                  }
                  while (a) {
                    a--;
                  }
                  try {
                    t();
                  } catch (e) {
                    c();
                  } finally {
                    z();
                  }
                  if (a) {
                    y();
                  }
                }
                """);
        JsArcsLanguage language = new JsArcsLanguage();
        String curves = CodeBlockArcsHighlighter.describeCurves(language, language.root(file), myFixture.getEditor(), 0);
        assertEquals(curves, java.util.List.of("SCOPE", "DOUBLE", "DOUBLE", "PLAIN", "DOTS", "PLAIN", "DOTS"),
                CodeBlockArcsHighlighter.describeCurveLines(language, language.root(file), myFixture.getEditor(), 0));
    }

    private void assertStates(String name, String code, String expected) {
        PsiFile file = myFixture.configureByText(name, code);
        int offset = myFixture.getCaretOffset();
        Document document = myFixture.getEditor().getDocument();
        JsArcsLanguage language = new JsArcsLanguage();
        assertEquals(expected, CodeBlockArcsHighlighter.describe(language, language.root(file), document, offset));
    }

    public void testClassBackgroundNested() {
        // a class inside a method is tinted again; its method keeps the regular background
        PsiFile file = myFixture.configureByText("test.js", """
                class Shop {
                    createCart() {
                        class Cart {
                            add(item) {
                                this.items.push(item);
                            }
                        }
                        return new Cart();
                    }
                }
                """);
        JsArcsLanguage language = new JsArcsLanguage();
        assertEquals("""
                1: .T .
                2: T. T
                3: .T .
                4: T. T
                5: .. .
                6: .T .
                7: T. T
                8: .. .
                9: .T .
                10: T. T
                11: .. -""", CodeBlockArcsHighlighter.describeTint(language, language.root(file), myFixture.getEditor()));
    }
}
