package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.util.TextRange;
import org.jetbrains.annotations.NotNull;

/**
 * A ternary {@code a ? b : c}: the ranges of its two branches, from their first to their last character
 * ({@code whenTrue} = {@code b}, {@code whenFalse} = {@code c}). Ternaries get no arcs; with the caret in one branch,
 * the engine greys out the other one. Not reported: the short ternary {@code a ?: b}, which has only one branch.
 */
public record ArcsTernary(@NotNull TextRange whenTrue, @NotNull TextRange whenFalse) {
}
