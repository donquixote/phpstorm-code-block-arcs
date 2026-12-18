package io.github.donquixote.codeblockarcs.twig;

import com.intellij.psi.PsiFile;
import com.intellij.psi.impl.DebugUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.ArcsAssignment;
import io.github.donquixote.codeblockarcs.ArcsBlock;
import io.github.donquixote.codeblockarcs.ArcsCondition;
import io.github.donquixote.codeblockarcs.ArcsStructure;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Block detection for Twig: each block as "tag | tag | ... (kind)". Engine behaviour with Twig samples is in
 * {@code CodeBlockArcsHighlighterTwigTest}. Twig Arcs, which this adapter was ported from, had no tests; the
 * expectations follow its documented behaviour. Set -Dcodeblockarcs.dumpPsi=true to print the PSI tree of a sample.
 */
public class TwigBlocksTest extends BasePlatformTestCase {

    public void testIfElseIfElse() {
        // The Twig parser nests the later elseif / else statements inside the first ELSEIF_STATEMENT.
        assertBlocks("""
                {% if a %}
                  a
                {% elseif b %}
                  b
                {% elseif c %}
                  c
                {% else %}
                  d
                {% endif %}
                """, "{% if a %} | {% elseif b %} | {% elseif c %} | {% else %} | {% endif %} (CONDITIONAL)");
    }

    public void testKinds() {
        assertBlocks("""
                {% block content %}
                  {% for item in items %}
                    {{ item }}
                  {% else %}
                    none
                  {% endfor %}
                {% endblock %}
                {% macro m(x) %}
                  {{ x }}
                {% endmacro %}
                {% set body %}
                  text
                {% endset %}
                {% embed 'a.twig' %}
                  {% block b %}{% endblock %}
                {% endembed %}
                """,
                "{% block content %} | {% endblock %} (OTHER)",
                "{% for item in items %} | {% else %} | {% endfor %} (LOOP)",
                "{% macro m(x) %} | {% endmacro %} (SCOPE)",
                "{% set body %} | {% endset %} (OTHER)",
                "{% embed 'a.twig' %} | {% endembed %} (OTHER)",
                "{% block b %} | {% endblock %} (OTHER)");
    }

    public void testSingleTagsAreNoBlocks() {
        assertBlocks("""
                {% extends 'base.twig' %}
                {% set x = 1 %}
                {% include 'a.twig' %}
                {% do x %}
                """);
    }

    public void testInterleavedHtml() {
        assertBlocks("""
                {% if a %}
                  <div class="a">
                {% else %}
                  <div class="b">
                {% endif %}
                  text
                </div>
                """, "{% if a %} | {% else %} | {% endif %} (CONDITIONAL)");
    }

    /** Blocks on one line are reported like any other (the engine draws no arc for them). */
    public void testSingleLineBlocks() {
        assertBlocks("""
                {% if a %}<div class="a">{% else %}<div class="b">{% endif %}
                {% block title %}Title{% endblock %}
                {% apply upper %}x{% endapply %}
                """,
                "{% if a %} | {% else %} | {% endif %} (CONDITIONAL)",
                "{% block title %} | {% endblock %} (OTHER)",
                "{% apply upper %} | {% endapply %} (OTHER)");
    }

    public void testTagsUnknownToTheTwigPlugin() {
        // Paired by the Twig parser by name ({% x %} ... {% endx %}); else and Drupal's plural are branch tags,
        // other tags inside (include, an unknown single tag) are content.
        assertBlocks("""
                {% apply upper %}
                  {% include 'a.twig' %}
                  {% foo %}
                {% endapply %}
                {% trans %}
                  One item.
                {% plural count %}
                  {{ count }} items.
                {% endtrans %}
                {% guard function json_encode %}
                  a
                {% else %}
                  b
                {% endguard %}
                {% mytag x %}
                  {% cache 'k' %}
                    c
                  {% endcache %}
                {% endmytag %}
                """,
                "{% apply upper %} | {% endapply %} (OTHER)",
                "{% trans %} | {% plural count %} | {% endtrans %} (OTHER)",
                "{% guard function json_encode %} | {% else %} | {% endguard %} (OTHER)",
                "{% mytag x %} | {% endmytag %} (OTHER)",
                "{% cache 'k' %} | {% endcache %} (OTHER)");
    }

