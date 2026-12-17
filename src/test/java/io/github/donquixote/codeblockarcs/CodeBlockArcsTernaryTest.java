package io.github.donquixote.codeblockarcs;

import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.javascript.JsArcsLanguage;
import io.github.donquixote.codeblockarcs.php.PhpArcsLanguage;
import io.github.donquixote.codeblockarcs.twig.TwigArcsLanguage;

import java.util.List;

/**
 * Ternaries {@code a ? b : c}: with the caret in one branch, the other one is greyed out (setting
 * {@link CodeBlockArcsSettings#isTernaries}). Each test gives the greyed text pieces in document order.
 */
public class CodeBlockArcsTernaryTest extends BasePlatformTestCase {

    public void testPhpThenAndElse() {
        String php = "<?php\n$x = $a ? foo<1>() : bar<2>();\n";
        assertEquals(List.of("bar()"), php(php, "1"));
        assertEquals(List.of("foo()"), php(php, "2"));
    }

    public void testPhpConditionAndOutside() {
        String php = "<?php\n$x = $a<1> ? foo() : bar()<2>;\n$y = 1;<3>\n";
        assertEquals(List.of(), php(php, "1"));
        assertEquals(List.of("foo()"), php(php, "2")); // right after the last character of the else branch
        assertEquals(List.of(), php(php, "3"));
    }

    public void testPhpNotTernaries() {
        assertEquals(List.of(), php("<?php\n$x = $a ?: b<1>ar();\n", "1"));
        assertEquals(List.of(), php("<?php\n$x = $a ?? b<1>ar();\n", "1"));
        assertEquals(List.of(), php("<?php\nfunction f(?int $a): ?string {\n  return s<1>trval($a);\n}\n", "1"));
    }

    public void testPhpNested() {
        String php = "<?php\n$x = $a ? 'x' : ($b ? 'y<1>' : 'z');\n$y = $a ? ($b ? 'p<2>' : 'q') : 'r';\n";
        assertEquals(List.of("'x'", "'z'"), php(php, "1"));
        assertEquals(List.of("'q'", "'r'"), php(php, "2"));
    }

    public void testPhpMultiLine() {
        String php = """
                <?php
                $count = count($items) > 1
                    ? format_plural(count($items), '1 item', '@count items')
                    : t('Single<1> item');
                """;
        assertEquals(List.of("format_plural(count($items), '1 item', '@count items')"), php(php, "1"));
    }

    public void testPhpFunctionInBranchStopsGreying() {
        String php = """
                <?php
                $f = $a
                    ? function () {
                        fo<1>o();
                    }
                    : nu<2>ll;
                """;
        assertEquals(List.of(), php(php, "1"));
        assertEquals(List.of("function () {\n        foo();\n    }"), php(php, "2"));
    }

    public void testSettingOff() {
        CodeBlockArcsSettings.getInstance().setTernaries(false);
        try {
            assertEquals(List.of(), php("<?php\n$x = $a ? foo<1>() : bar();\n", "1"));
        } finally {
            CodeBlockArcsSettings.getInstance().setTernaries(true);
        }
    }

    public void testWithExcludedBranch() {
        String php = """
                <?php
                if ($a) {
                  $x = $b ? 'one' : 'two';
                } else {
                  $y = $b ? 'three' : 'fo<1>ur';
                }
                """;
        assertEquals(List.of("$x = $b ? 'one' : 'two';", "'three'"), php(php, "1"));
    }

    public void testJavaScriptChain() {
        String js = "const size = n === 0 ? 'empty'\n  : n < 10 ? 'sm<1>all'\n  : 'large';\n";
        assertEquals(List.of("'empty'", "'large'"), js(js, "1"));
    }

    public void testJavaScriptArrowFunctionInBranch() {
        String js = """
                const onClick = admin
                  ? () => {
                    open<1>Admin();
                  }
                  : () => ale<2>rt('No');
                """;
        assertEquals(List.of(), js(js, "1"));
        assertEquals(List.of("() => {\n    openAdmin();\n  }"), js(js, "2"));
        assertEquals(List.of(), js("let t = x ?? y<1>;\n", "1"));
    }

    public void testTwig() {
        assertEquals(List.of("'x'"), twig("{{ a ? 'x' : 'y<1>' }}", "1"));
        assertEquals(List.of("'y'"), twig("{{ a ? 'x<1>' : 'y' }}", "1"));
        assertEquals(List.of(), twig("{{ a<1> ? 'x' : 'y' }}", "1"));
        assertEquals(List.of(), twig("{{ a ?: 'y<1>' }}", "1"));
        assertEquals(List.of(), twig("{{ a ?? 'y<1>' }}", "1"));
        assertEquals(List.of(), twig("{{ a ? 'y<1>' }}", "1"));
    }

    public void testTwigInListsAndHashes() {
        assertEquals(List.of("'q'"), twig("{% set c = [a ? 'p<1>' : 'q', 'r'] %}", "1"));
        assertEquals(List.of("1"), twig("{{ include('x', {k: a ? 1 : 2<1>, m: 3}) }}", "1"));
        assertEquals(List.of("'x'", "'z'"), twig("{{ a ? 'x' : b ? 'y<1>' : 'z' }}", "1"));
        assertEquals(List.of("'n' ~ c|upper"), twig("<p class=\"{{ a ? 'n' ~ c|upper : 'm<1>' }}\"></p>", "1"));
    }

    private List<String> php(String code, String caret) {
        return greyed(new PhpArcsLanguage(), "test.php", code, caret);
    }

    private List<String> js(String code, String caret) {
        return greyed(new JsArcsLanguage(), "test.js", code, caret);
    }

    private List<String> twig(String code, String caret) {
        return greyed(new TwigArcsLanguage(), "test.html.twig", code, caret);
    }

    /** The text greyed with the caret at marker {@code <caret>} (other markers {@code <n>} are removed). */
    private List<String> greyed(ArcsLanguage language, String name, String code, String caret) {
        String text = code.replace("<" + caret + ">", "@CARET@").replaceAll("<\\d+>", "").replace("@CARET@", "<caret>");
        PsiFile file = myFixture.configureByText(name, text);
        return CodeBlockArcsHighlighter.describeGreyed(language, language.root(file), myFixture.getEditor().getDocument(),
                myFixture.getCaretOffset());
    }
}
