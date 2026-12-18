package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.util.TextRange;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * What a language adapter reports for one file: the blocks (any order), the variable writes, the comments (their
 * ranges, any order: comment lines directly above a tag belong to its part, see {@code CodeBlockArcsHighlighter}), and
 * the ternaries (any order), and the matching keywords of constructs that get no block (any order): per construct
 * its keywords, e.g. the tags of a Twig block on one line. Such a construct gets no arc and no states, but the caret
 * on one of its keywords highlights all of them, as for a block without {@link ArcsBlock#matches()}.
 */
public record ArcsStructure(@NotNull List<ArcsBlock> blocks, @NotNull List<ArcsAssignment> assignments,
                            @NotNull List<TextRange> comments, @NotNull List<ArcsTernary> ternaries,
                            @NotNull List<List<TextRange>> matchOnly) {

    public ArcsStructure(@NotNull List<ArcsBlock> blocks, @NotNull List<ArcsAssignment> assignments,
                         @NotNull List<TextRange> comments, @NotNull List<ArcsTernary> ternaries) {
        this(blocks, assignments, comments, ternaries, List.of());
    }

    public ArcsStructure(@NotNull List<ArcsBlock> blocks, @NotNull List<ArcsAssignment> assignments,
                         @NotNull List<TextRange> comments) {
        this(blocks, assignments, comments, List.of());
    }

    public ArcsStructure(@NotNull List<ArcsBlock> blocks, @NotNull List<ArcsAssignment> assignments) {
        this(blocks, assignments, List.of(), List.of());
    }
}
