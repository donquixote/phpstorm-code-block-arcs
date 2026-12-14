package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.util.TextRange;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A block as reported by a language adapter: a construct with one or more branches, e.g. if/elseif/else, a loop, a
 * function body. Language-neutral; the engine computes nesting from the ranges.
 *
 * @param range        the whole construct; must contain all tags. Used for nesting (containment) and "caret inside".
 * @param kind         what the block means for condition inference, see {@link Kind}.
 * @param tags         delimiters in document order: the header of each branch, then the end. {@code n} branches have
 *                     {@code n + 1} tags. The content of branch {@code k} is the text between tag {@code k} and tag
 *                     {@code k + 1}; it is what gets greyed out when the branch is excluded.
 *                     E.g. {@code if ($a) {} / {@code } elseif ($b) {} / {@code } else {} / {@code }}.
 *                     The caret anywhere in a tag (or right after it) highlights the block's {@code highlights}.
 * @param anchors      per tag, the offset whose line the curve attaches to (usually the keyword: in Drupal style
 *                     {@code }\nelse {} the tag starts at the brace, but the curve should meet the {@code else} line).
 * @param fallsThrough null if the branches exclude each other (if/elseif/else). Otherwise, per branch, whether it may
 *                     continue into the next one (switch cases without break, try into catch/finally): branches
 *                     connected this way to the caret's branch are not excluded.
 * @param alsoActive   null, or per branch: the index of another branch that certainly ran too when this one runs
 *                     (shown active along with the caret's branch), or -1. E.g. catch / finally → the try.
 * @param alwaysRuns   null, or per branch: whether it runs whenever the block is reached (finally). Shown active
 *                     when the caret is in the block, or after it while the block is certainly reached.
 * @param conditions   for {@link Kind#CONDITIONAL}: per branch, its condition, or null for the final else.
 *                     Null for other kinds.
 * @param highlights   what to highlight as "matching" when the caret is on one of the tags, e.g. the keywords and
 *                     braces (Twig: the whole tags). Empty: no matching highlight for this block.
 * @param endAnchors   null (= {@code anchors}), or per tag the offset whose line the previous branch's curve ends
 *                     on: the {@code }} before an {@code else} on the next line, the {@code break;} before the next
 *                     {@code case}, the comma after a match arm. Where it is on another line than the anchor, the two
 *                     curves are joined by a counter arc.
 * @param labels       null, or per branch the ranges of its case labels / match conditions; a branch with labels on
 *                     several lines gets one opening arc per line (parallel opening arcs) and one closing arc.
 * @param caseGroups   whether the branches are switch case groups / match arms (their joints are a setting).
 * @param openStart    the start tag is missing (a stray end tag, e.g. while typing): the first tag is an empty
 *                     placeholder where the enclosing content starts; the first branch's curve comes down from the
 *                     top of that line as a vertical line. The placeholder is not highlighted or caret-sensitive.
 * @param openEnd      the end tag is missing (unclosed block): the last tag is an empty placeholder where the block's
 *                     content ends; the last branch's curve runs down to the bottom of that line without closing.
 * @param classLike    a class (interface, enum, ...) rather than a function: drawn with a fainter line (see
 *                     {@link #asClass()}).
 * @param heads        null, or per branch its {@link Head} (a parameter list or condition over several lines), or null.
 *                     With the setting, such a branch is drawn as two arcs: the head and the body (see {@link Head}).
 * @param alternatives null, or per branch whether it is one of several alternatives of which at most one runs, among
 *                     branches that otherwise don't exclude each other ({@code fallsThrough}): the catch clauses of a
 *                     try. With the caret in one of them, the others are excluded (see {@link #withAlternatives}).
 * @param nonConditional null, or per branch whether it is not conditional: a loop's body (not the {@code else} of
 *                     Twig's {@code for ... else}), the outer block of a switch / match (not the case groups / arms),
 *                     try and finally (not catch), Twig's other blocks ({@code block}, {@code embed}, ...). Drawn as
 *                     a thin faint solid line instead of dots (see {@link #withNonConditional}).
 * @param cases        null, or for the outer block of a switch / match (from its keyword to its closing brace): which
 *                     one it is. Its case groups / arms are the block with {@code caseGroups} directly inside it; with
 *                     the setting, they are drawn as one arc per case / arm from this block's first line (see
 *                     {@link #withCases}).
 * @param branchEnds   null, or per branch where its content ends, where that is inside the next tag: a switch case
 *                     group's {@code break;} / {@code return ...;} (the next group's tag starts there, since its arc
 *                     ends on that line), a match arm's comma. The content is greyed out up to there (see
 *                     {@link #withBranchEnds}).
 * @param exits        null, or the exit keywords of a function / loop and where the caret shows them (see
 *                     {@link Exits}).
 */
public record ArcsBlock(@NotNull TextRange range, @NotNull Kind kind, @NotNull List<TextRange> tags,
                        int @NotNull [] anchors, boolean @Nullable [] fallsThrough, int @Nullable [] alsoActive,
                        boolean @Nullable [] alwaysRuns,
                        @Nullable List<@Nullable ArcsCondition> conditions, @NotNull List<TextRange> highlights,
                        int @Nullable [] endAnchors, @Nullable List<List<TextRange>> labels, boolean caseGroups,
                        boolean openStart, boolean openEnd, boolean classLike, @Nullable List<@Nullable Head> heads,
                        boolean @Nullable [] alternatives, boolean @Nullable [] nonConditional,
                        @Nullable Cases cases, int @Nullable [] branchEnds, @Nullable Exits exits) {

    /**
     * A branch's head over several lines: a function's parameter list or the condition of an if / elseif / loop, from
     * {@code open} ({@code (}) to {@code close} ({@code )}); {@code bodyStart}: the {@code {} (or {@code :}) after it.
     * With the setting, the branch's curve is drawn in two parts: from its tag to the line of {@code close}, and from
     * the line of {@code bodyStart} to the branch's end. Where both lines are the same, the parts meet in a point at
     * 45° each (a sideways heart); otherwise they are joined like {@code }} / {@code else}. The branch stays one
     * branch for its states. {@code open} and {@code close} are highlighted with the block's keywords.
     */
    public record Head(@NotNull TextRange open, @NotNull TextRange close, int bodyStart) {
    }

    /**
     * The exit points of a function ({@code return}, {@code throw}, {@code yield}, {@code exit} / {@code die}) or a loop
     * (the {@code break} / {@code continue} that leave or continue it), not those of nested functions / loops.
     * {@code keywords}: only the keywords, not their values (the IDE's own exit point highlighting, with the caret on
     * an exit keyword, highlights the whole statement). {@code areas}: where the caret shows them, along with the
     * block's matching highlight: the keyword and name of a declaration / loop (not its parameters or condition), its
     * {@code {} and its end tag. An area preceded only by indentation counts from its line's start, one that ends where
     * the end tag ends counts to its line's end (user decisions 2026-12-14).
     */
    public record Exits(@NotNull List<TextRange> areas, @NotNull List<TextRange> keywords) {
    }

    /** What the outer block of a switch / match is (see {@link #cases}). */
    public enum Cases {
        /** A switch: one arc per line with case labels (two labels on one line share it). */
        SWITCH,
        /** A match: one arc per arm, to its first value. */
        MATCH
    }

    /** Without heads. */
    public ArcsBlock(@NotNull TextRange range, @NotNull Kind kind, @NotNull List<TextRange> tags,
                     int @NotNull [] anchors, boolean @Nullable [] fallsThrough, int @Nullable [] alsoActive,
                     boolean @Nullable [] alwaysRuns,
                     @Nullable List<@Nullable ArcsCondition> conditions, @NotNull List<TextRange> highlights,
                     int @Nullable [] endAnchors, @Nullable List<List<TextRange>> labels, boolean caseGroups,
                     boolean openStart, boolean openEnd, boolean classLike) {
        this(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights, endAnchors, labels,
                caseGroups, openStart, openEnd, classLike, null, null, null, null, null, null);
    }

    /** Role in condition inference. */
    public enum Kind {
        /** if/elseif/else: has {@link #conditions}; its branches can be decided by facts from the caret's blocks. */
        CONDITIONAL,
        /** A loop: facts from outside don't apply inside (another iteration), and vice versa. */
        LOOP,
        /** Own variables (function, macro): facts don't cross it. */
        SCOPE,
        /** Anything else (try, switch, ...): transparent for facts, but makes "certainly reached" uncertain. */
        OTHER
    }

    /** Both tags present. */
    public ArcsBlock(@NotNull TextRange range, @NotNull Kind kind, @NotNull List<TextRange> tags,
                     int @NotNull [] anchors, boolean @Nullable [] fallsThrough, int @Nullable [] alsoActive,
                     boolean @Nullable [] alwaysRuns,
                     @Nullable List<@Nullable ArcsCondition> conditions, @NotNull List<TextRange> highlights,
                     int @Nullable [] endAnchors, @Nullable List<List<TextRange>> labels, boolean caseGroups) {
        this(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights, endAnchors, labels,
                caseGroups, false, false, false);
    }

    /** Without end anchors, labels and case groups. */
    public ArcsBlock(@NotNull TextRange range, @NotNull Kind kind, @NotNull List<TextRange> tags,
                     int @NotNull [] anchors, boolean @Nullable [] fallsThrough, int @Nullable [] alsoActive,
                     boolean @Nullable [] alwaysRuns,
                     @Nullable List<@Nullable ArcsCondition> conditions, @NotNull List<TextRange> highlights) {
        this(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights, null, null, false,
                false, false, false);
    }

    /** The same block with a missing start or end tag, see {@link #openStart} / {@link #openEnd}. */
    public ArcsBlock withOpen(boolean openStart, boolean openEnd) {
        return new ArcsBlock(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights,
                endAnchors, labels, caseGroups, openStart, openEnd, classLike, heads, alternatives, nonConditional, cases,
                branchEnds, exits);
    }

    /** The same block marked as a class (see {@link #classLike}). */
    public ArcsBlock asClass() {
        return new ArcsBlock(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights,
                endAnchors, labels, caseGroups, openStart, openEnd, true, heads, alternatives, nonConditional, cases,
                branchEnds, exits);
    }

    /** The same block with the given heads (see {@link #heads}); unchanged if none of them is non-null. */
    public ArcsBlock withHeads(@NotNull List<@Nullable Head> heads) {
        if (heads.stream().allMatch(java.util.Objects::isNull)) {
            return this;
        }
        return new ArcsBlock(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights,
                endAnchors, labels, caseGroups, openStart, openEnd, classLike, heads, alternatives, nonConditional, cases,
                branchEnds, exits);
    }

    /** The same block with the given alternatives (see {@link #alternatives}). */
    public ArcsBlock withAlternatives(boolean @Nullable [] alternatives) {
        return new ArcsBlock(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights,
                endAnchors, labels, caseGroups, openStart, openEnd, classLike, heads, alternatives, nonConditional, cases,
                branchEnds, exits);
    }

    /** The same block with the given non-conditional branches (see {@link #nonConditional}). */
    public ArcsBlock withNonConditional(boolean @Nullable [] nonConditional) {
        return new ArcsBlock(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights,
                endAnchors, labels, caseGroups, openStart, openEnd, classLike, heads, alternatives, nonConditional, cases,
                branchEnds, exits);
    }

    /** The same block as the outer block of a switch / match (see {@link #cases}). */
    public ArcsBlock withCases(@Nullable Cases cases) {
        return new ArcsBlock(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights,
                endAnchors, labels, caseGroups, openStart, openEnd, classLike, heads, alternatives, nonConditional, cases,
                branchEnds, exits);
    }

    /** The same block with the given content ends (see {@link #branchEnds}). */
    public ArcsBlock withBranchEnds(int @Nullable [] branchEnds) {
        return new ArcsBlock(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights,
                endAnchors, labels, caseGroups, openStart, openEnd, classLike, heads, alternatives, nonConditional, cases,
                branchEnds, exits);
    }

    /** The same block with the given exit points (see {@link #exits}); unchanged if there are no keywords. */
    public ArcsBlock withExits(@Nullable Exits exits) {
        if (exits == null || exits.keywords().isEmpty() || exits.areas().isEmpty()) {
            return this;
        }
        return new ArcsBlock(range, kind, tags, anchors, fallsThrough, alsoActive, alwaysRuns, conditions, highlights,
                endAnchors, labels, caseGroups, openStart, openEnd, classLike, heads, alternatives, nonConditional, cases,
                branchEnds, exits);
    }

    /** The same block with all branches non-conditional (see {@link #nonConditional}). */
    public ArcsBlock asNonConditional() {
        boolean[] all = new boolean[branchCount()];
        java.util.Arrays.fill(all, true);
        return withNonConditional(all);
    }

    /** The same block with a head for branch {@code branch} only (null: unchanged). */
    public ArcsBlock withHead(int branch, @Nullable Head head) {
        if (head == null) {
            return this;
        }
        List<Head> list = new java.util.ArrayList<>(java.util.Collections.nCopies(branchCount(), null));
        list.set(branch, head);
        return withHeads(list);
    }

    public ArcsBlock {
        if (endAnchors != null && endAnchors.length != tags.size()) {
            throw new IllegalArgumentException("one end anchor per tag");
        }
        if (labels != null && labels.size() != tags.size() - 1) {
            throw new IllegalArgumentException("one label list per branch");
        }
        if (openStart && openEnd) {
            throw new IllegalArgumentException("a block can't miss both its start and its end");
        }
        if (anchors.length != tags.size()) {
            throw new IllegalArgumentException("one anchor per tag");
        }
        if (fallsThrough != null && fallsThrough.length != tags.size() - 1) {
            throw new IllegalArgumentException("one fallsThrough flag per branch");
        }
        if (alsoActive != null && alsoActive.length != tags.size() - 1) {
            throw new IllegalArgumentException("one alsoActive index per branch");
        }
        if (alwaysRuns != null && alwaysRuns.length != tags.size() - 1) {
            throw new IllegalArgumentException("one alwaysRuns flag per branch");
        }
        if ((kind == Kind.CONDITIONAL) != (conditions != null)) {
            throw new IllegalArgumentException("conditions exactly for CONDITIONAL blocks");
        }
        if (conditions != null && conditions.size() != tags.size() - 1) {
            throw new IllegalArgumentException("one condition per branch");
        }
        if (nonConditional != null && nonConditional.length != tags.size() - 1) {
            throw new IllegalArgumentException("one nonConditional flag per branch");
        }
        if (alternatives != null && alternatives.length != tags.size() - 1) {
            throw new IllegalArgumentException("one alternatives flag per branch");
        }
        if (branchEnds != null && branchEnds.length != tags.size() - 1) {
            throw new IllegalArgumentException("one branch end per branch");
        }
        if (heads != null && heads.size() != tags.size() - 1) {
            throw new IllegalArgumentException("one head per branch");
        }
    }

    public int branchCount() {
        return tags.size() - 1;
    }
}
