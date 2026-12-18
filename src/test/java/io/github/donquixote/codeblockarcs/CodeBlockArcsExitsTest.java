package io.github.donquixote.codeblockarcs;

import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.javascript.JsArcsLanguage;
import io.github.donquixote.codeblockarcs.php.PhpArcsLanguage;

/**
 * Matching rules of functions, loops, switch and match (user decisions 2026-12-15): the caret on a function's / loop's
 * main keyword ({@code function}, {@code foreach}, ...; JS: also a method's name, an arrow function's {@code =>}) or
 * on one of its braces highlights them and its exit keywords: a function's {@code return}, {@code throw},
 * {@code yield}, {@code exit}, {@code die}; a loop's / switch's {@code break} / {@code continue} that leave or continue
 * it or a loop around it, and every {@code return} / {@code throw} (PHP: {@code exit} / {@code die}) in it, not
 * {@code yield}. Nothing from the modifiers, the name of a PHP function, the parameters, the condition or an exit
 * keyword (there: the IDE's own exit point highlighting). Switch: the caret on {@code switch} or a brace also shows
 * every {@code case}; on a {@code case}, that case and the exits reachable from it. Match: nothing on a {@code =>}.
 * The expected text is the "matched:" line of {@link CodeBlockArcsHighlighter#describe} (document order).
 */
public class CodeBlockArcsExitsTest extends BasePlatformTestCase {

    private static final String PHP = """
            <?php
            class A {
                <1>public static <8>function <2>f($<3>a) <4>{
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
        String all = "matched: function { return yield from throw exit die }";
        assertEquals(all, php(PHP, 8));
        assertEquals(all, php(PHP, 4));
        assertEquals(all, php(PHP, 7));
        // the modifiers, the name, the parameters: nothing
        assertEquals("matched:", php(PHP, 1));
        assertEquals("matched:", php(PHP, 2));
        assertEquals("matched:", php(PHP, 3));
        // on an exit keyword: nothing from here (the IDE's own highlighting)
        assertEquals("matched:", php(PHP, 5));
        // a closure: only its own exits, and they are not the outer function's
        assertEquals("matched: function { return }", php(PHP, 6));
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
            <6>do {
                if ($a) continue;
            } <4>while ($a);
            foreach ($a as $b):
                if ($b) continue;
            <5>endforeach;
            """;

    public void testPhpLoops() {
        // continue 2 and break 3 (the switch counts as a level) leave the outer loop; return / throw / die leave
        // every loop around them (not yield, and not the closure's return)
        assertEquals("matched: foreach { continue break return break throw die }", php(PHP_LOOPS, 1));
        assertEquals("matched:", php(PHP_LOOPS, 2));
        // the inner loop: also continue 2 and break 3, which leave it on their way to the outer loop
        assertEquals("matched: foreach { continue break break return }", php(PHP_LOOPS, 3));
        assertEquals("matched: do { continue }", php(PHP_LOOPS, 6));
        // do-while's while is not the main keyword
        assertEquals("matched:", php(PHP_LOOPS, 4));
        assertEquals("matched: foreach : continue endforeach", php(PHP_LOOPS, 5));
    }

    private static final String PHP_SWITCH = """
            <?php
            foreach ($xs as $x) {
                <1>switch (<2>$x) {
                    <4>case 1:
                        if ($x) break;
                        foreach ($ys as $y) {
                            if ($y) break;
                            if ($y) break 2;
                            if ($y) continue 3;
                        }
                        return 1;
                    <5>case 2:
                        <6>continue;
                    case 3:
                        $y = 1;
                    <7>case 4:
                        throw new E();
                    <8>default:
                        $f = function () { return 2; };
                        exit();
                }<3>
            }
            """;

    public void testPhpSwitch() {
        // like a loop: its own break (also from an if), break 2 from a loop inside it, continue 3 of the loop
        // around it, return, continue (a level in PHP, like break), throw, exit; not the inner loop's break, not the
        // closure's return; and every case
        String all = "matched: switch { case break break continue return case continue case case throw default exit }";
        assertEquals(all, php(PHP_SWITCH, 1));
        assertEquals(all, php(PHP_SWITCH, 3));
        // in the subject: nothing
        assertEquals("matched:", php(PHP_SWITCH, 2));
        // on a case: that case and the exits reachable from it, to the end of its group
        assertEquals("matched: case break break continue return", php(PHP_SWITCH, 4));
        assertEquals("matched: case continue", php(PHP_SWITCH, 5));
        // case 3 falls through into case 4: the last case of a group reaches only what follows it
        assertEquals("matched: case throw", php(PHP_SWITCH, 7));
        assertEquals("matched: default exit", php(PHP_SWITCH, 8));
        // on an exit: nothing
        assertEquals("matched:", php(PHP_SWITCH, 6));
    }

