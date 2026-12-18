package io.github.donquixote.codeblockarcs;

import java.util.List;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.LogicalPosition;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.php.PhpArcsLanguage;

/**
 * Engine behaviour (branch states, inference, matching), driven through the PHP adapter. The caret is
 * {@code <caret>}; the expected text is {@link CodeBlockArcsHighlighter#describe}: per block "line: states".
 */
public class CodeBlockArcsHighlighterTest extends BasePlatformTestCase {

    // Teeth and glow are on by default; these tests check the curves, which the teeth would replace (and move: they
    // get room), so they run without both. Switch / match: these tests check the drawing with one arc per case group
    // (the fan, one arc per case, is the default: CodeBlockArcsFanTest). The settings service is shared by all tests:
    // restore the defaults.
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        CodeBlockArcsSettings.getInstance().setGlow(CodeBlockArcsSettings.GLOW_NONE);
        CodeBlockArcsSettings.getInstance().setTeeth(CodeBlockArcsSettings.TEETH_NONE);
        CodeBlockArcsSettings.getInstance().setSwitchArcs(CodeBlockArcsSettings.SWITCH_GROUPS);
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            CodeBlockArcsSettings.getInstance().setGlow(CodeBlockArcsSettings.GLOW_METHODS); // the defaults
            CodeBlockArcsSettings.getInstance().setTeeth(CodeBlockArcsSettings.TEETH_CLASSES);
            CodeBlockArcsSettings.getInstance().setSwitchArcs(CodeBlockArcsSettings.SWITCH_CASES);
        } finally {
            super.tearDown();
        }
    }

    public void testCaretBranchAndExcluded() {
        assertStates("""
                <?php
                if ($a) {
                  foo();
                } elseif ($b) {
                  <caret>bar();
                } else {
                  baz();
                }
                """, """
                2: EXCLUDED ACTIVE EXCLUDED | conditions ACTIVE ACTIVE
                matched:""");
    }

    public void testSameConditionInferred() {
        assertStates("""
                <?php
                if ($a) {
                  <caret>foo();
                }
                if ($a) {
                  x();
                } else {
                  y();
                }
                if (!$a) {
                  z();
                }
                if ($b) {
                  if ($a) {
                    w();
                  }
                }
                """, """
                2: ACTIVE
                5: ACTIVE EXCLUDED
                10: EXCLUDED | conditions DEFAULT
                13: -
                14: INFERRED
                matched:""");
    }

    public void testElseBranchFacts() {
        assertStates("""
                <?php
                if ($a) {
                  foo();
                } elseif ($b) {
                  bar();
                } else {
                  <caret>baz();
                }
                if ($b) {
                  x();
                } elseif ($a) {
                  y();
                } else {
                  z();
                }
                """, """
                2: EXCLUDED EXCLUDED ACTIVE | conditions ACTIVE ACTIVE
                9: EXCLUDED EXCLUDED ACTIVE | conditions ACTIVE ACTIVE
                matched:""");
    }

    public void testAssignmentStopsInference() {
        assertStates("""
                <?php
                if ($a) {
                  <caret>foo();
                }
                $a = bar();
                if ($a) {
                  x();
                }
                if ($this->ok()) {
                  y();
                }
                """, """
                2: ACTIVE
                6: -
                9: -
                matched:""");
    }

    public void testOtherFunctionAndLoopNotInferred() {
        assertStates("""
                <?php
                function f($a) {
                  if ($a) {
                    <caret>foo();
                  }
                  foreach ($list as $x) {
                    if ($a) {
                      bar();
                    }
                  }
                }
                function g($a) {
                  if ($a) {
                    baz();
                  }
                }
                """, """
                2: ACTIVE
                3: ACTIVE
                6: -
                7: -
                12: -
                13: -
                matched:""");
    }

    public void testSwitchFallThrough() {
        assertStates("""
                <?php
                switch ($a) {
                  case 1:
                    foo();
                    break;
                  case 2:
                    bar();
                  case 3:
                    <caret>baz();
                    break;
                  default:
                    qux();
                }
                """, """
                2: ACTIVE
                3: EXCLUDED ACTIVE EXCLUDED
                matched:
                detail 3: opens DEFAULT DEFAULT | segs DEFAULT ACTIVE""");
    }

    public void testTryActiveCatchesUndecided() {
        assertStates(TRY.replace("<t>", "<caret>"), """
                2: ACTIVE DEFAULT DEFAULT ACTIVE
                matched:""");
    }

    public void testCatchActivatesTryAndExcludesOtherCatches() {
        assertStates(TRY.replace("<a>", "<caret>"), """
                2: ACTIVE ACTIVE EXCLUDED ACTIVE
                matched:""");
    }

    public void testFinallyActivatesTry() {
        assertStates(TRY.replace("<f>", "<caret>"), """
                2: ACTIVE DEFAULT DEFAULT ACTIVE
                matched:""");
    }

    public void testMatchArm() {
        assertStates("""
                <?php
                $x = match ($a) {
                  1 => 'a',
                  2 => <caret>'b',
                  default => 'c',
                };
                """, """
                2: ACTIVE
                3: EXCLUDED ACTIVE EXCLUDED
                matched:""");
    }

    /**
     * The caret in a condition: only the condition is active, and the branches before it are excluded (their
     * conditions were false). On the rest of a tag, nothing has a state.
     */
    public void testCaretInCondition() {
        assertStates("""
                <?php
                if ($<caret>a) {
                  foo();
                } else {
                  bar();
                }
                """, """
                2: DEFAULT DEFAULT | conditions ACTIVE
                matched:""");
        assertStates(ELSEIF.replace("($b)", "($<caret>b)"), """
                2: EXCLUDED DEFAULT DEFAULT | conditions ACTIVE ACTIVE
                9: EXCLUDED ACTIVE | conditions ACTIVE
                matched:""");
        assertEquals(List.of("foo();", "x();"), greyed(ELSEIF.replace("($b)", "($<caret>b)")));
        // on the keyword: no states
        assertStates(ELSEIF.replace("elseif", "else<caret>if"), """
                2: -
                9: -
                matched: if { } elseif { } else { }""");
        // right after the "{": in the content
        assertStates("""
                <?php
                if ($a) {<caret>
                  foo();
                } else {
                  bar();
                }
                """, """
                2: ACTIVE EXCLUDED
                matched: if { } else { }""");
    }

    private static final String ELSEIF = """
            <?php
            if ($a) {
              foo();
            } elseif ($b) {
              bar();
            } else {
              baz();
            }
            if ($a) {
              x();
            } else {
              y();
            }
            """;

    /** The conditions after the caret's branch are not evaluated: greyed like the excluded branches. */
    public void testConditionsAfterCaretBranchGreyed() {
        assertEquals(List.of("$b", "bar();", "baz();", "y();"), greyed(ELSEIF.replace("foo();", "<caret>foo();")));
        assertEquals(List.of("foo();", "baz();", "x();"), greyed(ELSEIF.replace("bar();", "<caret>bar();")));
        // in an inferred block too: with the caret in "x();", the first block is decided by "$a"
        assertEquals(List.of("$b", "bar();", "baz();", "y();"), greyed(ELSEIF.replace("x();", "<caret>x();")));
    }

    /** A block on one line has no arc, but its excluded branches are greyed like those of any other block. */
    public void testSingleLineBlockGreyed() {
        String line = "if ($a > $b) {return 1;} elseif ($a < $b) {    return -1;  } else {    return <caret>0;  }";
        assertEquals(List.of("return 1;", "return -1;"), greyed("<?php\nfunction f($a, $b) {\n  " + line + "\n}\n"));
        assertEquals(List.of("return 1;", "return -1;"), greyed("<?php\n" + line + "\n"));
        // the condition over several lines, both branches on the last line
        assertEquals(List.of("print 'not both';"), greyed("""
                <?php
                if (
                  $a > 0
                ) { print '<caret>both'; } else { print 'not both'; }
                """));
        assertEquals(List.of("case 1:", "print 'one'; break;", "default:", "return 'many';"), greyed("""
                <?php
                function describe(int $code): string {
                  switch ($code) { case 1: print 'one'; break; case 2: case 3: print '<caret>few'; break; default: return 'many'; }
                  return 'known';
                }
                """));
    }

    private List<String> greyed(String php) {
        PsiFile file = myFixture.configureByText("test.php", php);
        PhpArcsLanguage language = new PhpArcsLanguage();
        return CodeBlockArcsHighlighter.describeGreyed(language, language.root(file), myFixture.getEditor().getDocument(),
                myFixture.getCaretOffset());
    }

    public void testCaretInIndentationBeforeElse() {
        assertStates("""
                <?php
                if ($a) {
                  foo();
                }
                <caret>  else {
                  bar();
                }
                """, """
                2: -
                matched:""");
    }

    public void testCaretAfterClosingBraceBeforeElseLine() {
        assertStates("""
                <?php
                if ($a) {
                  foo();
                }<caret>
                else {
                  bar();
                }
                """, """
                2: -
                matched: if { } else { }""");
    }

    public void testCaretInIndentationBeforeIf() {
        assertStates("""
                <?php
                function f() {
                <caret>  if ($a) {
                    foo();
                  }
                }
                """, """
                2: ACTIVE
                3: -
                matched:""");
    }

    public void testCaretAfterEndBraceHasNoStates() {
        assertStates("""
                <?php
                if ($a) {
                  foo();
                } else {
                  bar();
                }  // done<caret>
                baz();
                """, """
                2: -
                matched:""");
    }

    public void testCaretAfterBreakStaysInGroup() {
        assertStates("""
                <?php
                switch ($a) {
                  case 1:
                    foo();
                    break;<caret>
                  case 2:
                    bar();
                    break;
                }
                """, """
                2: ACTIVE
                3: ACTIVE EXCLUDED
                matched:""");
    }

    public void testBlankLineAfterBreakIsInNoCase() {
        assertStates("""
                <?php
                switch ($a) {
                  case 1:
                    foo();
                    break;
                <caret>
                  case 2:
                    bar();
                    break;
                }
                """, """
                2: ACTIVE
                3: -
                matched:""");
    }

    private static final String COMMENTS = """
            <?php
            // Not about the if (blank line below).

            // About the if.
            <c0>if ($a) {
              foo();
            }
            <c1>
            // Other option:
            <c2>// Bla bla
            else {
              bar();
            }
            """;

    public void testLinesBetweenClosingBraceAndElse() {
        // between two branches the caret is in no branch's content: no states
        assertStates(COMMENTS.replace("<c1>", "<caret>"), """
                5: -
                matched:""");
        assertStates(COMMENTS.replace("<c2>", "<caret>"), """
                5: -
                matched:""");
    }

    public void testCommentAboveIfHasNoStates() {
        assertStates(COMMENTS.replace("// About the if.", "// About<caret> the if."), """
                5: -
                matched:""");
        assertStates(COMMENTS.replace("// Not about", "// Not<caret> about"), """
                5: -
                matched:""");
    }

    public void testCommentSeparatedFromElseByBlankLine() {
        assertStates("""
                <?php
                if ($a) {
                  foo();
                }
                // About nothing<caret>.

                else {
                  bar();
                }
                """, """
                2: -
                matched:""");
    }

    /**
     * Only an if / elseif / else needs the caret in a branch's content. The arc of a function, loop or class stands for
     * the whole construct: the caret on its head is in it.
     */
    public void testCaretOnHeadOfNonConditionalBlock() {
        assertStates("""
                <?php
                function f($<caret>a) {
                  foreach ($a as $x) {
                    foo($x);
                  }
                }
                """, """
                2: ACTIVE
                3: -
                matched:""");
        assertStates("""
                <?php
                function f($a) {
                  foreach ($<caret>a as $x) {
                    foo($x);
                  }
                }
                """, """
                2: ACTIVE
                3: ACTIVE
                matched:""");
    }

    public void testCaretInIndentationBeforeModifiers() {
        assertStates("""
                <?php
                class A {
                <caret>  public function m() {
                    return 1;
                  }
                }
                """, """
                3: ACTIVE
                matched:""");
    }

    public void testMethodWithAttributeNotActiveWithCaretInLaterMethod() {
        // the attribute part "always runs" with the method, but only with the caret in the method
        assertStates("""
                <?php
                class A {
                  #[Inject]
                  public function __construct() {
                    $x = 1;
                  }
                  public function foo() {
                    <caret>bar();
                  }
                }
                class B {}
                """, """
                2: ACTIVE
                3: -
                7: ACTIVE
                11: -
                matched:""");
    }

    public void testStatesStopAtTheInnermostFunction() {
        // only the closure and the blocks inside it get states: the if around it and the enclosing function stay
        // as if the caret were outside them (no active branch, no excluded else, no facts for the second if)
        assertStates("""
                <?php
                function outer($a) {
                  if ($a) {
                    $f = function () {
                      if ($b) {
                        <caret>x();
                      }
                      else {
                        y();
                      }
                    };
                  }
                  else {
                    z();
                  }
                  if ($a) {
                    w();
                  }
                }
                """, """
                2: -
                3: -
                4: ACTIVE
                5: ACTIVE EXCLUDED
                16: -
                matched:""");
    }

    public void testMethodActivatesItsClassButNothingAroundIt() {
        // user decision: the class of the caret's method is active too, but not the function around the class
        assertStates("""
                <?php
                function make() {
                  if ($a) {
                    class A {
                      public function foo() {
                        <caret>bar();
                      }
                    }
                  }
                }
                class B {}
                """, """
                2: -
                3: -
                4: ACTIVE
                5: ACTIVE
                11: -
                matched:""");
    }

    public void testFunctionAroundMethodWithAttributeNotActive() {
        // the attribute part of the enclosing method "always runs" with it, but the method is not the caret's function
        assertStates("""
                <?php
                class A {
                  #[Inject]
                  public function foo() {
                    $f = function () {
                      <caret>bar();
                    };
                  }
                }
                class B {}
                """, """
                2: -
                3: -
                5: ACTIVE
                10: -
                matched:""");
    }

    public void testCaretBeforeSameLineAttributeIsNotOnTheMethod() {
        assertStates("""
                <?php
                class A {
                <caret>  #[Pure] public function m() {
                    return 1;
                  }
                }
                """, """
                3: -
                matched:""");
    }

    public void testCaretBeforeReadonlyFinalClass() {
        assertStates("""
                <?php
                class A {}
                <caret>readonly final class B {
                  public $x;
                }
                """, """
                2: -
                3: ACTIVE
                matched:""");
    }

    public void testFallThroughOpeningStates() {
        assertStates(STEPS.replace("<b>", "<caret>"), """
                2: ACTIVE
                3: ACTIVE EXCLUDED
                matched: case break
                detail 3: opens EXCLUDED ACTIVE EXCLUDED | segs EXCLUDED ACTIVE ACTIVE""");
        assertStates(STEPS.replace("<db>", "<caret>"), """
                2: ACTIVE
                3: ACTIVE EXCLUDED
                matched:
                detail 3: opens DEFAULT DEFAULT EXCLUDED | segs DEFAULT ACTIVE ACTIVE""");
        assertStates(STEPS.replace("<da>", "<caret>"), """
                2: ACTIVE
                3: ACTIVE EXCLUDED
                matched:
                detail 3: opens ACTIVE EXCLUDED EXCLUDED | segs ACTIVE ACTIVE ACTIVE""");
    }

    private static final String STEPS = """
            <?php
            switch ($step) {
              case 'a':
                <da>do_a();
              <b>case 'b':
                <db>do_b();
              case 'c':
                do_c();
                break;
              default:
                do_nothing();
            }
            """;

    public void testCurvesDrupalElse() {
        // if arc to "}", blue counter arc "}" -> "else", else arc (positions in line heights)
        assertCurves("""
                <?php
                if ($a) {
                  <caret>foo();
                }
                else {
                  bar();
                }
                """, """
                ACTIVE 1.50-3.50
                EXCLUDED 4.50-6.50
                DEFAULT 3.50-4.50""");
    }

    /** A block on one line gets no arc (user decision), also not a switch or a closure; the block around it does. */
    public void testNoCurvesForSingleLineBlocks() {
        assertCurves("""
                <?php
                if ($a) {
                  if ($b) { <caret>foo(); } else { bar(); }
                  switch ($c) { case 1: break; default: baz(); }
                  $f = function () { return 1; };
                }
                """, """
                ACTIVE 1.50-5.50""");
    }

    public void testCurvesSwitchSeparateAndJoined() {
        // caret in do_a(): opening of a + shared curve green, openings of b / c red, default group red
        String php = STEPS.replaceAll("<\\w+>", "").replace("do_a();", "<caret>do_a();");
        String separate = """
                ACTIVE 1.50-11.50
                ACTIVE 2.50-3.09
                ACTIVE 3.09-5.09
                ACTIVE 5.09-7.09
                ACTIVE 7.09-8.50
                EXCLUDED 4.50-5.09
                EXCLUDED 6.50-7.09
                EXCLUDED 9.50-10.50""";
        assertCurves(php, separate);
        CodeBlockArcsSettings.getInstance().setCaseJoints(true);
        try {
            assertCurves(php, separate + "\nDEFAULT 8.50-9.50"); // counter arc break; -> default
        } finally {
            CodeBlockArcsSettings.getInstance().setCaseJoints(false);
        }
    }

    public void testCurvesMatchArms() {
        // arm with two condition lines: two (blue) openings, shared curve green from where 'review' joins; tiny radii
        assertCurves("""
                <?php
                $x = match ($a) {
                  'draft',
                  'review' => <caret>'grey',
                  'published' => 'green',
                  default => 'red',
                };
                """, """
                ACTIVE 1.50-6.50
                DEFAULT 2.50-2.75
                DEFAULT 2.75-3.75
                ACTIVE 3.75-4.00
                DEFAULT 3.50-3.75
                EXCLUDED 4.25-4.75
                EXCLUDED 5.25-5.75""");
    }

    public void testCurvesAttributeArc() {
        // default: half circle at the attribute line, counter arc to "class B {", body arc; all green (caret inside)
        assertCurves("""
                <?php
                class A {}
                #[Attr]
                class B {
                  <caret>public $x;
                }
                """, """
                ACTIVE 2.25-2.75
                ACTIVE 3.50-5.50
                ACTIVE 2.75-3.50""");
    }

    public void testCurvesCasesAligned() {
        // user decision: a case indented further than the others gets its arc aligned with theirs (same x), plus a
        // longer connector, not an arc further right. Two equally tall cases (half circles, room to the left).
        String php = """
                <?php
                          switch ($x) {
                            case 1:
                              a();
                              break;
                                case 2:
                                  b();
                                  break;
                          }
                """;
        PsiFile file = myFixture.configureByText("test.php", php);
        PhpArcsLanguage language = new PhpArcsLanguage();
        String curves = CodeBlockArcsHighlighter.describeCurves(language, language.root(file), myFixture.getEditor(), 0);
        List<Float> lefts = CodeBlockArcsHighlighter.describeCurveLefts(language, language.root(file), myFixture.getEditor(), 0);
        assertEquals(curves, 3, lefts.size()); // the switch, case 1, case 2
        assertTrue(curves + "\n" + lefts, lefts.get(1) > lefts.get(0)); // half circles, not at the left limit
        assertEquals(curves + "\n" + lefts, lefts.get(1), lefts.get(2), 0.01f);
    }

    public void testNestedRadiusAtMostTheParents() {
        // user decision: a nested curve's radius is at most its parent branch's, so with the code indented by one
        // step per level, each nested curve stays one indent right of its parent's (not a nest step, 3px, as when
        // all of them reached for the gutter). Indented once, so that the function's curve has room for a radius.
        String php = """
                <?php
                    function f($a, $b) {
                        if ($a) {
                            if ($b) {
                                x();
                                x();
                                x();
                                x();
                                x();
                            }
                            x();
                            x();
                        }
                        x();
                        x();
                    }
                """;
        PsiFile file = myFixture.configureByText("test.php", php);
        PhpArcsLanguage language = new PhpArcsLanguage();
        String curves = CodeBlockArcsHighlighter.describeCurves(language, language.root(file), myFixture.getEditor(), 0);
        List<Float> lefts = CodeBlockArcsHighlighter.describeCurveLefts(language, language.root(file), myFixture.getEditor(), 0);
        assertEquals(curves, 3, lefts.size()); // function, outer if, inner if
        float indent = 4 * myFixture.getEditor().getComponent().getFontMetrics(
                myFixture.getEditor().getColorsScheme().getFont(com.intellij.openapi.editor.colors.EditorFontType.PLAIN)).charWidth(' ');
        assertEquals(curves + "\n" + lefts, indent, lefts.get(1) - lefts.get(0), 0.5f);
        assertEquals(curves + "\n" + lefts, indent, lefts.get(2) - lefts.get(1), 0.5f);
    }

    public void testNonConditionalPartsAreThinLines() {
        // user decision: loops, the outer block of a switch, try and finally get a thin solid line (PLAIN; loops a
        // double line by default, DOUBLE); the case groups, the catch, the if and the joints next to the catch stay
        // dotted; the function keeps its own line
        String php = """
                <?php
                function f($list, $a) {
                  foreach ($list as $x) {
                    x();
                  }
                  switch ($a) {
                    case 1:
                      a();
                      break;
                    case 2:
                      b();
                      break;
                  }
                  try {
                    t();
                  }
                  catch (E $e) {
                    c();
                  }
                  finally {
                    z();
                  }
                  try {
                    t();
                  }
                  finally {
                    z();
                  }
                  if ($a) {
                    y();
                  }
                }
                """;
        PsiFile file = myFixture.configureByText("test.php", php);
        PhpArcsLanguage language = new PhpArcsLanguage();
        String curves = CodeBlockArcsHighlighter.describeCurves(language, language.root(file), myFixture.getEditor(), 0);
        assertEquals(curves, List.of(
                "SCOPE",
                "DOUBLE", // foreach
                "PLAIN", // switch
                "DOTS", "DOTS", // case groups
                "PLAIN", "DOTS", "PLAIN", // try, catch, finally
                "DOTS", "DOTS", // counter arcs try / catch, catch / finally
                "PLAIN", "PLAIN", // try, finally
                "PLAIN", // counter arc try / finally
                "DOTS"), // if
                CodeBlockArcsHighlighter.describeCurveLines(language, language.root(file), myFixture.getEditor(), 0));
    }

    public void testLoopDoubleLineGetsRoom() {
        // a loop's double line reaches 1px further left than a single line, so the loop's curve keeps 1px more from
        // the left edge of the arcs' area, and the blocks inside it 1px more from its curve (2px in all); the loop
        // indented, so that its curve reaches that edge; the if not indented (squeezed against the loop's curve);
        // both long, so that their curves reach their limits
        String php = """
                <?php
                            foreach ($list as $x) {
                            if ($x) {
                            x();
                            x();
                            x();
                            x();
                            x();
                            x();
                            }
                            x();
                            x();
                            }
                """;
        PsiFile file = myFixture.configureByText("test.php", php);
        PhpArcsLanguage language = new PhpArcsLanguage();
        Editor editor = myFixture.getEditor();
        CodeBlockArcsSettings settings = CodeBlockArcsSettings.getInstance();
        assertEquals(List.of("DOUBLE", "DOTS"), CodeBlockArcsHighlighter.describeCurveLines(language, language.root(file), editor, 0));
        List<Float> dbl = CodeBlockArcsHighlighter.describeCurveLefts(language, language.root(file), editor, 0);
        try {
            settings.setLoopLines(CodeBlockArcsSettings.LOOPS_SINGLE);
            assertEquals(List.of("PLAIN", "DOTS"), CodeBlockArcsHighlighter.describeCurveLines(language, language.root(file), editor, 0));
            List<Float> single = CodeBlockArcsHighlighter.describeCurveLefts(language, language.root(file), editor, 0);
            assertEquals(single + " " + dbl, single.get(0) + 1, dbl.get(0), 0.01f);
            assertEquals(single + " " + dbl, single.get(1) + 2, dbl.get(1), 0.01f);
        } finally {
            settings.setLoopLines(CodeBlockArcsSettings.LOOPS_DOUBLE);
        }
    }

    public void testTeethReplaceTheFunctionLineAndGetRoom() {
        // with teeth, the function's line is not drawn (the teeth are the arc), and the function's curve keeps the
        // teeth's length from the left edge of the arcs' area (room for the teeth); indented, so that the function's
        // curve reaches that edge
        String php = """
                <?php
                            function f($a) {
                              if ($a) {
                                x();
                              }
                              x();
                              x();
                              x();
                            }
                """;
        PsiFile file = myFixture.configureByText("test.php", php);
        PhpArcsLanguage language = new PhpArcsLanguage();
        CodeBlockArcsSettings settings = CodeBlockArcsSettings.getInstance();
        List<Float> before = CodeBlockArcsHighlighter.describeEdgeLefts(language, language.root(file), myFixture.getEditor(), 0);
        try {
            settings.setTeeth(CodeBlockArcsSettings.TEETH_FUNCTIONS);
            assertEquals(List.of("DOTS"),
                    CodeBlockArcsHighlighter.describeCurveLines(language, language.root(file), myFixture.getEditor(), 0));
            List<Float> after = CodeBlockArcsHighlighter.describeEdgeLefts(language, language.root(file), myFixture.getEditor(), 0);
            assertEquals(before + " " + after, before.get(0) + 5, after.get(0), 0.01f);
        } finally {
            settings.setTeeth(CodeBlockArcsSettings.TEETH_NONE);
        }
    }

    public void testCurvesFitToVisibleCode() {
        // "arcs follow the code": laid out as if the columns scrolled out of view weren't there (shift = scroll
        // position). Connectors end at the text's left edge at most, nested arcs stay nested and move left.
        String php = """
                <?php
                function f($a, $b) {
                        if ($a) {
                                if ($b) {
                                        x();
                                }
                        }
                }
                """;
        PsiFile file = myFixture.configureByText("test.php", php);
        PhpArcsLanguage language = new PhpArcsLanguage();
        Editor editor = myFixture.getEditor();
        List<Float> lefts = CodeBlockArcsHighlighter.describeCurveLefts(language, language.root(file), editor, 0);
        List<float[]> none = CodeBlockArcsHighlighter.describeCurveSpans(language, language.root(file), editor, 0, 0);
        float textStart = none.get(none.size() - 1)[0];
        assertEquals(3, lefts.size()); // function, outer if, inner if
        for (int i = 0; i < lefts.size(); i++) {
            assertEquals(lefts.get(i), none.get(i)[0], 0.01f); // no shift: the same as without the setting
        }
        float space = editor.logicalPositionToXY(new LogicalPosition(0, 1)).x - textStart;

        // scrolled by 8 columns: the inner if's lines (16 and 24 columns) still show their indentation partly
        List<float[]> some = CodeBlockArcsHighlighter.describeCurveSpans(language, language.root(file), editor, 0,
                Math.round(8 * space));
        for (int i = 0; i < 3; i++) {
            assertTrue(i + ": " + some.get(i)[1] + " vs " + none.get(i)[1], some.get(i)[1] <= none.get(i)[1] + 0.01f);
        }
        assertTrue(some.get(2)[1] < none.get(2)[1] - space); // the inner if's connectors moved left
        assertTrue(some.get(2)[1] > textStart); // its code is still visible: not clamped

        // scrolled far: every connector ends at the text's left edge, and no arc is further right than before (the test
        // editor has no gutter, so here they are all squeezed at the edge, like unindented code)
        List<float[]> far = CodeBlockArcsHighlighter.describeCurveSpans(language, language.root(file), editor, 0, 10000);
        for (int i = 0; i < 3; i++) {
            assertTrue(i + ": " + far.get(i)[1], far.get(i)[1] <= textStart);
            assertTrue(i + ": " + far.get(i)[0], far.get(i)[0] <= none.get(i)[0] + 0.01f);
        }
    }

    public void testCurvesOutsideClipSkipped() {
        // painting builds only the curves of blocks that reach into the painted area: for every window of lines, the
        // curves drawn there must be the same as when building them for the whole file
        StringBuilder php = new StringBuilder("<?php\n\nclass A {\n\n");
        for (int m = 0; m < 3; m++) {
            php.append("  /**\n   * Doc comment.\n   */\n  public function m").append(m).append("($x) {\n")
                    .append("    switch ($x) {\n");
            for (int c = 0; c < 6; c++) {
                php.append("      case ").append(c).append(":\n        if ($a) {\n          f();\n        }\n")
                        .append("        else {\n          g();\n        }\n        break;\n\n");
            }
            php.append("    }\n  }\n\n");
        }
        php.append("}\n\nclass B {\n  function n() {\n    if (<caret>$a) {\n      f();\n    }\n  }\n}\n");
        PsiFile file = myFixture.configureByText("test.php", php.toString());
        PhpArcsLanguage language = new PhpArcsLanguage();
        int lh = myFixture.getEditor().getLineHeight();
        int lines = myFixture.getEditor().getDocument().getLineCount();
        int offset = myFixture.getCaretOffset();
        for (int from = 0; from < lines; from += 3) {
            for (int height : new int[]{1, 7}) {
                java.awt.Rectangle clip = new java.awt.Rectangle(-1000, from * lh, 3000, height * lh);
                String full = CodeBlockArcsHighlighter.describeCurvesIn(language, language.root(file),
                        myFixture.getEditor(), offset, clip, false);
                String skipped = CodeBlockArcsHighlighter.describeCurvesIn(language, language.root(file),
                        myFixture.getEditor(), offset, clip, true);
                assertEquals("lines " + from + " + " + height, full, skipped);
            }
        }
    }

    public void testCurvesMissingEnd() {
        // the else branch runs to the bottom of its last line (5.00) and stays open there (indented: room for arcs)
        assertCurves("""
                <?php
                        if ($a) {
                          foo();
                        } else {
                          <caret>bar();
                """, """
                EXCLUDED 1.50-3.50
                ACTIVE 3.50-5.00""");
        assertEquals(List.of("turn-turn", "turn-open"), curveEnds());
    }

    public void testCurvesMissingStart() {
        // the stray } comes down from the top of the first code line (1.00), the function closed before it
        assertCurves("""
                <?php
                        function f() {
                            foo();
                          }
                          <caret>bar();
                        }
                        baz();
                """, """
                ACTIVE 1.00-5.50
                DEFAULT 1.50-3.50""");
        assertEquals(List.of("open-turn", "turn-turn"), curveEnds());
    }

    public void testMissingEndIsNoTag() {
        // the caret at the end of the unclosed block's content: inside it, but not on a tag
        assertStates("""
                <?php
                if ($a) {
                  foo();
                } else {
                  bar();<caret>
                """, """
                2: EXCLUDED ACTIVE | conditions ACTIVE
                matched:""");
        assertStates("""
                <?php
                if ($a) {
                  foo();
                } el<caret>se {
                  bar();
                """, """
                2: -
                matched: if { } else {""");
    }

    private List<String> curveEnds() {
        PhpArcsLanguage language = new PhpArcsLanguage();
        return CodeBlockArcsHighlighter.describeCurveEnds(language, language.root(myFixture.getFile()), myFixture.getEditor(),
                myFixture.getCaretOffset());
    }

    private void assertCurves(String php, String expected) {
        PsiFile file = myFixture.configureByText("test.php", php);
        PhpArcsLanguage language = new PhpArcsLanguage();
        assertEquals(expected.strip(), CodeBlockArcsHighlighter.describeCurves(language, language.root(file), myFixture.getEditor(),
                myFixture.getCaretOffset()));
    }

    private static final String TRY = """
            <?php
            try {
              <t>foo();
            }
            catch (A $e) {
              <a>bar();
            }
            catch (B $e) {
              baz();
            }
            finally {
              <f>qux();
            }
            <x>after();
            """;

    public void testTryAndFinallyNotActiveAfterTheBlock() {
        // user decision: try and finally are active only with the caret in the block; after it, they tell little
        assertStates(TRY.replace("<x>", "<caret>"), """
                2: -
                matched:""");
        assertStates("""
                <?php
                try {
                  foo();
                }
                catch (A $e) {
                  bar();
                }
                <caret>after();
                """, """
                2: -
                matched:""");
    }

    public void testTryBeforeAFunctionStaysDefault() {
        // the function's code runs when it is called, not where it is declared: the try may not have run before it
        assertStates("""
                <?php
                try {
                  connect();
                }
                catch (E $e) {
                  log($e);
                }
                function report() {
                  <caret>echo 'done';
                }
                """, """
                2: -
                8: ACTIVE
                matched:""");
    }

    public void testUnreachableInsideExcluded() {
        assertStates("""
                <?php
                if ($a) {
                  <caret>foo();
                } else {
                  foreach ($x as $y) {
                    if ($y) {
                      bar();
                    }
                  }
                }
                """, """
                2: ACTIVE EXCLUDED
                5: UNREACHABLE
                6: UNREACHABLE
                matched:""");
    }

    public void testUnreachableCurvesAreGrey() {
        assertCurves("""
                <?php
                if ($a) {
                  <caret>foo();
                } else {
                  foreach ($x as $y) {
                    bar();
                  }
                }
                """, """
                ACTIVE 1.50-3.50
                EXCLUDED 3.50-7.50
                UNREACHABLE 4.50-6.50""");
    }

    public void testMatchedOnElseLine() {
        assertStates("""
                <?php
                if ($a) {
                  foo();
                }
                el<caret>se {
                  bar();
                }
                """, """
                2: -
                matched: if { } else { }""");
    }

    public void testMatchedInnermost() {
        assertStates("""
                <?php
                function f() {
                  if ($a) {
                    foo();
                  <caret>}
                }
                """, """
                2: ACTIVE
                3: ACTIVE
                matched: if { }""");
    }

    /**
     * if / else, try / catch / finally, classes (user decisions 2026-12-15): the caret on any keyword or brace (or right
     * next to it) highlights all of them; not on the condition, the indentation or the rest of the end tag's line.
     */
    public void testMatchingKeywordsTrigger() {
        String php = """
                <?php
                <1>if ($<2>a) {
                  foo();
                } <3>else <4>{
                  try {
                    bar();
                  } <5>catch (E $e) {
                    baz();
                  }<6>
                }<7>  // done<8>
                class A {}
                <9>class B {
                }
                """;
        assertEquals("matched: if { } else { }", matched(php, 1));
        assertEquals("matched:", matched(php, 2));
        assertEquals("matched: if { } else { }", matched(php, 3));
        assertEquals("matched: if { } else { }", matched(php, 4));
        assertEquals("matched: try { } catch { }", matched(php, 5));
        assertEquals("matched: try { } catch { }", matched(php, 6));
        assertEquals("matched: if { } else { }", matched(php, 7));
        assertEquals("matched:", matched(php, 8));
        assertEquals("matched: class { }", matched(php, 9));
    }

    public void testMatchingKeywordsAdjacentBraces() {
        // between two braces: the one before the caret (as the IDE's brace matching), then the one after it
        String php = """
                <?php
                <3>foreach ($xs as $x) {
                  if ($b) {
                    foo();
                  }<1>}<2>
                """;
        assertEquals("matched: if { }", matched(php, 1));
        assertEquals("matched: foreach { }", matched(php, 2));
        assertEquals("matched: foreach { }", matched(php, 3));
    }

    private String matched(String php, int marker) {
        return describeMatched(php.replace("<" + marker + ">", "<caret>").replaceAll("<\\d>", ""));
    }

    private String describeMatched(String php) {
        PsiFile file = myFixture.configureByText("test.php", php.replaceAll("<\\d>", ""));
        PhpArcsLanguage language = new PhpArcsLanguage();
        String described = CodeBlockArcsHighlighter.describe(language, language.root(file),
                myFixture.getEditor().getDocument(), myFixture.getCaretOffset());
        return described.lines().filter(l -> l.startsWith("matched:")).findFirst().orElseThrow();
    }

    private void assertStates(String php, String expected) {
        PsiFile file = myFixture.configureByText("test.php", php.replaceAll("<(t|a|f|x|b|da|db|c0|c1|c2)>", ""));
        int offset = myFixture.getCaretOffset();
        Document document = myFixture.getEditor().getDocument();
        PhpArcsLanguage language = new PhpArcsLanguage();
        assertEquals(expected, CodeBlockArcsHighlighter.describe(language, language.root(file), document, offset));
    }

    public void testClassBackground() {
        // Per line: tint far right in the upper / lower half, then just left of the first character. The class is
        // tinted from the middle of its first line to the middle of its last; the method (with its doc comment from
        // the "/" on) keeps the regular background; left of the method and of the doc comment it is tinted.
        String php = """
                <?php
                class A {
                    private $x;

                    /**
                     * Doc.
                     */
                    public function f() {
                        return 1;
                    }
                }
                class B {}
                """;
        PsiFile file = myFixture.configureByText("test.php", php);
        PhpArcsLanguage language = new PhpArcsLanguage();
        assertEquals("""
                1: .. .
                2: .T .
                3: TT T
                4: TT -
                5: .. T
                6: .. .
                7: .. .
                8: .. T
                9: .. .
                10: .T .
                11: T. T
                12: .. .
                13: .. -""", CodeBlockArcsHighlighter.describeTint(language, language.root(file), myFixture.getEditor()));
    }

    public void testClassBackgroundSingleClass() {
        // one class per file: no class arc, so no background
        PsiFile file = myFixture.configureByText("test.php", """
                <?php
                class A {
                    public function f() {
                        return 1;
                    }
                }
                """);
        PhpArcsLanguage language = new PhpArcsLanguage();
        String tint = CodeBlockArcsHighlighter.describeTint(language, language.root(file), myFixture.getEditor());
        assertFalse(tint, tint.contains("T"));
    }
}
