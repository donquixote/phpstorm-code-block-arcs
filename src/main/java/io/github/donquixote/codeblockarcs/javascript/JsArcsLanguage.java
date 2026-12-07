package io.github.donquixote.codeblockarcs.javascript;

import com.intellij.lang.Language;
import com.intellij.lang.javascript.JSLanguageDialect;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.fileTypes.LanguageFileType;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiFile;
import io.github.donquixote.codeblockarcs.ArcsLanguage;
import io.github.donquixote.codeblockarcs.ArcsStructure;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * JavaScript and TypeScript adapter (one settings switch; also JSX / TSX: all JavaScript dialects). Registered in
 * {@code META-INF/codeblockarcs-javascript.xml}, loaded only with the JavaScript plugin. Only files whose own language
 * is a JavaScript dialect: no {@code <script>} in HTML / Twig / PHP files (injected; user decision for the first
 * version), no Vue / Svelte files.
 */
public final class JsArcsLanguage implements ArcsLanguage {

    @Override
    public @NotNull String id() {
        return "javascript";
    }

    @Override
    public @NotNull String displayName() {
        return "JavaScript and TypeScript";
    }

    @Override
    public boolean isApplicable(@NotNull VirtualFile file) {
        FileType type = file.getFileType();
        return type instanceof LanguageFileType l && l.getLanguage() instanceof JSLanguageDialect;
    }

    @Override
    public @Nullable PsiFile root(@NotNull PsiFile file) {
        Language base = file.getViewProvider().getBaseLanguage();
        return base instanceof JSLanguageDialect ? file.getViewProvider().getPsi(base) : null;
    }

    @Override
    public @NotNull ArcsStructure structure(@NotNull PsiFile root) {
        return JsBlocks.collect(root);
    }
}
