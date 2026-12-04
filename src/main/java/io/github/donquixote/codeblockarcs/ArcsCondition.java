package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.util.TextRange;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

/**
 * Condition of an if/elseif branch, for inference: two conditions with the same {@code key} are the same (or each
 * other's negation, if {@code negated} differs).
 *
 * @param key       normalized text of the condition without its negation, e.g. tokens joined by single spaces,
 *                  outer parentheses removed. Opaque: no logic beyond equality.
 * @param negated   whether the condition is {@code not key} / {@code !key}. Only strip a negation that applies to the
 *                  whole condition ({@code !$a && $b} is {@code (!$a) && $b}: keep it opaque).
 * @param range     the condition text in the document (highlighted when it decided another block).
 * @param variables names of the variables it reads: an {@link ArcsAssignment} of one of them between two blocks
 *                  stops inference between them.
 */
public record ArcsCondition(@NotNull String key, boolean negated, @NotNull TextRange range,
                            @NotNull Set<String> variables) {
}
