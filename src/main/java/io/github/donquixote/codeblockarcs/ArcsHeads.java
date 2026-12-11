package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Finds {@link ArcsBlock.Head}s for adapters of languages with parenthesized parameter lists and conditions. */
public final class ArcsHeads {

    private ArcsHeads() {
    }

    /**
     * The first {@code (} at or after {@code from} and its matching {@code )}, both before {@code bodyStart} (the
     * {@code {} or {@code :} of the body), if they are on different lines; else null. Leaves are compared by their
     * text, so parentheses inside strings and comments (single leaves) don't count.
     */
    public static @Nullable ArcsBlock.Head find(@NotNull PsiElement context, int from, int bodyStart) {
        PsiElement open = null;
        int depth = 0;
        for (PsiElement leaf = context.getContainingFile().findElementAt(from);
             leaf != null && leaf.getTextRange().getStartOffset() < bodyStart; leaf = PsiTreeUtil.nextLeaf(leaf)) {
            if (leaf instanceof PsiWhiteSpace || leaf instanceof PsiComment || leaf.getTextRange().getStartOffset() < from) {
                continue;
            }
            String t = leaf.getText();
            if ("(".equals(t)) {
                if (open == null) {
                    open = leaf;
                }
                depth++;
            } else if (")".equals(t) && open != null && --depth == 0) {
                CharSequence text = context.getContainingFile().getViewProvider().getContents();
                int a = open.getTextRange().getStartOffset();
                int b = leaf.getTextRange().getStartOffset();
                return StringUtil.offsetToLineNumber(text, a) == StringUtil.offsetToLineNumber(text, b) ? null
                        : new ArcsBlock.Head(open.getTextRange(), leaf.getTextRange(), bodyStart);
            }
        }
        return null;
    }
}
