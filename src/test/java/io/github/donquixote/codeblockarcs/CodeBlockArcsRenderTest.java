package io.github.donquixote.codeblockarcs;

import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.donquixote.codeblockarcs.php.PhpArcsLanguage;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;

/**
 * Not a check: renders samples into PNG files for a real look, only with {@code -Dcodeblockarcs.render=<directory>}
 * (e.g. {@code ./gradlew test --tests '*RenderTest' -Dcodeblockarcs.render=/tmp/render}).
 */
public class CodeBlockArcsRenderTest extends BasePlatformTestCase {

    private static final String PHP = """
            <?php
            class Shop {
                private $items = [];

                #[Inject]
                public function add($item) {
                    if ($item->price > 0) {
                        $this->items[] = $item;
                    }
                    else {
                        throw new \\Exception();
                    }
                }

                public function total() {
                    return array_reduce($this->items, function ($sum, $item) {
                        return $sum + $item->price;
                    }, 0);
                }
            }

            function helper($list) {
                foreach ($list as $x) {
                    try {
                        <caret>x($x);
                    }
                    catch (A $e) {
                        log($e);
                    }
                }
            }
            class B {}
            """;

    public void testRender() throws IOException {
        String dir = System.getProperty("codeblockarcs.render");
        if (dir == null) {
            return;
        }
        CodeBlockArcsSettings settings = CodeBlockArcsSettings.getInstance();
        String[][] variants = {{"none", "none"}, {"functions", "none"}, {"methods", "none"}, {"none", "functions"},
                {"none", "classes"}, {"methods", "classes"}, {"methods", "functions", "nobg"}};
        for (String[] v : variants) {
            settings.setGlow(v[0]);
            settings.setTeeth(v[1]);
            settings.setClassBackground(v.length < 3);
            PsiFile file = myFixture.configureByText("test.php", PHP);
            PhpArcsLanguage language = new PhpArcsLanguage();
            ImageIO.write(CodeBlockArcsHighlighter.renderForTest(language, language.root(file), myFixture.getEditor(),
                    myFixture.getCaretOffset()), "png", new File(dir, "php-glow-" + v[0] + "-teeth-" + v[1] + (v.length < 3 ? "" : "-" + v[2]) + ".png"));
        }
        settings.setGlow(CodeBlockArcsSettings.GLOW_METHODS); // the defaults
        settings.setTeeth(CodeBlockArcsSettings.TEETH_CLASSES);
        settings.setClassBackground(true);
    }

    /** Switch / match as one arc per case (the fan), with the caret in some of the cases. */
    public void testRenderSwitch() throws IOException {
        String dir = System.getProperty("codeblockarcs.render");
        if (dir == null) {
            return;
        }
        for (String caret : CodeBlockArcsFanTest.CARETS) {
            String text = CodeBlockArcsFanTest.SWITCH.replace("<" + caret + ">", "@CARET@").replaceAll("<\\w+>", "")
                    .replace("@CARET@", "<caret>");
            PsiFile file = myFixture.configureByText("test.php", text);
            PhpArcsLanguage language = new PhpArcsLanguage();
            ImageIO.write(CodeBlockArcsHighlighter.renderForTest(language, language.root(file), myFixture.getEditor(),
                    myFixture.getCaretOffset()), "png", new File(dir, "php-switch-" + caret + ".png"));
        }
    }

    /** Loops: double line (default) and single line. */
    public void testRenderLoops() throws IOException {
        String dir = System.getProperty("codeblockarcs.render");
        if (dir == null) {
            return;
        }
        String php = """
                <?php
                function nested(array $matrix): array {
                  $result = [];
                  foreach ($matrix as $y => $row) {
                    foreach ($row as $x => $cell) {
                      for ($k = 0; $k < $cell; $k++) {
                        while ($cell > 10) {
                          <caret>$cell = intdiv($cell, 2);
                        }
                        $result[$y][$x][] = $k;
                      }
                    }
                  }
                  return $result;
                }

                function mixed(array $nodes, bool $deep): int {
                  $count = 0;
                  if ($deep) {
                    foreach ($nodes as $node) {
                      if (!$node->isPublished()) {
                        continue;
                      }
                      do {
                        $count++;
                      } while ($count < 3);
                    }
                  }
                  while ($job = array_shift($nodes)) {
                    try {
                      $job->run();
                    }
                    finally {
                      $job->release();
                    }
                  }
                  return $count;
                }
                """;
        CodeBlockArcsSettings settings = CodeBlockArcsSettings.getInstance();
        PsiFile file = myFixture.configureByText("test.php", php);
        PhpArcsLanguage language = new PhpArcsLanguage();
        for (String mode : new String[]{CodeBlockArcsSettings.LOOPS_DOUBLE, CodeBlockArcsSettings.LOOPS_SINGLE}) {
            settings.setLoopLines(mode);
            ImageIO.write(CodeBlockArcsHighlighter.renderForTest(language, language.root(file), myFixture.getEditor(),
                    myFixture.getCaretOffset()), "png", new File(dir, "php-loops-" + mode + ".png"));
        }
        settings.setLoopLines(CodeBlockArcsSettings.LOOPS_DOUBLE);
    }

    /** Match arms with values on several lines (the inverse S). */
    public void testRenderMatch() throws IOException {
        String dir = System.getProperty("codeblockarcs.render");
        if (dir == null) {
            return;
        }
        String text = CodeBlockArcsFanTest.MATCH.replace("<spam>", "@CARET@").replaceAll("<\\w+>", "")
                .replace("@CARET@", "<caret>");
        PsiFile file = myFixture.configureByText("test.php", text);
        PhpArcsLanguage language = new PhpArcsLanguage();
        ImageIO.write(CodeBlockArcsHighlighter.renderForTest(language, language.root(file), myFixture.getEditor(),
                myFixture.getCaretOffset()), "png", new File(dir, "php-match-spam.png"));
    }

    /**
     * Switch / match heads over several lines. Each file in its own test: in one test the fixture reuses the editor,
     * whose painters keep the state of the first file.
     */
    public void testRenderSwitchHeads() throws IOException {
        String dir = System.getProperty("codeblockarcs.render");
        if (dir == null) {
            return;
        }
        for (String caret : java.util.List.of("one")) {
            String text = CodeBlockArcsFanTest.HEADS.replace("<" + caret + ">", "@CARET@").replaceAll("<\\w+>", "")
                    .replace("@CARET@", "<caret>");
            PsiFile file = myFixture.configureByText("test.php", text);
            PhpArcsLanguage language = new PhpArcsLanguage();
            ImageIO.write(CodeBlockArcsHighlighter.renderForTest(language, language.root(file), myFixture.getEditor(),
                    myFixture.getCaretOffset()), "png", new File(dir, "php-heads-" + caret + ".png"));
        }
    }
}
