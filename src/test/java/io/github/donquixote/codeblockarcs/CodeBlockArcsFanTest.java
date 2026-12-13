package io.github.donquixote.codeblockarcs;

import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.javascript.JsArcsLanguage;
import io.github.donquixote.codeblockarcs.php.PhpArcsLanguage;

import java.util.List;

/**
 * Switch / match drawn as one arc per case / arm (the default, see {@code CodeBlockArcsHighlighter.fan}). Fixtures
 * from the prototype's sample "Switch and match" (also {@code examples/php/switch-and-match.php}, untracked).
 */
public class CodeBlockArcsFanTest extends BasePlatformTestCase {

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
            CodeBlockArcsSettings.getInstance().setTeeth(CodeBlockArcsSettings.TEETH_FUNCTIONS);
        } finally {
            super.tearDown();
        }
    }

    static final String SWITCH = """
            <?php
            function render_status($status, $user) {
              switch ($status) {
                case 'draft':
                  $label = 'Draft';
                  break;

                case 'review':
                  // A long case that falls through into the next one.
                  notify_editor($user);
                  log_review($status, $user);
                  $reviewed = TRUE;
                  // falls through
                case 'pending':
                  <pending>$label = 'Waiting';
                  break;

                case 'published':
                  if (!$user) {
                    return NULL;
                  }
                  <published>notify($user);
                  // falls through
                <archived>case 'archived':
                  if ($user->isAdmin()) {
                    $label = 'Visible';
                  }
                  else {
                    $label = 'Hidden';
                  }
                  break;

                default:
                  $label = 'Unknown';
              }
            }
            """;

    /** The caret markers in {@link #SWITCH}. */
    static final List<String> CARETS = List.of("pending", "published", "archived");

    static final String MATCH = """
            <?php
            function f($status) {
              $color = match ($status) {
                'draft' => 'grey',
                'review',
                'pending' => <pending>'yellow',
                'published' => 'green',
                'archived',
                'deleted',
                'spam' => sprintf(
                  '%s (%s)',
                  'grey',
                  <spam>$user->name,
                ),
                default => 'red',
              };
            }
            """;

    static final String JS = """
            function f(status) {
              switch (status) {
                case 'draft':
                  label = 'Draft';
                  break;
                case 'review':
                case 'pending':
                  <pending>label = 'Waiting';
                  break;
              }
            }
            """;

    static final String HEADS = """
            <?php
            function f($user, $status, $label) {
              // ")" and "{" on one line
              switch (compute_status(
                $user,
                $status,
              )) {
                case 1:
                  <one>$x = 'one';
                  break;

                case 2:
                  $x = 'two';
                  break;
              }

              // ")" and "{" on separate lines
              $size = match (strlen(
                $label
              ))
              {
                0 => <empty>'empty',
                1, 2, 3 => 'short',
                default => 'long',
              };
            }
            """;

    public void testHeads() {
        // switch: the head's own arc from the switch line (3) towards the ")) {" line (6), with its counter arc
        // starting a line above (5.5, since ")" and "{" share a line); the case arcs start in the middle of the "{"
        // line. match: the counter arc from the "))" line (19) to the "{" line (20)
        assertEquals("""
                SCOPE ACTIVE 1.50-25.50
                PLAIN ACTIVE 3.50-6.50
                PLAIN ACTIVE 6.50-14.50
                GROW EXCLUDED 10.44-11.50
                GROW ACTIVE 7.00-7.50
                PLAIN DEFAULT 17.50-20.50
                PLAIN DEFAULT 20.50-24.50
                GROW DEFAULT 21.00-21.50
                GROW DEFAULT 21.44-22.50
                GROW DEFAULT 22.44-23.50""", curves(HEADS, "one"));
        // the head's path (with its counter arc) ends where the case arcs start: same point
        PhpArcsLanguage language = new PhpArcsLanguage();
        List<float[]> points = CodeBlockArcsHighlighter.describeCurvePoints(language, language.root(myFixture.getFile()),
                myFixture.getEditor(), myFixture.getCaretOffset());
        for (int head : new int[]{1, 5}) {
            assertEquals(points.get(head)[2], points.get(head + 1)[0], 0.01f);
            assertEquals(points.get(head)[3], points.get(head + 1)[1], 0.01f);
        }
    }

    public void testSwitchCaretAfterAFallThrough() {
        // caret in the content after 'pending', which 'review' falls through into: both blue (unknown which case
        // matched), the other cases red, the blocks in their groups grey (unreachable). One neutral (PLAIN) path for
        // the start, the top turns and the vertical line, and the outer arc to "}" (line 34); one growing turn per
        // case line (from the middle of a half circle, or where the last quarter starts), excluded drawn first
        assertEquals("""
                SCOPE ACTIVE 1.50-35.50
                PLAIN ACTIVE 2.50-34.50
                GROW EXCLUDED 3.00-3.50
                GROW EXCLUDED 16.91-17.50
                GROW EXCLUDED 22.91-23.50
                GROW EXCLUDED 31.91-32.50
                GROW DEFAULT 6.91-7.50
                GROW DEFAULT 12.91-13.50
                DOTS UNREACHABLE 18.50-20.50
                DOTS UNREACHABLE 24.50-26.50
                DOTS UNREACHABLE 27.50-29.50
                DOTS UNREACHABLE 26.50-27.50""", curves(SWITCH, "pending"));
    }

    public void testSwitchCaretInAGroupsFirstCase() {
        // caret in the content of 'published', the first case of its group: green (the only way in); 'archived',
        // which it falls through into, red (the switch can't enter there to get here)
        assertEquals("""
                SCOPE ACTIVE 1.50-35.50
                PLAIN ACTIVE 2.50-34.50
                GROW EXCLUDED 3.00-3.50
                GROW EXCLUDED 6.91-7.50
                GROW EXCLUDED 12.91-13.50
                GROW EXCLUDED 22.91-23.50
                GROW EXCLUDED 31.91-32.50
                GROW ACTIVE 16.91-17.50
                DOTS DEFAULT 18.50-20.50
                DOTS DEFAULT 24.50-26.50
                DOTS DEFAULT 27.50-29.50
                DOTS DEFAULT 26.50-27.50""", curves(SWITCH, "published"));
    }

    public void testSwitchCaretOnALabel() {
        // caret on "case 'archived':": the switch entered there, so 'archived' green, 'published' red
        assertEquals("""
                SCOPE ACTIVE 1.50-35.50
                PLAIN ACTIVE 2.50-34.50
                GROW EXCLUDED 3.00-3.50
                GROW EXCLUDED 6.91-7.50
                GROW EXCLUDED 12.91-13.50
                GROW EXCLUDED 16.91-17.50
                GROW EXCLUDED 31.91-32.50
                GROW ACTIVE 22.91-23.50
                DOTS DEFAULT 18.50-20.50
                DOTS DEFAULT 24.50-26.50
                DOTS DEFAULT 27.50-29.50
                DOTS DEFAULT 26.50-27.50""", curves(SWITCH, "archived"));
    }

    public void testMatchOneArcPerArm() {
        // one arc per arm, to its first value; the caret's arm green, the others red. An arm with values on several
        // lines: its arc ends at the first value ('review', line 4), then a solid inverse S (GROWN) down to the "=>"
        // line ('pending', 5); also with only two value lines
        assertEquals("""
                SCOPE ACTIVE 1.50-16.50
                PLAIN ACTIVE 2.50-15.50
                GROW EXCLUDED 3.00-3.50
                GROW EXCLUDED 5.91-6.50
                GROW EXCLUDED 6.74-7.50
                GROWN EXCLUDED 7.50-9.50
                GROW EXCLUDED 13.91-14.50
                GROW ACTIVE 3.49-4.50
                GROWN ACTIVE 4.50-5.50""", curves(MATCH, "pending"));
        // caret in the result of the arm with three value lines: its S from 'archived' (7) to 'spam' (9) green
        assertEquals("""
                SCOPE ACTIVE 1.50-16.50
                PLAIN ACTIVE 2.50-15.50
                GROW EXCLUDED 3.00-3.50
                GROW EXCLUDED 3.49-4.50
                GROWN EXCLUDED 4.50-5.50
                GROW EXCLUDED 5.91-6.50
                GROW EXCLUDED 13.91-14.50
                GROW ACTIVE 6.74-7.50
                GROWN ACTIVE 7.50-9.50""", curves(MATCH, "spam"));
    }

    public void testGreyingCasesWhenExcluded() {
        // default: a case is greyed when it is excluded, the code under it only when no earlier case of its group
        // falls through into it. Caret in 'published': 'archived' greyed, but not the code under it; the other
        // groups whole, with their break (it is part of the next group's tag)
        assertEquals(List.of("case 'draft':", "$label = 'Draft';\n      break;",
                "case 'review':", """
                        // A long case that falls through into the next one.
                              notify_editor($user);
                              log_review($status, $user);
                              $reviewed = TRUE;
                              // falls through""",
                "case 'pending':", "$label = 'Waiting';\n      break;",
                "case 'archived':",
                "default:", "$label = 'Unknown';"), greyed(SWITCH, "published"));
        // match: a value line greyed with its comma; "=>" only with the result (the whole arm excluded)
        assertEquals(List.of("'draft'", "=> 'grey',", "'review',", "'pending'", "=> 'yellow',", "'published'",
                "=> 'green',", "default", "=> 'red',"), greyed(MATCH, "spam"));
    }

    public void testGreyingOnlyTheCode() {
        CodeBlockArcsSettings.getInstance().setCaseGrey(CodeBlockArcsSettings.CASE_GREY_NEVER);
        try {
            // cases and values never greyed; the code of excluded groups / arms, with its break / comma
            assertEquals(List.of("$label = 'Draft';\n      break;", """
                    // A long case that falls through into the next one.
                          notify_editor($user);
                          log_review($status, $user);
                          $reviewed = TRUE;
                          // falls through""", "$label = 'Waiting';\n      break;", "$label = 'Unknown';"),
                    greyed(SWITCH, "published"));
            assertEquals(List.of("'grey',", "'yellow',", "'green',", "'red',"), greyed(MATCH, "spam"));
        } finally {
            CodeBlockArcsSettings.getInstance().setCaseGrey(CodeBlockArcsSettings.CASE_GREY_EXCLUDED);
        }
    }

    private List<String> greyed(String php, String caret) {
        String text = php.replace("<" + caret + ">", "@CARET@").replaceAll("<\\w+>", "").replace("@CARET@", "<caret>");
        PsiFile file = myFixture.configureByText("test.php", text);
        PhpArcsLanguage language = new PhpArcsLanguage();
        return CodeBlockArcsHighlighter.describeGreyed(language, language.root(file), myFixture.getEditor().getDocument(),
                myFixture.getCaretOffset());
    }

    public void testJavaScriptSwitch() {
        assertEquals("""
                SCOPE ACTIVE 0.50-10.50
                PLAIN ACTIVE 1.50-9.50
                GROW EXCLUDED 2.00-2.50
                GROW DEFAULT 4.91-5.50
                GROW DEFAULT 5.91-6.50""", curves(JS, "pending", "test.js"));
    }

    public void testOneArcPerCaseGroupSetting() {
        // the other drawing: the inner block's arcs (dots), no growing lines
        CodeBlockArcsSettings.getInstance().setSwitchArcs(CodeBlockArcsSettings.SWITCH_GROUPS);
        try {
            String curves = curves(SWITCH, "pending");
            assertFalse(curves, curves.contains("GROW"));
            assertTrue(curves, curves.contains("DOTS ACTIVE"));
        } finally {
            CodeBlockArcsSettings.getInstance().setSwitchArcs(CodeBlockArcsSettings.SWITCH_CASES);
        }
    }

    /** Per curve: "LINE STYLE top-bottom" (in lines, 0 = first line), with the caret at {@code <caret>}. */
    private String curves(String php, String caret) {
        return curves(php, caret, "test.php");
    }

    private String curves(String code, String caret, String fileName) {
        String text = code.replace("<" + caret + ">", "@CARET@").replaceAll("<\\w+>", "").replace("@CARET@", "<caret>");
        PsiFile file = myFixture.configureByText(fileName, text);
        ArcsLanguage language = fileName.endsWith(".js") ? new JsArcsLanguage() : new PhpArcsLanguage();
        int offset = myFixture.getCaretOffset();
        String[] curves = CodeBlockArcsHighlighter.describeCurves(language, language.root(file), myFixture.getEditor(), offset).split("\n");
        List<String> lines = CodeBlockArcsHighlighter.describeCurveLines(language, language.root(file), myFixture.getEditor(), offset);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < curves.length; i++) {
            out.append(lines.get(i)).append(' ').append(curves[i]).append('\n');
        }
        return out.toString().strip();
    }
}
