package io.github.donquixote.codeblockarcs;

import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.javascript.JsArcsLanguage;
import io.github.donquixote.codeblockarcs.php.PhpArcsLanguage;

/**
 * Exit points (user request 2026-12-14): with the caret on a function's keyword / name / braces, its exit keywords
 * ({@code return}, {@code throw}, {@code yield}, {@code exit}, {@code die}) are highlighted with the matching keywords;
 * with the caret on a loop's keyword / braces, the {@code break} / {@code continue} that leave or continue it or a
 * loop around it, and
 * every {@code return} / {@code throw} (PHP: {@code exit} / {@code die}) in it, not {@code yield}. Not
 * with the caret in the parameters or the condition, and not with the caret on an exit keyword (the IDE's own exit
 * point highlighting). The expected text is the "matched:" line of {@link CodeBlockArcsHighlighter#describe}.
 */
public class CodeBlockArcsExitsTest extends BasePlatformTestCase {

    private static final String PHP = """
            <?php
            class A {
                <1>public static function <2>f($<3>a) <4>{
                    if ($a) {
                        <5>return 1;
                    }
                    $g = <6>function () {
                        return 2;
                    };
                    yield from g();
                    if ($a) throw new E();
                    if ($a) exit(1);
                    die();
                }<7>
            }
            class B {}
            """;

    public void testPhpFunction() {
        String all = "matched: function { } | exits: return yield from throw exit die";
        assertEquals(all, php(PHP, 1));
        assertEquals(all, php(PHP, 2));
        assertEquals(all, php(PHP, 4));
        assertEquals(all, php(PHP, 7));
        // parameters: the function's keywords, but no exits
        assertEquals("matched: function { }", php(PHP, 3));
        // on an exit keyword: nothing from here (the IDE's own highlighting)
        assertEquals("matched:", php(PHP, 5));
        // a closure: only its own exits, and they are not the outer function's
        assertEquals("matched: function { } | exits: return", php(PHP, 6));
    }

    private static final String PHP_LOOPS = """
            <?php
            <1>foreach ($<2>xs as $x) {
                <3>foreach ($ys as $y) {
                    if ($y) continue 2;
                    if ($x) break;
                    switch ($y) { case 1: break 3; }
                    if ($y) return;
                    $f = function () {
                        foreach ([] as $z) { break; }
                        return 3;
                    };
                }
                if ($x) break;
                if ($x) throw new E();
                yield $x;
                die();
            }
            do {
                if ($a) continue;
            } <4>while ($a);
            foreach ($a as $b):
                if ($b) continue;
            <5>endforeach;
            """;

    public void testPhpLoops() {
        // continue 2 and break 3 (the switch counts as a level) leave the outer loop; return / throw / die leave
        // every loop around them (not yield, and not the closure's return)
        assertEquals("matched: foreach { } | exits: continue break return break throw die", php(PHP_LOOPS, 1));
        assertEquals("matched: foreach { }", php(PHP_LOOPS, 2));
        // the inner loop: also continue 2 and break 3, which leave it on their way to the outer loop
        assertEquals("matched: foreach { } | exits: continue break break return", php(PHP_LOOPS, 3));
        assertEquals("matched: do { } | exits: continue", php(PHP_LOOPS, 4));
        assertEquals("matched: foreach : endforeach | exits: continue", php(PHP_LOOPS, 5));
    }

    private static final String PHP_SWITCH = """
            <?php
            foreach ($xs as $x) {
                <1>switch (<2>$x) {
                    case 1:
                        if ($x) break;
                        foreach ($ys as $y) {
                            if ($y) break;
                            if ($y) break 2;
                            if ($y) continue 3;
                        }
                        return 1;
                    case 2:
                        continue;
                    case 3:
                        throw new E();
                    default:
                        $f = function () { return 2; };
                        exit();
                }<3>
            }
            """;

    public void testPhpSwitch() {
        // like a loop: its own break (also from an if), break 2 from a loop inside it, continue 3 of the loop
        // around it, return, continue (a level in PHP, like break), throw, exit; not the inner loop's break, not the
        // closure's return
        String exits = " | exits: break break continue return continue throw exit";
        assertTrue(php(PHP_SWITCH, 1), php(PHP_SWITCH, 1).endsWith(exits));
        assertTrue(php(PHP_SWITCH, 3), php(PHP_SWITCH, 3).endsWith(exits));
        // in the subject: no exits
        assertFalse(php(PHP_SWITCH, 2), php(PHP_SWITCH, 2).contains("exits"));
    }

    private static final String JS_SWITCH = """
            function f(xs) {
                for (const x of xs) {
                    <1>switch (x) {
                        case 1:
                            if (x) break;
                            for (const y of x) {
                                if (y) break;
                                if (y) continue;
                            }
                            return 1;
                        case 2:
                            continue;
                        default:
                            xs.forEach((z) => { return z; });
                            throw new Error();
                    }
                }
            }
            """;

    public void testJsSwitch() {
        // its own break, return, the continue of the loop around it (it leaves the switch), throw; not the inner
        // loop's break / continue, not the arrow function's return
        String matched = js(JS_SWITCH, 1);
        assertTrue(matched, matched.endsWith(" | exits: break return continue throw"));
    }

    private static final String JS = """
            function* <1>f(<2>a) {
                <7>for (const x of a) {
                    if (x) return;
                    yield x;
                }
                const g = (y) <3>=> {
                    return y;
                };
                yield* h();
                throw new Error();
            }
            class A {
                <4>m() {
                    return 1;
                }
            }
            class B {}
            function k() {
                <5>outer: <6>for (const a of xs) {
                    <8>for (const b of ys) {
                        if (b) continue outer;
                        if (a) break;
                        if (b) throw new Error();
                        b.forEach((c) => {
                            return c;
                        });
                    }
                    if (a) return a;
                }
            }
            """;

    public void testJs() {
        assertEquals("matched: function { } | exits: return yield yield * throw", js(JS, 1));
        assertEquals("matched: function { }", js(JS, 2));
        assertEquals("matched: => { } | exits: return", js(JS, 3));
        assertEquals("matched: { } | exits: return", js(JS, 4));
        // a labeled continue continues the outer loop; the unlabeled break leaves the inner one; throw / return leave
        // every loop around them (not the arrow function's return)
        assertEquals("matched: for { } | exits: continue throw return", js(JS, 6));
        // the inner loop: also the continue of the outer loop (it leaves the inner one)
        assertEquals("matched: for { } | exits: continue break throw", js(JS, 8));
        // return leaves the loop, yield doesn't
        assertEquals("matched: for { } | exits: return", js(JS, 7));
    }

    /** The "matched:" line with the caret at marker {@code <n>} (the other markers removed). */
    private String php(String code, int marker) {
        return matched("test.php", code, marker, new PhpArcsLanguage());
    }

    private String js(String code, int marker) {
        return matched("test.js", code, marker, new JsArcsLanguage());
    }

    private String matched(String name, String code, int marker, ArcsLanguage language) {
        String text = code.replace("<" + marker + ">", "<caret>").replaceAll("<\\d>", "");
        PsiFile file = myFixture.configureByText(name, text);
        String described = CodeBlockArcsHighlighter.describe(language, language.root(file),
                myFixture.getEditor().getDocument(), myFixture.getCaretOffset());
        return described.lines().filter(l -> l.startsWith("matched:")).findFirst().orElseThrow();
    }
}
