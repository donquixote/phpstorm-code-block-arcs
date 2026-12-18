package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.editor.Document;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.twig.TwigArcsLanguage;

/**
 * Engine behaviour (branch states, inference, matching) driven through the Twig adapter, following Twig Arcs'
 * documented behaviour. Format as in {@link CodeBlockArcsHighlighterTest}.
 */
public class CodeBlockArcsHighlighterTwigTest extends BasePlatformTestCase {

    public void testCaretBranchAndExcluded() {
        assertStates("""
                {% if a %}
                  a
                {% elseif b %}
                  <caret>b
                {% else %}
                  c
                {% endif %}
                """, """
                1: EXCLUDED ACTIVE EXCLUDED | conditions ACTIVE ACTIVE
                matched:""");
    }

    public void testMatchedOnElseTag() {
        assertStates("""
                {% if a %}
                  a
                {% el<caret>se %}
                  b
                {% endif %}
                """, """
                1: -
                matched: {% if a %} {% else %} {% endif %}""");
    }

    /**
     * A block on one line gets no arc (arcs are per-line decorations), but states and matching tags like any other
     * block.
     */
    public void testSingleLineBlock() {
        assertStates("""
                {% if a %}
                  {% if b %}x{% el<caret>se %}y{% endif %}
                {% endif %}
                """, """
                1: ACTIVE
                2: -
                matched: {% if b %} {% else %} {% endif %}""");
        assertStates("""
                {% if b %}x{% else %}y{% endif %}
                {% for i in items %}{{ i }}{% endfor<caret> %}
                """, """
                1: -
                2: ACTIVE
                matched: {% for i in items %} {% endfor %}""");
        assertStates("""
                {% if b %}x{% else %}y<caret>y{% endif %}
                """, """
                1: EXCLUDED ACTIVE | conditions ACTIVE
                matched:""");
    }

    /** The caret in a condition: only the condition is active, and the branches before it are excluded. */
    public void testCaretInCondition() {
        assertStates("""
                {% if com<caret>pact %}<hr>{% else %}<br>{% endif %}
                """, """
                1: DEFAULT DEFAULT | conditions ACTIVE
                matched: {% if compact %} {% else %} {% endif %}""");
        assertStates("""
                {% if a %}
                  x
                {% elseif b<caret> %}
                  y
                {% endif %}
                """, """
                1: EXCLUDED DEFAULT | conditions ACTIVE ACTIVE
                matched: {% if a %} {% elseif b %} {% endif %}""");
        assertStates("""
                {% if compact %}
                  <h<caret>r>
                {% else %}
                  <br>
                {% endif %}
                """, """
                1: ACTIVE EXCLUDED
                matched:""");
    }

    public void testSameConditionInferred() {
        assertStates("""
                {% if a %}
                  <caret>x
                {% endif %}
                {% if a %}
                  y
                {% else %}
                  z
                {% endif %}
                {% if not a %}
                  w
                {% endif %}
                {% if b %}
                  {% if a %}
                    v
                  {% endif %}
                {% endif %}
                """, """
                1: ACTIVE
                4: ACTIVE EXCLUDED
                9: EXCLUDED | conditions DEFAULT
                12: -
                13: INFERRED
                matched:""");
    }

    public void testSetStopsInference() {
        assertStates("""
                {% if a %}
                  <caret>x
                {% endif %}
                {% set a = false %}
                {% if a %}
                  y
                {% endif %}
                """, """
                1: ACTIVE
                5: -
                matched:""");
    }

    public void testLoopAndMacroNotInferred() {
        assertStates("""
                {% if a %}
                  <caret>x
                {% endif %}
                {% for i in items %}
                  {% if a %}
                    y
                  {% endif %}
                {% endfor %}
                {% macro m() %}
                  {% if a %}
                    z
                  {% endif %}
                {% endmacro %}
                """, """
                1: ACTIVE
                4: -
                5: -
                9: -
                10: -
                matched:""");
    }

    public void testUnreachableInsideExcluded() {
        assertStates("""
                {% if a %}
                  <caret>x
                {% else %}
                  {% for i in items %}
                    y
                  {% endfor %}
                {% endif %}
                """, """
                1: ACTIVE EXCLUDED
                4: UNREACHABLE
                matched:""");
    }

    public void testMissingEndTag() {
        // the unclosed if inside the block: its else branch is the caret's, up to the endblock
        assertStates("""
                {% block b %}
                  {% if a %}
                    x
                  {% else %}
                    <caret>y
                {% endblock %}
                """, """
                1: ACTIVE
                2: EXCLUDED ACTIVE | conditions ACTIVE
                matched:""");
    }

    public void testNonConditionalPartsAreThinLines() {
        // for's body and other blocks: thin line (PLAIN); for's else, if, and a trans with plural: dots
        PsiFile file = myFixture.configureByText("test.html.twig", """
                {% block content %}
                  {% for x in items %}
                    {{ x }}
                  {% else %}
                    none
                  {% endfor %}
                  {% if a %}
                    y
                  {% endif %}
                  {% trans %}
                    one
                  {% plural n %}
                    many
                  {% endtrans %}
                {% endblock %}
                """);
        TwigArcsLanguage language = new TwigArcsLanguage();
        String curves = CodeBlockArcsHighlighter.describeCurves(language, language.root(file), myFixture.getEditor(), 0);
        assertEquals(curves, java.util.List.of("PLAIN", "DOUBLE", "DOTS", "DOTS", "DOTS", "DOTS"),
                CodeBlockArcsHighlighter.describeCurveLines(language, language.root(file), myFixture.getEditor(), 0));
    }

    private void assertStates(String twig, String expected) {
        PsiFile file = myFixture.configureByText("test.html.twig", twig);
        int offset = myFixture.getCaretOffset();
        Document document = myFixture.getEditor().getDocument();
        TwigArcsLanguage language = new TwigArcsLanguage();
        assertEquals(expected, CodeBlockArcsHighlighter.describe(language, language.root(file), document, offset));
    }
}
