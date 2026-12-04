package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.util.TextRange;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * What a language adapter reports for one file: the blocks (any order), the variable writes, and the comments (their
 * ranges, any order: comment lines directly above a tag belong to its part, see {@code CodeBlockArcsHighlighter}).
 */
public record ArcsStructure(@NotNull List<ArcsBlock> blocks, @NotNull List<ArcsAssignment> assignments,
                            @NotNull List<TextRange> comments) {

    public ArcsStructure(@NotNull List<ArcsBlock> blocks, @NotNull List<ArcsAssignment> assignments) {
        this(blocks, assignments, List.of());
    }
}
