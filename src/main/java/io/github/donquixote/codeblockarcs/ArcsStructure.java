package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.util.TextRange;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * What a language adapter reports for one file: the blocks (any order), the variable writes, the comments (their
 * ranges, any order: comment lines directly above a tag belong to its part, see {@code CodeBlockArcsHighlighter}), and
 * the ternaries (any order). Blocks on one line are reported like any other block: the engine draws no arc for them,
 * see {@code CodeBlockArcsHighlighter}.
 */
public record ArcsStructure(@NotNull List<ArcsBlock> blocks, @NotNull List<ArcsAssignment> assignments,
                            @NotNull List<TextRange> comments, @NotNull List<ArcsTernary> ternaries) {

    public ArcsStructure(@NotNull List<ArcsBlock> blocks, @NotNull List<ArcsAssignment> assignments,
                         @NotNull List<TextRange> comments) {
        this(blocks, assignments, comments, List.of());
    }

    public ArcsStructure(@NotNull List<ArcsBlock> blocks, @NotNull List<ArcsAssignment> assignments) {
        this(blocks, assignments, List.of(), List.of());
    }
}
