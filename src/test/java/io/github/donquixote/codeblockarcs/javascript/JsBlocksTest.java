package io.github.donquixote.codeblockarcs.javascript;

import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiFile;
import com.intellij.psi.impl.DebugUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.ArcsAssignment;
import io.github.donquixote.codeblockarcs.ArcsBlock;
import io.github.donquixote.codeblockarcs.ArcsCondition;
import io.github.donquixote.codeblockarcs.ArcsStructure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Block detection for JavaScript / TypeScript. Each block is listed as "tag | tag | ..." with the tag texts, plus
 * "(open start)" / "(open end)" and "(through: ...)" where set. -Dcodeblockarcs.dumpPsi=true prints the PSI tree.
 */
public class JsBlocksTest extends BasePlatformTestCase {

    public void testIfElseIfElse() {
        assertBlocks("test.js", """
                if (a) {
                  f();
                } else if (b) {
                  g();
                }
                else {
                  h();
                }
                """, "if (a) { | } else if (b) { | }\nelse { | }");
    }

    /** A block on one line is reported like any other (the engine draws no arc for it); unbraced bodies are skipped. */
    public void testUnbracedSkippedSingleLineReported() {
        assertBlocks("test.js", """
                if (a) f();
                if (b) { g(); }
                if (c) {
                  h();
                } else i();
                """, "if (b) { | }");
    }

    public void testLoops() {
        assertBlocks("test.js", """
                for (const x of xs) {
                  f(x);
                }
                for (let i = 0; i < 3; i++) {
                  f(i);
                }
                while (a) {
                  a--;
                }
                do {
                  a++;
                } while (a < 3);
                """,
                "for (const x of xs) { | }",
                "for (let i = 0; i < 3; i++) { | }",
                "while (a) { | }",
                "do { | }");
    }

    public void testTryCatchFinally() {
        assertBlocks("test.js", """
                try {
                  t();
                } catch (e) {
                  c();
                } finally {
                  z();
                }
                """, "try { | } catch (e) { | } finally { | } (through: true true true)");
    }

    public void testFunctions() {
        assertBlocks("test.js", """
                export async function f(p) {
                  return 1;
                }
                const g = async (x) => {
                  return x;
                };
                xs.map(x => {
                  return x * 2;
                });
                xs.map(x => x * 2);
                const o = {
                  m() {
                    return 1;
                  },
                };
                """,
                "export async function f(p) { | }",
                "async (x) => { | }",
                "x => { | }",
                "m() { | }");
    }

    public void testSingleClassHasNoArc() {
        assertBlocks("test.js", """
                class A {
                  static async m() {
                    return 1;
                  }
                }
                """, "static async m() { | }");
    }

    public void testTwoClasses() {
        assertBlocks("test.ts", """
                @Dec()
                export class C {
                  @Input() private m(): void {
                    return;
                  }
                }
                interface I {
                  a: string;
                }
                enum E {
                  A,
                }
                abstract class D {
                  abstract n(): void;
                }
                """,
                "export class C { | }",
                "private m(): void { | }",
                "interface I { | }",
                "enum E { | }",
                "abstract class D { | }");
    }

    public void testSwitchCaseGroups() {
        assertBlocks("test.js", """
                switch (k) {
                  case 1:
                  case 2:
                    a();
                    break;
                  case 3:
                    b();
                  default:
                    throw new Error();
                }
                """,
                "switch (k) { | }",
                "case 1: | break;\n  case 3: | throw new Error();");
    }

    public void testMissingEnd() {
        assertBlocks("test.js", """
                function f() {
                  if (a) {
                    x();
                """,
                "function f() { |  (open end)",
                "if (a) { |  (open end)");
    }

    public void testStrayClosingBrace() {
        assertBlocks("test.js", """
                function f() {
                  x();
                }
                }
                y();
                """,
                "function f() { | }",
                " | } (open start)");
    }

    public void testConditions() {
        ArcsStructure s = structure("test.js", """
                if (!(a.b && this.c(d))) {
                  x();
                } else if ((e)) {
                  y();
                } else {
                  z();
                }
                """);
        ArcsBlock b = s.blocks().get(0);
        assertEquals(ArcsBlock.Kind.CONDITIONAL, b.kind());
        assertEquals("a . b && this . c ( d ) true [a, d, this] | e false [e] | null",
                b.conditions().stream().map(c -> c == null ? "null" : cond(c)).collect(Collectors.joining(" | ")));
    }

    public void testHighlights() {
        PsiFile file = myFixture.configureByText("test.js", """
                if (a) {
                  f();
                } else if (b) {
                  g();
                }
                """);
        ArcsBlock b = JsBlocks.collect(file).blocks().get(0);
        String text = file.getText();
        assertEquals("if { } else if { }", b.highlights().stream().map(r -> r.substring(text)).collect(Collectors.joining(" ")));
    }

    public void testAssignments() {
        ArcsStructure s = structure("test.js", """
                let a = 1, b;
                c = 2;
                d.e.f = 3;
                this.g = 4;
                h[0] = 5;
                i++;
                --j;
                k += 1;
                [l, m] = n;
                for (const o of p) {
                }
                """);
        assertEquals("a c d this h i j k l m o",
                s.assignments().stream().sorted(Comparator.comparingInt(ArcsAssignment::offset))
                        .map(ArcsAssignment::variable).collect(Collectors.joining(" ")));
    }

    private static String cond(ArcsCondition c) {
        return c.key() + " " + c.negated() + " " + c.variables().stream().sorted().toList();
    }

    private ArcsStructure structure(String name, String code) {
        PsiFile file = myFixture.configureByText(name, code);
        if (Boolean.getBoolean("codeblockarcs.dumpPsi")) {
            System.out.println(DebugUtil.psiToString(file, true, false));
        }
        PsiFile root = new JsArcsLanguage().root(file);
        assertNotNull(root);
        return JsBlocks.collect(root);
    }

    private void assertBlocks(String name, String code, String... expected) {
        ArcsStructure s = structure(name, code);
        String text = myFixture.getFile().getText();
        List<ArcsBlock> blocks = new ArrayList<>(s.blocks());
        blocks.sort(Comparator.comparingInt(b -> b.range().getStartOffset()));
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
