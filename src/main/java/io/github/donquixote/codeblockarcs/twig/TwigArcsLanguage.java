package io.github.donquixote.codeblockarcs.twig;

import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiFile;
import com.jetbrains.twig.TwigFileType;
import com.jetbrains.twig.TwigLanguage;
import io.github.donquixote.codeblockarcs.ArcsLanguage;
import io.github.donquixote.codeblockarcs.ArcsStructure;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Twig adapter. Registered in {@code META-INF/codeblockarcs-twig.xml}, loaded only with the Twig plugin. Uses only the
 * Twig PSI tree: the HTML tag tree of the template is ignored (Twig and HTML blocks may interleave).
 */
public final class TwigArcsLanguage implements ArcsLanguage {

    @Override
    public @NotNull String id() {
        return "twig";
    }

    @Override
    public @NotNull String displayName() {
        return "Twig";
    }

    @Override
    public boolean isApplicable(@NotNull VirtualFile file) {
        return file.getFileType() == TwigFileType.INSTANCE;
    }

    @Override
    public @Nullable PsiFile root(@NotNull PsiFile file) {
        return file.getViewProvider().getPsi(TwigLanguage.INSTANCE);
    }

    @Override
    public @NotNull ArcsStructure structure(@NotNull PsiFile root) {
        return TwigBlocks.collect(root);
    }
}
