package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.extensions.ExtensionPointName;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Language adapter: finds the blocks of one language. Everything else (painting, branch states, greying, settings)
 * is language-neutral. Registered in an optional config file per language (e.g. {@code codeblockarcs-php.xml}), so the
 * adapter only loads when that language's plugin is installed.
 */
public interface ArcsLanguage {

    ExtensionPointName<ArcsLanguage> EP = ExtensionPointName.create("io.github.donquixote.codeblockarcs.language");

    /** Stable id, used as the settings key. Never change it once released. */
    @NotNull String id();

    /** Shown in Settings | Editor | Code Block Arcs. */
    @NotNull String displayName();

    /** Whether editors of this file get arcs. Called on the UI thread when an editor opens: must be cheap, no PSI. */
    boolean isApplicable(@NotNull VirtualFile file);

    /** The PSI tree of this language in {@code file} (e.g. from its view provider), or null. Read action. */
    @Nullable PsiFile root(@NotNull PsiFile file);

    /** All blocks of the file (any order) and its variable writes. Read action, background thread; must not modify anything. */
    @NotNull ArcsStructure structure(@NotNull PsiFile root);

    /** The enabled adapter that handles {@code file}, or null. */
    static @Nullable ArcsLanguage forFile(@NotNull VirtualFile file) {
        for (ArcsLanguage language : EP.getExtensionList()) {
            if (CodeBlockArcsSettings.getInstance().isEnabled(language.id()) && language.isApplicable(file)) {
                return language;
            }
        }
        return null;
    }

    /** Any adapter (enabled or not) that handles {@code file}: decides whether an editor gets listeners at all. */
    static boolean anyApplicable(@NotNull VirtualFile file) {
        for (ArcsLanguage language : EP.getExtensionList()) {
            if (language.isApplicable(file)) {
                return true;
            }
        }
        return false;
    }
}