    public void testWhitespaceControl() {
        assertBlocks("""
                {%- if a -%}
                  a
                {%~ endif ~%}
                """, "{%- if a -%} | {%~ endif ~%} (CONDITIONAL)");
    }

    public void testHighlightsAreTheTags() {
        ArcsBlock b = structure("""
                {% if a %}
                  {{ a }}
                {% endif %}
                """).blocks().get(0);
        assertEquals(b.tags(), b.highlights());
    }

    public void testConditions() {
        ArcsBlock b = structure("""
                {% if not user.isAdmin %}
                  a
                {% elseif not (a and b) %}
                  b
                {% elseif not a and b %}
                  c
                {% elseif ( x   is  defined ) %}
                  d
                {% else %}
                  e
                {% endif %}
                """).blocks().get(0);
        assertEquals("user.isAdmin true [user, isAdmin]", cond(b.conditions().get(0)));
        assertEquals("a and b true [a, and, b]", cond(b.conditions().get(1)));
        assertEquals("not a and b false [not, a, and, b]", cond(b.conditions().get(2)));
        assertEquals("x is defined false [x, is, defined]", cond(b.conditions().get(3)));
        assertNull(b.conditions().get(4));
    }

    public void testAssignmentsAndComments() {
        ArcsStructure s = structure("""
                {# a comment #}
                {% set a = 1 %}
                {% set b, c = 1, 2 %}
                {% set d %}x{% endset %}
                """);
        assertEquals("a b c d", s.assignments().stream().map(ArcsAssignment::variable).collect(Collectors.joining(" ")));
        assertEquals(1, s.comments().size());
    }

    public void testMissingEndTag() {
        // No IF_STATEMENT is built: the if and else tags are loose children of the block statement.
        assertBlocks("""
                {% block b %}
                  {% if a %}
                    x
                  {% elseif b %}
                    y
                  {% else %}
                    z
                {% endblock %}
                """,
                "{% block b %} | {% endblock %} (OTHER)",
                "{% if a %} | {% elseif b %} | {% else %} |  (CONDITIONAL, open end)");
        ArcsBlock open = structure("""
                {% for a in b %}
                  x
                  {% if c %}
                    y
                """).blocks().stream().filter(b -> b.kind() == ArcsBlock.Kind.LOOP).findFirst().orElseThrow();
        assertTrue(open.openEnd());
        assertEquals(List.of(open.tags().get(0)), open.highlights());
    }

    public void testSingleTagsNeedNoEnd() {
        assertBlocks("""
                {% block title 'Title' %}
                {% set x = 1 %}
                {% foo %}
                {% include 'a.twig' %}
                text
                """);
    }

    public void testStrayEndTag() {
        // The stray endif makes the parser give up on the block; the endblock still pairs with it.
        assertBlocks("""
                {% block b %}
                  x
                  {% endif %}
                {% endblock %}
                y
                z
                {% endtrans %}
                """,
                "{% block b %} | {% endblock %} (OTHER)",
                " | {% endif %} (OTHER, open start)",
                " | {% endtrans %} (OTHER, open start)");
    }

    private static String cond(ArcsCondition c) {
        return c.key() + " " + c.negated() + " " + c.variables();
    }

    private ArcsStructure structure(String twig) {
        PsiFile file = myFixture.configureByText("test.html.twig", twig);
        return new TwigArcsLanguage().structure(new TwigArcsLanguage().root(file));
    }

    private void assertBlocks(String twig, String... expected) {
        PsiFile file = myFixture.configureByText("test.html.twig", twig);
        PsiFile root = new TwigArcsLanguage().root(file);
        if (Boolean.getBoolean("codeblockarcs.dumpPsi")) {
            System.out.println(DebugUtil.psiToString(root, true, true));
        }
        List<ArcsBlock> blocks = new java.util.ArrayList<>(TwigBlocks.collect(root).blocks());
        blocks.sort(Comparator.comparingInt(b -> b.range().getStartOffset()));
        String text = root.getText();
        List<String> actual = blocks.stream()
                .map(b -> b.tags().stream().map(t -> t.substring(text)).collect(Collectors.joining(" | "))
                        + " (" + b.kind() + (b.openStart() ? ", open start" : "") + (b.openEnd() ? ", open end" : "") + ")")
                .collect(Collectors.toList());
        assertEquals(String.join("\n---\n", expected), String.join("\n---\n", actual));
    }

}