    public void testPhpSwitchFallThrough() {
        // the first case of a group reaches the exits under the later ones
        String code = """
                <?php
                switch ($x) {
                    <1>case 1:
                        if ($x) return;
                    case 2:
                        break;
                }
                """;
        assertEquals("matched: case return break", php(code, 1));
    }

    public void testPhpMatch() {
        String code = """
                <?php
                $a = <1>match ($x) {
                    1, 2 <2>=> 'a',
                    default => 'b',
                }<3>;
                """;
        assertEquals("matched: match { => => }", php(code, 1));
        assertEquals("matched: match { => => }", php(code, 3));
        assertEquals("matched:", php(code, 2));
    }

    private static final String JS_SWITCH = """
            function f(xs) {
                for (const x of xs) {
                    <1>switch (x) {
                        <2>case 1:
                            if (x) break;
                            for (const y of x) {
                                if (y) break;
                                if (y) continue;
                            }
                            return 1;
                        case 2:
                            continue;
                        <3>default:
                            xs.forEach((z) => { return z; });
                            throw new Error();
                    }
                }
            }
            """;

    public void testJsSwitch() {
        // its own break, return, the continue of the loop around it (it leaves the switch), throw; not the inner
        // loop's break / continue, not the arrow function's return
        assertEquals("matched: switch { case break return case continue default throw }", js(JS_SWITCH, 1));
        assertEquals("matched: case break return", js(JS_SWITCH, 2));
        assertEquals("matched: default throw", js(JS_SWITCH, 3));
    }

    private static final String JS = """
            <9>function* <1>f(<2>a) {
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
        assertEquals("matched: function { return yield yield * throw }", js(JS, 9));
        // the name of a function with the keyword, the parameters: nothing
        assertEquals("matched:", js(JS, 1));
        assertEquals("matched:", js(JS, 2));
        assertEquals("matched: => { return }", js(JS, 3));
        // a method: its name is its main keyword
        assertEquals("matched: m { return }", js(JS, 4));
        // a labeled continue continues the outer loop; the unlabeled break leaves the inner one; throw / return leave
        // every loop around them (not the arrow function's return)
        assertEquals("matched: for { continue throw return }", js(JS, 6));
        assertEquals("matched:", js(JS, 5));
        // the inner loop: also the continue of the outer loop (it leaves the inner one)
        assertEquals("matched: for { continue break throw }", js(JS, 8));
        // return leaves the loop, yield doesn't
        assertEquals("matched: for { return }", js(JS, 7));
    }

    /** The "matched:" line with the caret at marker {@code <n>} (the other markers removed). */
    private String php(String code, int marker) {
        return matched("test.php", code, marker, new PhpArcsLanguage());
    }

    /**
     * Blocks on one line get no arc (arcs are per-line decorations), but their matching keywords and exit points work
     * as for any other block.
     */
    public void testOneLineBlocks() {
        String php = """
                <?php
                function f($a) {
                    <1>if ($a) { $x = 1; } <2>elseif ($a > 1) { $x = 2; } else { $x = 3; }
                    $g = <3>function () { return 2; };
                    <4>foreach ($a as $b) { if ($b) break; }
                    $m = <5>match ($a) { 1 => 'a', default => 'b' };
                    <6>while ($a) { if ($x) continue; $a--; }
                    <7>foreach ($a as $b) {
                        <8>for ($i = 0; $i < $b; $i++) { if ($i > 9) continue 2; print $i; }
                    }
                    return [$x, $g, $m];
                }
                <9>function h($a) { if ($a) return 1; throw new Exception(); }
                """;
        assertEquals("matched: if { } elseif { } else { }", php(php, 1));
        assertEquals("matched: if { } elseif { } else { }", php(php, 2));
        assertEquals("matched: function { return }", php(php, 3));
        assertEquals("matched: foreach { break }", php(php, 4));
        assertEquals("matched: match { => => }", php(php, 5));
        assertEquals("matched: while { continue }", php(php, 6));
        // a loop on one line inside a loop on several lines: "continue 2" belongs to both
        assertEquals("matched: foreach { continue }", php(php, 7));
        assertEquals("matched: for { continue }", php(php, 8));
        assertEquals("matched: function { return throw }", php(php, 9));
        String js = """
                function f(a) {
                  <1>if (a) { g(); } <2>else { h(); }
                  const k = () <3>=> { return 1; };
                  <4>while (a) { if (g()) continue; a--; }
                  return k;
                }
                """;
        assertEquals("matched: if { } else { }", js(js, 1));
        assertEquals("matched: if { } else { }", js(js, 2));
        assertEquals("matched: => { return }", js(js, 3));
        assertEquals("matched: while { continue }", js(js, 4));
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
