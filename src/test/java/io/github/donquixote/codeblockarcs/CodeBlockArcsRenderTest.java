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
        for (String glow : new String[]{"none", "functions", "methods"}) {
            settings.setGlow(glow);
            PsiFile file = myFixture.configureByText("test.php", PHP);
            PhpArcsLanguage language = new PhpArcsLanguage();
            ImageIO.write(CodeBlockArcsHighlighter.renderForTest(language, language.root(file), myFixture.getEditor(),
                    myFixture.getCaretOffset()), "png", new File(dir, "php-glow-" + glow + ".png"));
        }
        settings.setGlow(CodeBlockArcsSettings.GLOW_NONE);
    }
}
