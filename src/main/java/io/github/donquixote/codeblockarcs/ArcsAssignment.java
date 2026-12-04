package io.github.donquixote.codeblockarcs;

import org.jetbrains.annotations.NotNull;

/** A write to a variable ({@code $a = ...}, {@code {% set a %}}), at {@code offset}. See {@link ArcsCondition#variables()}. */
public record ArcsAssignment(int offset, @NotNull String variable) {
}
