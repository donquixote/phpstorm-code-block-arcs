package io.github.donquixote.codeblockarcs.php;

import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.fileTypes.LanguageFileType;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiFile;
import com.jetbrains.php.lang.PhpLanguage;
import io.github.donquixote.codeblockarcs.ArcsLanguage;
import io.github.donquixote.codeblockarcs.ArcsStructure;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** PHP adapter. Registered in {@code META-INF/codeblockarcs-php.xml}, loaded only with the PHP plugin. */
public final class PhpArcsLanguage implements ArcsLanguage {

    @Override
    public @NotNull String id() {
        return "php";
    }

    @Override
    public @NotNull String displayName() {
        return "PHP";
    }

    @Override
    public boolean isApplicable(@NotNull VirtualFile file) {
        FileType type = file.getFileType();
        return type instanceof LanguageFileType l && l.getLanguage() == PhpLanguage.INSTANCE;
    }

    @Override
    public @Nullable PsiFile root(@NotNull PsiFile file) {
        return file.getViewProvider().getPsi(PhpLanguage.INSTANCE);
    }

    @Override
    public @NotNull ArcsStructure structure(@NotNull PsiFile root) {
        return PhpBlocks.collect(root);
    }
}
