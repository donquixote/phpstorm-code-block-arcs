package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.LogicalPosition;
import com.intellij.openapi.editor.colors.ColorKey;
import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.editor.ex.EditorEx;
import com.intellij.openapi.editor.ex.EditorGutterComponentEx;
import com.intellij.openapi.editor.ex.util.EditorUtil;
import com.intellij.openapi.editor.Caret;
import com.intellij.openapi.editor.markup.CustomHighlighterOrder;
import com.intellij.openapi.editor.markup.CustomHighlighterRenderer;
import com.intellij.openapi.editor.markup.HighlighterLayer;
import com.intellij.openapi.editor.markup.HighlighterTargetArea;
import com.intellij.openapi.editor.markup.LineMarkerRendererEx;
import com.intellij.openapi.editor.markup.MarkupModel;
import com.intellij.openapi.editor.markup.RangeHighlighter;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.intellij.util.concurrency.AppExecutorUtil;
import com.intellij.util.ui.ImageUtil;
import com.intellij.util.ui.UIUtil;
import com.intellij.ui.scale.JBUIScale;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Language-neutral engine: shows the blocks reported by an {@link ArcsLanguage} as dotted curves left of their tags,
 * one curve per branch:
 * <pre>
 *  ╭ if ($a) {
 *  │   ...
 *  ╰╮} else {     (an inverted "3" for if/else)
 *  ╭╯  ...
 *  ╰ }
 * </pre>
 * A branch curve is a half circle if it fits between the tag and the left limit, otherwise a vertical line with a
 * quarter circle at each end. The available space is the indentation plus the gutter up to its free area left of the
 * icons; nested curves stay a step right of the curve of the branch they are in, and their radius is at most that
 * curve's.
 *
 * <p>Blocks without the caret: blue. Blocks with the caret: the caret's branch green (thicker dots), the branches
 * that cannot run together with it red, their content greyed out. The caret's conditions decide other conditional
 * blocks with the same condition (see {@link #branchStates}). With the caret on a tag, the block's keywords/braces
 * (as reported by the adapter) are highlighted.
 *
 * <p>Painting: the curves are computed in editor content coordinates. A {@link CustomHighlighterRenderer} paints them
 * in the text area; a {@link LineMarkerRendererEx} at {@code Position.CUSTOM} paints the same paths shifted by the gutter
 * width, so negative x lands in the gutter (whose right edge touches the text area's x = 0).
 *
 * <p>Class background (optional, see {@link #classTint}): painted under everything else, in the text area by a
 * {@link CustomHighlighterRenderer} with {@code BEFORE_BACKGROUND} order (the editor fills the default background
 * first and then the caret row, selection and highlight backgrounds over it), in the gutter by a line marker
 * renderer on the lowest layer (gutter line markers are painted in layer order, before icons, folding markers and
 * line numbers).
 *
 * <p>Copied from Twig Arcs' {@code TwigArcsHighlighter}: painting and inference unchanged, Twig PSI and tag
 * backgrounds removed, conditions / scopes / assignments now come from the language adapter.
 */
final class CodeBlockArcsHighlighter {

    private static final Key<State> STATE_KEY = Key.create("io.github.donquixote.codeblockarcs.state");

    /**
     * The matching keywords: below the IDE's brace matching ({@code BraceHighlightingHandler.LAYER} = SELECTION + 1),
     * so a matched brace pair shows on top of them (user, 2026-12-15).
     */
    private static final int LAYER = HighlighterLayer.SELECTION - 1;
    /** Class background painters: below every other highlighter (in the gutter: under VCS change markers too). */
    private static final int TINT_LAYER = 0;
    /** Right edge of the class background (content coordinates; clipped by the component). */
    private static final float FAR_RIGHT = 1_000_000f;
    /**
     * Greying of excluded branches must beat syntax colors, including the IDE's semantic highlighting (e.g. PHP's
     * "$this" and method calls), which is on ADDITIONAL_SYNTAX: on the same layer either may win. Below warnings and
     * errors, so those still show in excluded code.
     */
    private static final int EXCLUDED_TEXT_LAYER = HighlighterLayer.ADDITIONAL_SYNTAX + 1;

    /* Geometry in px (unscaled). */
    /** Space between the gutter's free area start and the outermost curves. */
    private static final int PAD_LEFT = 1;
    /** Minimum distance between a curve and the curves nested in it. */
    private static final int NEST_STEP = 3;
    /** Space between the curve/connector end and the tag. */
    private static final int TAG_GAP = 2;
    /** Dot size and space between dots (edge to edge): blocks without the caret and other branches. */
    private static final float DOT = 1.5f;
    private static final float DOT_GAP = 2.5f;
    /** Dot size and space between dots: the caret's branch. */
    private static final float DOT_ACTIVE = 2.5f;
    private static final float DOT_GAP_ACTIVE = 1.5f;
    /*
     * Functions, methods, classes (SCOPE blocks): a thin, faint solid line in the same colors, so the many long
     * function arcs don't dominate the control structures (user decision). 1px + opacity rather than a sub-pixel
     * width: looks the same at every screen scaling.
     */
    private static final float SCOPE_LINE = 1f;
    private static final float SCOPE_LINE_ACTIVE = 1.5f;
    private static final float SCOPE_ALPHA = 0.6f;
    /** Classes: fainter than functions (user decision). */
    private static final float CLASS_ALPHA = 0.35f;
    /*
     * Non-conditional blocks and parts (loops, the outer block of a switch / match, try and finally, Twig's other
     * blocks; user decision 2026-12-13): a solid line like function arcs, but always 1px and fainter. 1px + opacity
     * rather than the prototype's 0.75px, for the same reason as above.
     */
    private static final float PLAIN_LINE = 1f;
    private static final float PLAIN_ALPHA = 0.3f;
    private static final float PLAIN_ALPHA_ACTIVE = 0.4f;
    /*
     * Loops as a double line (setting, default; user decision 2026-12-14): two PLAIN lines (width, opacity) LOOP_GAP
     * apart. Room: the loop's nesting limit and that of the blocks inside it grow by what a double line reaches further
     * to each side than a single one, (PLAIN_LINE + LOOP_GAP) / 2, so squeezed double lines keep NEST_STEP between them.
     */
    private static final float LOOP_GAP = 1f;

    /**
     * How a curve is drawn: round dots, or a thin solid line (functions, methods; classes fainter; non-conditional
     * blocks and parts thinner and fainter still, see {@link ArcsBlock#nonConditional}).
     */
    private enum Line {
        DOTS, SCOPE, CLASS, PLAIN,
        /** A loop's body: two PLAIN lines, LOOP_GAP apart (setting {@link CodeBlockArcsSettings#getLoopLines()}). */
        DOUBLE,
        /**
         * The turn into a case of a switch / match drawn as one arc per case (user decision 2026-12-14): a solid line
         * that starts like the PLAIN line it leaves (its width, opacity and the color of {@link Curve#from}) and grows
         * towards the case: to the dots' width, full opacity and the case's color.
         */
        GROW,
        /** Solid, with the end values of a {@link #GROW} line in its style (the dots' width, full opacity). */
        GROWN
    }
    /*
     * Glow (setting, user decisions 2026-12-13): on the outside (left) of function arcs, in the arc's color, at
     * GLOW_ALPHA next to the arc, fading out over one line height (soft: alpha * (1 - d / width)^2). Painted in bands
     * of GLOW_BAND px, widest first; overlapping glows combine by their maximum (see paintGlow).
     */
    private static final float GLOW_ALPHA = 0.2f;
    private static final float GLOW_BAND = 1.5f;

    /*
     * Teeth (setting, user decisions 2026-12-13): triangles like a shark's teeth along the outside (left) of function
     * arcs (and inside, right, of class arcs), replacing the line: bases on the curve, as wide as the spacing (+ a
     * little overlap, no seams), tips TEETH_LENGTH out. In a curve at most its radius long, 1/2 of it on its inside;
     * from one place to the next the length grows by at most TEETH_GROWTH per px; a shortened tooth is narrower in
     * proportion (at least TEETH_MIN_SCALE), and the narrower teeth sit closer together, so the row stays closed.
     */
    private static final float TEETH_SPACING = 5f;
    private static final float TEETH_LENGTH = 5f;
    private static final float TEETH_OVERLAP = 0.3f;
    private static final float TEETH_GROWTH = 0.5f;
    private static final float TEETH_MIN_SCALE = 0.25f;
    /** Spacing of the samples along an outline at which the teeth's length is computed. */
    private static final float TEETH_SAMPLE = 0.5f;

    /** Space between a counter arc's dots and the code (user decision: 2px). */
    private static final float COUNTER_GAP = 2f;

    /**
     * A block (see {@link ArcsBlock}) placed in the tree. {@code tagLines}: lines of the tags' anchors.
     * {@code parent}: index of the enclosing block, or -1. {@code scope}: index of the nearest enclosing LOOP or
     * SCOPE block, or -1 (facts only apply between blocks with the same scope).
     *
     * <p>Caret-sensitive areas (user rules), for all blocks except an if / elseif / else, whose states need the caret
     * in a branch's content (see {@link #stateBranch}), and for the branch of the parent that holds a block: a tag
     * preceded only by indentation counts from the start of its line;
     * the end tag counts to the end of its line ({@code caretRange}: where the caret is "inside" the block).
     * {@code bounds}: where each branch starts for the caret. Where the
     * previous part ends on one line and the next starts on another ({@code }} / {@code else}, {@code break;} /
     * {@code case}, {@code ,} / next arm), the next branch starts at its keyword line, so the caret after the
     * {@code }} or {@code break;} is still in the part that ends there. The lines in between (blank lines, comments)
     * belong to no part ({@code gaps}): there, the caret is not inside the block, like after its final {@code }}.
     * Except comment lines directly above a tag (no blank line in between; user rule): they belong to the part below
     * (above {@code else} / {@code case} / an arm: that branch; above the first tag, e.g. {@code if}: the block).
     *
     * <p>{@code endLines}: per tag, the line where the previous branch's curve ends ({@code tagLines}: where the next
     * one starts); different lines get a counter arc between them. {@code openLines} / {@code openEnds}: per branch,
     * null or (with labels on two or more lines) the lines of its parallel opening arcs and the end offset of the
     * last label on each.
     *
     * <p>{@code openStart} / {@code openEnd}: the first / last tag is a placeholder for a missing tag (see
     * {@link ArcsBlock#openStart()}); it is not highlighted.
     *
     * <p>{@code docLine}: the first of the comment lines directly above the block (its doc comment), or -1.
     *
     * <p>{@code heads}: null, or per branch null or {line of the head's {@code )}, line of the body's {@code {}}: the
     * branch is drawn in two parts (see {@link ArcsBlock.Head}; only with the setting).
     *
     * <p>{@code cases}: the outer block of a switch / match (see {@link ArcsBlock#cases()}). {@code fanHead}: null, or
     * for such a block with a head over several lines {line of its {@code )}, line of its {@code {}}: drawn by
     * {@link #fan} (always, not with the setting for heads; the drawing with one arc per case group has no head arc).
     * {@code labels}, {@code branchEnds}: see {@link ArcsBlock}.
     *
     * <p>{@code matches}: the matching rules (see {@link ArcsBlock.Match}), each with what it shows in full (with the
     * highlights if the rule asks for them).
     */
    private record Block(TextRange range, ArcsBlock.Kind kind, int parent, int depth, int scope, List<TextRange> tags,
                         int[] tagLines, boolean @Nullable [] fallsThrough, int @Nullable [] alsoActive,
                         boolean @Nullable [] alwaysRuns,
                         @Nullable List<@Nullable ArcsCondition> conds,
                         List<TextRange> highlights, TextRange caretRange, int[] bounds,
                         List<TextRange> gaps, int[] endLines, int @Nullable [] @Nullable [] openLines,
                         int @Nullable [] @Nullable [] openEnds, boolean caseGroups,
                         boolean openStart, boolean openEnd, boolean classLike, int docLine,
                         int @Nullable [] @Nullable [] heads, boolean @Nullable [] alternatives,
                         boolean @Nullable [] nonConditional, ArcsBlock.@Nullable Cases cases,
                         int @Nullable [] fanHead, @Nullable List<List<TextRange>> labels, int @Nullable [] branchEnds,
                         List<Rule> matches) {
        int branchCount() {
            return tags.size() - 1;
        }

        boolean isSingleLine() {
            return tagLines[0] == tagLines[tagLines.length - 1];
        }

        /** Branch holding {@code offset}: the one whose start ({@code bounds}) is the last at or before it. */
        int branchAt(int offset) {
            int branch = 0;
            for (int i = 0; i < bounds.length; i++) {
                if (bounds[i] <= offset) {
                    branch = i;
                }
            }
            return Math.min(branch, branchCount() - 1);
        }

        /** Whether the caret at {@code offset} is inside the block (see {@code caretRange} and {@code gaps}). */
        boolean holds(int offset) {
            if (offset < caretRange.getStartOffset() || offset > caretRange.getEndOffset()) {
                return false;
            }
            for (TextRange gap : gaps) {
                if (gap.getStartOffset() <= offset && offset < gap.getEndOffset()) {
                    return false;
                }
            }
            return true;
        }

        /**
         * The branch that holds the caret at {@code offset} for the states (active / excluded, greying), or -1.
         *
         * <p>In an if / elseif / else ({@link ArcsBlock.Kind#CONDITIONAL}; user decision 2026-12-18) the caret must be
         * in a branch's content, between its tag and the next one (both ends included, as for ternaries). On a tag,
         * such as {@code if ($a) {}, its condition or {@code } else {}, it is in no branch, so nothing is active or
         * excluded: the condition is about the condition, not about the code that runs when it is true.
         *
         * <p>All other blocks (functions, classes, loops, try / catch, switch / match and their case groups / arms)
         * keep the larger caret areas ({@link #holds}, {@link #branchAt}; user decision 2026-12-18): their arc stands
         * for the whole construct, so the caret on its head, keyword or brace is in it. The matching keywords don't
         * use this.
         */
        int stateBranch(int offset) {
            if (kind != ArcsBlock.Kind.CONDITIONAL) {
                return holds(offset) ? branchAt(offset) : -1;
            }
            for (int k = 0; k < branchCount(); k++) {
                if (branchContent(k).containsOffset(offset)) {
                    return k;
                }
            }
            return -1;
        }

        /**
         * The branch of an if / elseif whose condition holds the caret at {@code offset} (both ends included), or -1
         * (user decision 2026-12-18, see {@link States}).
         */
        int conditionAt(int offset) {
            if (kind != ArcsBlock.Kind.CONDITIONAL || conds == null) {
                return -1;
            }
            for (int k = 0; k < conds.size(); k++) {
                ArcsCondition c = conds.get(k);
                if (c != null && c.range().containsOffset(offset)) {
                    return k;
                }
            }
            return -1;
        }

        /** Content of a branch: from the end of the tag that starts it to the start of the next tag. */
        TextRange branchContent(int branch) {
            int start = tags.get(branch).getEndOffset();
            int end = tags.get(branch + 1).getStartOffset();
            return new TextRange(start, Math.max(start, end));
        }
    }

    /**
     * {@code blocks} in pre-order: a parent always comes before its children. {@code assignments} sorted by offset.
     * {@code ternaries} as the adapter reports them (no arcs, only greying, see {@link #ternaryText}).
     */
    private record Model(long stamp, ArcsLanguage language, List<Block> blocks, int maxDepth,
                         List<ArcsAssignment> assignments, List<ArcsTernary> ternaries) {
    }

    /**
     * State of one branch. ACTIVE: the caret's branch, or certainly taken. EXCLUDED: cannot run together with the
     * caret's line. INFERRED: taken if reached, decided by a block with the same condition. UNREACHABLE: inside an
     * excluded branch (drawn grey, not red: it is no alternative to the caret's branch, it just can't run; user
     * decision 2026-12-12).
     */
    private enum Branch {
        DEFAULT, ACTIVE, EXCLUDED, INFERRED, UNREACHABLE;

        /** Can't run together with the caret's line: excluded or unreachable. */
        boolean ruledOut() {
            return this == EXCLUDED || this == UNREACHABLE;
        }
    }

    /**
     * Where connectors end (content coordinates): per line, {@code TAG_GAP} before its first character. Depends on the
     * font; computed on demand per line (UI thread only). With {@code shift} (the horizontal scroll position, when the
     * arcs are re-fitted to the visible code), the curves are laid out as if the columns scrolled out of view weren't
     * there: every line's x moves left by the shift, but not past the start of the text. The text area's painters
     * then shift the drawing right by the same amount, so the curves land where the code is on screen.
     */
    private record Layout(Model model, int spaceWidth, int textStart, Map<Integer, Float> lineX, int shift) {
        float tagX(Editor editor, int line) {
            float x = lineX.computeIfAbsent(line, l -> {
                Document doc = editor.getDocument();
                int column = l < doc.getLineCount() ? Math.max(0, indentColumn(editor, doc, l)) : 0;
                return textStart + column * spaceWidth - JBUIScale.scale((float) TAG_GAP);
            });
            return shift == 0 ? x : Math.max(textStart - JBUIScale.scale((float) TAG_GAP), x - shift);
        }
    }

    /**
     * {@code states}: branch states of every block that is not entirely DEFAULT. {@code condStates}: the states of
     * the conditions of an if / elseif / else (see {@link States}). {@code matched}: what the matching rule under the
     * caret highlights (see {@link #matchedAt}). {@code ternaries}: the ternary branches that the caret greys out, see
     * {@link #ternaryText}.
     */
    private record Result(Model model, Map<Block, Branch[]> states, Map<Block, Branch[]> condStates,
                          List<TextRange> matched, Map<Block, Detail> details, List<TextRange> ternaries) {
    }

    /**
     * The result of {@link #branchStates}. {@code branches}: per block, the state of each branch (its body).
     * {@code conditions}: per if / elseif / else with states, the state of each branch's condition (user decisions
     * 2026-12-18): ACTIVE where it certainly is evaluated, EXCLUDED where it is not evaluated together with the code at
     * the caret (greyed, see {@link #excludedText}). It colors the arc of a condition over several lines
     * ({@link ArcsBlock.Head}). The entry of the final else (no condition) is its branch's state.
     */
    private record States(Map<Block, Branch[]> branches, Map<Block, Branch[]> conditions) {
    }

    /** A matching rule of a {@link Block}: the caret on a trigger highlights {@code shows} (see {@link ArcsBlock.Match}). */
    private record Rule(List<TextRange> triggers, List<TextRange> shows) {
    }

    /**
     * States of the parts of the caret's branch {@code k} when it has parallel opening arcs: one per opening, and one
     * per segment of the shared curve (segment j from where opening j joins to where opening j+1 joins; the last one
     * includes the closing arc).
     */
    private record Detail(int k, Branch[] opens, Branch[] segs) {
    }

    private enum Style {
        DEFAULT(CodeBlockArcsColors.DEFAULT, DOT, DOT_GAP, false),
        ACTIVE(CodeBlockArcsColors.ACTIVE, DOT_ACTIVE, DOT_GAP_ACTIVE, false),
        EXCLUDED(CodeBlockArcsColors.OPPOSITE, DOT, DOT_GAP, false),
        /** Taken if reached: every other dot in the DEFAULT color and size (taken, but maybe never reached). */
        INFERRED(CodeBlockArcsColors.INFERRED, DOT_ACTIVE, DOT_GAP_ACTIVE, true),
        /** Inside an excluded branch. */
        UNREACHABLE(CodeBlockArcsColors.UNREACHABLE, DOT, DOT_GAP, false);

        final ColorKey key;
        final float dot;
        final float gap;
        final boolean alternating;

        Style(ColorKey key, float dot, float gap, boolean alternating) {
            this.key = key;
            this.dot = dot;
            this.gap = gap;
            this.alternating = alternating;
        }
    }

    /**
     * One branch curve, connectors included, in content coordinates. For {@link Line#GROW}: {@code from} is the style
     * the line starts with (the PLAIN line it leaves); {@code trunkX}: where a PLAIN vertical line goes on below the
     * start (a longer arc's), its x, else NaN.
     */
    private record Curve(Path2D path, Style style, float top, float bottom, Line line, @Nullable Style from, float trunkX) {
        Curve(Path2D path, Style style, float top, float bottom, Line line) {
            this(path, style, top, bottom, line, null, Float.NaN);
        }
    }

    /**
     * The left edge of a block's arc (all branches, top to bottom, without connectors and counter arcs), for the
     * class background: the area right of it, from {@code top} to {@code bottom}.
     */
    private record Region(Block block, Path2D boundary, float top, float bottom) {
        Area area() {
            Path2D p = new Path2D.Float();
            p.moveTo(FAR_RIGHT, top);
            p.append(boundary, true);
            p.lineTo(FAR_RIGHT, bottom);
            p.closePath();
            return new Area(p);
        }
    }

    /**
     * The whole outline of a function's (or class's) arc, for the glow and the teeth: per run (a part of the outline
     * whose pieces are connected) a path from top to bottom, with the counter arcs between its parts and the
     * connectors at its open ends. {@code style}: the parts' style if they all have the same, else DEFAULT.
     */
    private record Edge(Block block, List<Path2D> runs, Style style, float top, float bottom) {
    }

    /** Per-editor state. */
    private static final class State {
        /** Last model built (background cache, reused while the document is unchanged). */
        volatile @Nullable Model cache;
        /** Model being painted (UI thread only). */
        @Nullable Model applied;
        @Nullable Layout layout;
        volatile Map<Block, Branch[]> states = Map.of();
        volatile Map<Block, Branch[]> condStates = Map.of();
        volatile Map<Block, Detail> details = Map.of();
        /** x of the gutter's left free painters area, in gutter coordinates; reported by {@link AreaProbe}. */
        int leftAreaX = -1;

        @Nullable RangeHighlighter textPainter;
        @Nullable RangeHighlighter gutterPainter;
        @Nullable RangeHighlighter areaProbe;
        @Nullable RangeHighlighter textTint;
        @Nullable RangeHighlighter textGlow;
        @Nullable RangeHighlighter gutterTint;
        /** Highlighters that depend on the caret: matched tags, exit keywords, greyed branches. */
        final List<RangeHighlighter> caretHighlighters = new ArrayList<>();
    }

    private CodeBlockArcsHighlighter() {
    }

    /** After a settings change: re-apply everything in all handled editors. */
    static void refreshAll() {
        for (Editor editor : EditorFactory.getInstance().getAllEditors()) {
            State state = editor.getUserData(STATE_KEY);
            Disposable parent = CodeBlockArcsEditorListener.disposable(editor);
            if (state != null && parent != null) {
                state.applied = null;
                state.cache = null;
                schedule(editor, parent);
            }
        }
    }

    static void schedule(@NotNull Editor editor, @NotNull Disposable parent) {
        Project project = editor.getProject();
        if (project == null || editor.isDisposed()) {
            return;
        }
        State state = editor.getUserData(STATE_KEY);
        if (state == null) {
            state = new State();
            editor.putUserData(STATE_KEY, state);
        }
        State s = state;
        Document document = editor.getDocument();
        int offset = editor.getCaretModel().getOffset();

        ReadAction.nonBlocking(() -> compute(project, document, offset, s))
                .withDocumentsCommitted(project)
                .expireWith(parent)
                .coalesceBy(editor, STATE_KEY)
                .finishOnUiThread(ModalityState.stateForComponent(editor.getComponent()), result -> apply(editor, s, result, parent))
                .submit(AppExecutorUtil.getAppExecutorService());
    }

    // ---------------------------------------------------------------- compute (read action, background)

    private static @Nullable Result compute(Project project, Document document, int caretOffset, State state) {
        PsiFile file = PsiDocumentManager.getInstance(project).getPsiFile(document);
        VirtualFile vf = file == null ? null : file.getVirtualFile();
        ArcsLanguage language = vf == null ? null : ArcsLanguage.forFile(vf);
        PsiFile root = language == null ? null : language.root(file);
        if (root == null) {
            return null;
        }

        long stamp = document.getModificationStamp();
        Model model = state.cache;
        if (model == null || model.stamp() != stamp || model.language() != language) {
            model = buildModel(language, root, document, stamp);
            state.cache = model;
        }
        int offset = Math.min(caretOffset, document.getTextLength());
        States states = branchStates(model, offset);
        return new Result(model, states.branches(), states.conditions(), matchedAt(model, offset),
                details(model, document, offset), ternaryText(model, offset));
    }

    /**
     * Parts of the caret's case group / arm with parallel opening arcs (user rules, e.g. {@code case A: a();
     * case B: b(); case C: c(); break;}). Caret on the label of opening j: opening j active, the other openings
     * excluded; segments from j on active, before j excluded. Caret in the content after opening j: openings up to j
     * undecided (DEFAULT: unknown how we got in; only one possible: active), later ones excluded; segments from j on
     * active, before j undecided.
     */
    private static Map<Block, Detail> details(Model model, Document doc, int offset) {
        Map<Block, Detail> out = new HashMap<>();
        int caretLine = doc.getLineNumber(Math.min(offset, doc.getTextLength()));
        Set<Block> outside = aroundFunction(model, offset);
        for (Block b : model.blocks()) {
            if (!b.caseGroups() || b.openLines() == null || !b.holds(offset) || outside.contains(b)) {
                continue;
            }
            int k = b.branchAt(offset);
            int[] lines = b.openLines()[k];
            if (lines == null) {
                continue;
            }
            int m = lines.length;
            Branch[] opens = new Branch[m];
            Branch[] segs = new Branch[m];
            int onLabel = -1;
            for (int j = 0; j < m; j++) {
                if (lines[j] == caretLine && offset <= b.openEnds()[k][j]) {
                    onLabel = j;
                }
            }
            if (onLabel >= 0) {
                for (int j = 0; j < m; j++) {
                    opens[j] = j == onLabel ? Branch.ACTIVE : Branch.EXCLUDED;
                    segs[j] = j >= onLabel ? Branch.ACTIVE : Branch.EXCLUDED;
                }
            } else {
                int last = 0;
                for (int j = 0; j < m; j++) {
                    if (doc.getLineStartOffset(lines[j]) <= offset) {
                        last = j;
                    }
                }
                for (int j = 0; j < m; j++) {
                    opens[j] = j > last ? Branch.EXCLUDED : last == 0 ? Branch.ACTIVE : Branch.DEFAULT;
                    segs[j] = j >= last ? Branch.ACTIVE : Branch.DEFAULT;
                }
            }
            out.put(b, new Detail(k, opens, segs));
        }
        return out;
    }

    /**
     * The blocks around the innermost function / method / closure / class (SCOPE block) that holds the caret: they
     * get no states (user decision 2026-12-12: only the current function is active, not the function or class it is
     * in, nor an {@code if} around a closure). Except the class of a method (user decision 2026-12-13). As if the caret were outside them: no active branch, nothing excluded,
     * no facts, no part states.
     */
    private static Set<Block> aroundFunction(Model model, int offset) {
        List<Block> blocks = model.blocks();
        Block home = innermostScope(model, offset);
        Set<Block> out = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int p = home == null ? -1 : home.parent(); p >= 0; p = blocks.get(p).parent()) {
            out.add(blocks.get(p));
        }
        // except (user decision 2026-12-13): the class of a method is active with it (only that class, nothing
        // around it)
        if (home != null && !home.classLike() && home.parent() >= 0 && blocks.get(home.parent()).classLike()) {
            out.remove(blocks.get(home.parent()));
        }
        return out;
    }

    /**
     * The innermost function / method / closure / class (SCOPE block) that holds the caret (see
     * {@link Block#stateBranch}), or null. The caret on a closure's header is in the closure.
     */
    private static @Nullable Block innermostScope(Model model, int offset) {
        Block home = null;
        for (Block b : model.blocks()) {
            if (b.kind() == ArcsBlock.Kind.SCOPE && b.stateBranch(offset) >= 0) {
                home = b; // pre-order: the last one is the innermost
            }
        }
        return home;
    }

    /**
     * The ternary branches to grey out (setting {@link CodeBlockArcsSettings#isTernaries}, default on): with the caret
     * in one branch of {@code a ? b : c} (from its first to its last character), the other one. Nothing with the
     * caret in the condition or outside. As with blocks, the states stop at the function: with the caret in a
     * function that starts inside the ternary (a closure in a branch), nothing. Nested ternaries are independent: with
     * the caret in {@code d} of {@code a ? b : c ? d : e}, both {@code b} and {@code e} are greyed.
     */
    private static List<TextRange> ternaryText(Model model, int offset) {
        if (model.ternaries().isEmpty() || !CodeBlockArcsSettings.getInstance().isTernaries()) {
            return List.of();
        }
        Block home = innermostScope(model, offset);
        int homeStart = home == null ? -1 : home.range().getStartOffset();
        List<TextRange> out = new ArrayList<>();
        for (ArcsTernary t : model.ternaries()) {
            TextRange yes = t.whenTrue();
            TextRange no = t.whenFalse();
            if (homeStart >= yes.getStartOffset() && homeStart < no.getEndOffset()) {
                continue;
            }
            if (yes.containsOffset(offset)) {
                out.add(no);
            } else if (no.containsOffset(offset)) {
                out.add(yes);
            }
        }
        return out;
    }

    /**
     * What the matching rule with a trigger under the caret highlights (see {@link ArcsBlock.Match}), or nothing. The
     * caret counts on a trigger inside it or right next to it; where two triggers qualify (e.g. {@code }}{@code }}),
     * as with the IDE's brace matching: the one the caret is inside, then the one right before the caret, then the one
     * right after it; among those the shortest (the innermost block).
     */
    private static List<TextRange> matchedAt(Model model, int offset) {
        List<TextRange> best = List.of();
        int bestRank = Integer.MAX_VALUE;
        long bestLength = Long.MAX_VALUE;
        for (Block b : model.blocks()) {
            for (Rule rule : b.matches()) {
                for (TextRange t : rule.triggers()) {
                    int s = t.getStartOffset();
                    int e = t.getEndOffset();
                    if (offset < s || offset > e) {
                        continue;
                    }
                    int rank = s < offset && offset < e ? 0 : e == offset ? 1 : 2;
                    if (rank < bestRank || (rank == bestRank && t.getLength() < bestLength)) {
                        best = rule.shows();
                        bestRank = rank;
                        bestLength = t.getLength();
                    }
                }
            }
        }
        return best;
    }

    /**
     * Branch states: blocks around the caret get ACTIVE/EXCLUDED (or DEFAULT where a branch may fall through into or
     * from the caret's one). Their conditions become facts (earlier conditions false, the caret's one true), which
     * decide other conditional blocks with the same condition, branch by branch: known true = INFERRED (taken if
     * reached) and the rest EXCLUDED, known false = EXCLUDED, unknown = stop. EXCLUDED stays valid under an undecided
     * parent; INFERRED only means "taken if the code gets there". Facts only apply within the same scope (nearest
     * enclosing loop / function) and not across an assignment of a variable in the condition. Blocks inside an
     * EXCLUDED (or UNREACHABLE) branch are unreachable: all UNREACHABLE. Then INFERRED becomes ACTIVE (certainly taken) where the
     * block always runs together with the caret's line, see {@link #certainlyReached}. Finally, the branches that always
     * run (try, finally) become ACTIVE with the caret anywhere in their block. The blocks around the
     * caret's function get no states, see {@link #aroundFunction}.
     *
     * <p>Conditions (user decisions 2026-12-18, see {@link States}): with the caret in the condition of branch k of
     * an if / elseif, the conditions before it were evaluated and false, so their branches are EXCLUDED (and are facts),
     * the conditions 0…k are ACTIVE, and everything after is DEFAULT. Otherwise, in an if / elseif / else with states,
     * the conditions up to the taken branch (ACTIVE or INFERRED) have its state, and the later ones are EXCLUDED (not
     * evaluated); without a taken branch they are DEFAULT, inside an excluded branch UNREACHABLE.
     */
    private static States branchStates(Model model, int offset) {
        List<Block> blocks = model.blocks();
        Map<Block, Branch[]> states = new HashMap<>();
        Map<Block, Branch[]> condStates = new HashMap<>();
        record Fact(ArcsCondition cond, boolean value, Block source) {
        }
        List<Fact> facts = new ArrayList<>();
        Set<Block> outside = aroundFunction(model, offset);

        for (Block b : blocks) {
            if (outside.contains(b)) {
                continue;
            }
            int active = b.stateBranch(offset);
            if (active < 0) {
                int k = b.conditionAt(offset);
                if (k >= 0) {
                    Branch[] st = new Branch[b.branchCount()];
                    Branch[] cs = new Branch[b.branchCount()];
                    for (int i = 0; i < st.length; i++) {
                        st[i] = i < k ? Branch.EXCLUDED : Branch.DEFAULT;
                        cs[i] = i <= k ? Branch.ACTIVE : Branch.DEFAULT;
                    }
                    states.put(b, st);
                    condStates.put(b, cs);
                    for (int i = 0; i < k; i++) {
                        ArcsCondition c = b.conds().get(i);
                        if (c != null) {
                            facts.add(new Fact(c, c.negated(), b));
                        }
                    }
                }
                continue;
            }
            boolean[] through = b.fallsThrough();
            int lo = active;
            int hi = active;
            if (through != null) {
                while (lo > 0 && through[lo - 1]) {
                    lo--;
                }
                while (hi < b.branchCount() - 1 && through[hi]) {
                    hi++;
                }
            }
            Branch[] st = new Branch[b.branchCount()];
            for (int i = 0; i < st.length; i++) {
                st[i] = i == active ? Branch.ACTIVE : i >= lo && i <= hi ? Branch.DEFAULT : Branch.EXCLUDED;
            }
            if (b.alsoActive() != null && b.alsoActive()[active] >= 0) {
                st[b.alsoActive()[active]] = Branch.ACTIVE; // e.g. the try, when the caret is in a catch
            }
            boolean[] alt = b.alternatives();
            if (alt != null && alt[active]) {
                for (int i = 0; i < st.length; i++) {
                    if (alt[i] && i != active) {
                        st[i] = Branch.EXCLUDED; // the other catches, when the caret is in a catch
                    }
                }
            }
            states.put(b, st);
            if (b.conds() != null && through == null) {
                for (int i = 0; i <= active; i++) {
                    ArcsCondition c = b.conds().get(i);
                    if (c != null) {
                        facts.add(new Fact(c, (i == active) != c.negated(), b));
                    }
                }
            }
        }

        if (!facts.isEmpty()) {
            for (Block b : blocks) {
                if (b.conds() == null || b.fallsThrough() != null || states.containsKey(b)) {
                    continue;
                }
                Branch[] st = new Branch[b.branchCount()];
                Arrays.fill(st, Branch.DEFAULT);
                boolean decided = false;
                for (int i = 0; i < st.length; i++) {
                    ArcsCondition c = b.conds().get(i);
                    Boolean value = null;
                    if (c == null) {
                        value = true; // else: taken when all earlier branches are ruled out
                    } else {
                        for (Fact f : facts) {
                            if (f.cond().key().equals(c.key())
                                    && f.source().scope() == b.scope()
                                    && !assignedBetween(model, c, f.source().range().getStartOffset(), b.range().getStartOffset())) {
                                value = f.value() != c.negated();
                                break;
                            }
                        }
                    }
                    if (value == null) {
                        break;
                    }
                    decided = true;
                    if (value) {
                        st[i] = Branch.INFERRED;
                        for (int j = i + 1; j < st.length; j++) {
                            st[j] = Branch.EXCLUDED;
                        }
                        break;
                    }
                    st[i] = Branch.EXCLUDED;
                }
                if (decided) {
                    states.put(b, st);
                }
            }
        }

        // Unreachable: inside an EXCLUDED or UNREACHABLE branch of the parent (pre-order: parents are final before
        // children).
        for (Block b : blocks) {
            if (b.parent() < 0) {
                continue;
            }
            Block p = blocks.get(b.parent());
            Branch[] ps = states.get(p);
            if (ps != null && ps[p.branchAt(b.range().getStartOffset())].ruledOut()) {
                Branch[] st = new Branch[b.branchCount()];
                Arrays.fill(st, Branch.UNREACHABLE);
                states.put(b, st);
            }
        }

        // Certainly taken (pre-order: parents are upgraded before their children are checked).
        for (Block b : blocks) {
            Branch[] st = states.get(b);
            if (st == null) {
                continue;
            }
            for (int i = 0; i < st.length; i++) {
                if (st[i] == Branch.INFERRED && certainlyReached(blocks, states, b, offset)) {
                    st[i] = Branch.ACTIVE;
                }
            }
        }

        // Branches that always run (try and finally, a declaration's attribute part): active with the caret anywhere
        // in the block (user decision 2026-12-17: not after it, that told the reader little; see Block#stateBranch).
        for (Block b : blocks) {
            boolean[] always = b.alwaysRuns();
            if (always == null || b.stateBranch(offset) < 0 || outside.contains(b)) {
                continue;
            }
            Branch[] st = states.get(b);
            if (st == null) {
                st = new Branch[b.branchCount()];
                Arrays.fill(st, Branch.DEFAULT);
                states.put(b, st);
            }
            for (int i = 0; i < st.length; i++) {
                if (always[i] && !st[i].ruledOut()) {
                    st[i] = Branch.ACTIVE;
                }
            }
        }

        // The conditions of the other if / elseif / else blocks with states.
        for (Map.Entry<Block, Branch[]> e : states.entrySet()) {
            Block b = e.getKey();
            if (b.kind() != ArcsBlock.Kind.CONDITIONAL || b.conds() == null || condStates.containsKey(b)) {
                continue;
            }
            Branch[] st = e.getValue();
            Branch[] cs = new Branch[st.length];
            int taken = -1;
            for (int i = 0; i < st.length && taken < 0; i++) {
                if (st[i] == Branch.ACTIVE || st[i] == Branch.INFERRED) {
                    taken = i;
                }
            }
            for (int i = 0; i < st.length; i++) {
                cs[i] = b.conds().get(i) == null ? st[i]
                        : st[i] == Branch.UNREACHABLE ? Branch.UNREACHABLE
                        : taken < 0 ? Branch.DEFAULT
                        : i <= taken ? st[taken] : Branch.EXCLUDED;
            }
            condStates.put(b, cs);
        }
        return new States(states, condStates);
    }

    /**
     * Whether the code always reaches {@code b} when it reaches the caret's line: going up, every enclosing block
     * is a conditional whose branch around it is ACTIVE (certainly taken), up to the top level or to the first block
     * that contains the caret, whose branch around it must be the caret's branch. An undecided conditional, or any other block without the caret (a loop may run zero
     * times, a function may never be called) makes it uncertain. The facts that make a block INFERRED only come from
     * blocks in the same function, so the caret is never in a function that the walk does not reach.
     */
    private static boolean certainlyReached(List<Block> blocks, Map<Block, Branch[]> states, Block b, int offset) {
        for (Block c = b; c.parent() >= 0; ) {
            Block p = blocks.get(c.parent());
            Branch[] ps = states.get(p);
            boolean taken = ps != null && ps[p.branchAt(c.range().getStartOffset())] == Branch.ACTIVE;
            int caretBranch = p.stateBranch(offset);
            if (caretBranch >= 0) {
                // the caret's own branch: an "also active" one (try, when the caret is in a catch) may have stopped early
                return taken && p.branchAt(c.range().getStartOffset()) == caretBranch;
            }
            if (p.kind() != ArcsBlock.Kind.CONDITIONAL || !taken) {
                return false;
            }
            c = p;
        }
        return true;
    }

    /** Whether a variable read by {@code condition} is assigned strictly between the two offsets. */
    private static boolean assignedBetween(Model model, ArcsCondition condition, int a, int b) {
        int from = Math.min(a, b);
        int to = Math.max(a, b);
        for (ArcsAssignment assignment : model.assignments()) {
            if (assignment.offset() >= to) {
                break;
            }
            if (assignment.offset() > from && condition.variables().contains(assignment.variable())) {
                return true;
            }
        }
        return false;
    }

    /**
     * The first of the comment lines directly above {@code line} (no blank line in between), or {@code line} if there
     * are none. A comment line: its first non-whitespace character is inside a comment.
     */
    private static int leadLine(Document doc, CharSequence text, List<TextRange> comments, int line) {
        int l = line;
        while (l > 0 && isCommentLine(doc, text, comments, l - 1)) {
            l--;
        }
        return l;
    }

    private static boolean isCommentLine(Document doc, CharSequence text, List<TextRange> comments, int line) {
        int i = doc.getLineStartOffset(line);
        int end = doc.getLineEndOffset(line);
        while (i < end && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        if (i == end) {
            return false; // blank
        }
        for (TextRange c : comments) {
            if (c.getStartOffset() > i) {
                break;
            }
            if (i < c.getEndOffset()) {
                return true;
            }
        }
        return false;
    }

    /** The start of {@code offset}'s line if only whitespace precedes it there, else {@code offset}. */
    private static int lineStartIfIndented(CharSequence text, Document doc, int offset) {
        int lineStart = doc.getLineStartOffset(doc.getLineNumber(offset));
        for (int i = lineStart; i < offset; i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                return offset;
            }
        }
        return lineStart;
    }

    /** Places the adapter's blocks in a tree by range containment and sorts them in pre-order. */
    private static Model buildModel(ArcsLanguage language, PsiFile root, Document doc, long stamp) {
        ArcsStructure structure = language.structure(root);
        List<ArcsBlock> raw = new ArrayList<>(structure.blocks());
        raw.removeIf(b -> b.tags().size() < 2);
        // Pre-order: outer before inner = start ascending, end descending.
        raw.sort(Comparator.<ArcsBlock>comparingInt(b -> b.range().getStartOffset())
                .thenComparing(b -> -b.range().getEndOffset()));
        int length = doc.getTextLength();
        CharSequence text = doc.getCharsSequence();
        List<TextRange> comments = new ArrayList<>(structure.comments());
        comments.sort(Comparator.comparingInt(TextRange::getStartOffset));
        List<Block> blocks = new ArrayList<>();
        boolean headArcs = CodeBlockArcsSettings.getInstance().isHeadArcs();
        Deque<Integer> open = new ArrayDeque<>(); // indices of the blocks enclosing the current one
        int maxDepth = 0;
        for (ArcsBlock b : raw) {
            while (!open.isEmpty() && !blocks.get(open.peek()).range().contains(b.range())) {
                open.pop();
            }
            int parent = open.isEmpty() ? -1 : open.peek();
            int depth = open.size();
            int scope = -1;
            for (int p = parent; p >= 0; p = blocks.get(p).parent()) {
                ArcsBlock.Kind kind = blocks.get(p).kind();
                if (kind == ArcsBlock.Kind.LOOP || kind == ArcsBlock.Kind.SCOPE) {
                    scope = p;
                    break;
                }
            }
            int[] tagLines = new int[b.anchors().length];
            for (int i = 0; i < tagLines.length; i++) {
                tagLines[i] = doc.getLineNumber(Math.max(0, Math.min(b.anchors()[i], length)));
            }
            // caret-sensitive areas, see Block
            int n = b.tags().size();
            int[] bounds = new int[n];
            List<TextRange> areas = new ArrayList<>(n);
            List<TextRange> gaps = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                TextRange tag = b.tags().get(i);
                int s = Math.max(0, Math.min(tag.getStartOffset(), length));
                int e = Math.max(s, Math.min(tag.getEndOffset(), length));
                int anchor = Math.max(0, Math.min(b.anchors()[i], length));
                bounds[i] = lineStartIfIndented(text, doc, doc.getLineNumber(anchor) == doc.getLineNumber(s) ? s : anchor);
                // lines strictly between the end of the previous part (tag start line) and the next keyword line: no
                // part, except comment lines directly above the keyword line, which belong to the next part
                int endLine = doc.getLineNumber(s);
                int startLine = doc.getLineNumber(anchor);
                if (i > 0 && i < n - 1 && startLine - endLine >= 2) {
                    int lead = Math.max(endLine + 1, leadLine(doc, text, comments, startLine));
                    if (lead < startLine) {
                        bounds[i] = doc.getLineStartOffset(lead);
                    }
                    if (lead > endLine + 1) {
                        gaps.add(new TextRange(doc.getLineStartOffset(endLine + 1), doc.getLineStartOffset(lead)));
                    }
                }
                if (i == n - 1) {
                    e = doc.getLineEndOffset(doc.getLineNumber(e));
                }
                areas.add(new TextRange(lineStartIfIndented(text, doc, s), e));
            }
            // comment lines directly above the first tag belong to the block too
            int firstLine = doc.getLineNumber(areas.get(0).getStartOffset());
            int lead = leadLine(doc, text, comments, firstLine);
            int caretStart = lead < firstLine ? doc.getLineStartOffset(lead) : areas.get(0).getStartOffset();
            TextRange caretRange = new TextRange(caretStart,
                    Math.max(areas.get(n - 1).getEndOffset(), Math.min(b.range().getEndOffset(), length)));
            int[] endLines = new int[n];
            for (int i = 0; i < n; i++) {
                int[] ends = b.endAnchors() != null ? b.endAnchors() : b.anchors();
                endLines[i] = doc.getLineNumber(Math.max(0, Math.min(ends[i], length)));
            }
            // parallel opening arcs: per branch, the distinct lines of its labels (only with two or more)
            int[][] openLines = null;
            int[][] openEnds = null;
            if (b.labels() != null) {
                openLines = new int[n - 1][];
                openEnds = new int[n - 1][];
                for (int k = 0; k < n - 1; k++) {
                    List<Integer> ls = new ArrayList<>();
                    List<Integer> es = new ArrayList<>();
                    for (TextRange label : b.labels().get(k)) {
                        int line = doc.getLineNumber(Math.max(0, Math.min(label.getStartOffset(), length)));
                        if (!ls.isEmpty() && ls.get(ls.size() - 1) == line) {
                            es.set(es.size() - 1, Math.max(es.get(es.size() - 1), label.getEndOffset()));
                        } else {
                            ls.add(line);
                            es.add(label.getEndOffset());
                        }
                    }
                    if (ls.size() >= 2) {
                        openLines[k] = ls.stream().mapToInt(Integer::intValue).toArray();
                        openEnds[k] = es.stream().mapToInt(Integer::intValue).toArray();
                    }
                }
            }
            // heads (setting): a branch whose head ends on a later line than the branch starts, and whose body goes on
            // past the line it starts on (not ") {}"); its parentheses join the matching highlights. The outer block
            // of a switch / match: its head is drawn by the fan (always, not with the setting), see fanHead
            int[][] heads = null;
            List<TextRange> highlights = b.highlights();
            if (b.heads() != null && (headArcs || b.cases() != null)) {
                highlights = new ArrayList<>(highlights);
                for (int k = 0; k < n - 1; k++) {
                    ArcsBlock.Head h = b.heads().get(k);
                    if (h == null || h.bodyStart() > length) {
                        continue;
                    }
                    int closeLine = doc.getLineNumber(Math.min(h.close().getStartOffset(), length));
                    int bodyLine = doc.getLineNumber(h.bodyStart());
                    if (closeLine > tagLines[k] && bodyLine >= closeLine && bodyLine < endLines[k + 1]) {
                        if (heads == null) {
                            heads = new int[n - 1][];
                        }
                        heads[k] = new int[]{closeLine, bodyLine};
                        highlights.add(h.open());
                        highlights.add(h.close());
                    }
                }
                highlights.sort(Comparator.comparingInt(TextRange::getStartOffset));
            }
            List<Rule> rules = rules(b, highlights);
            blocks.add(new Block(b.range(), b.kind(), parent, depth, scope, b.tags(), tagLines, b.fallsThrough(),
                    b.alsoActive(), b.alwaysRuns(), b.conditions(), highlights, caretRange, bounds, gaps,
                    endLines, openLines, openEnds, b.caseGroups(), b.openStart(), b.openEnd(), b.classLike(),
                    lead < firstLine && !b.openStart() ? lead : -1, b.cases() != null ? null : heads, b.alternatives(),
                    b.nonConditional(), b.cases(), b.cases() != null && heads != null ? heads[0] : null, b.labels(),
                    b.branchEnds(), rules));
            open.push(blocks.size() - 1);
            maxDepth = Math.max(maxDepth, depth);
        }
        List<ArcsAssignment> assignments = new ArrayList<>(structure.assignments());
        assignments.sort(Comparator.comparingInt(ArcsAssignment::offset));
        return new Model(stamp, language, blocks, maxDepth, assignments, structure.ternaries());
    }

    /** A block's matching rules (default: any of its {@code highlights} shows them all), see {@link ArcsBlock#matches}. */
    private static List<Rule> rules(ArcsBlock b, List<TextRange> highlights) {
        List<Rule> rules = new ArrayList<>();
        if (b.matches() == null) {
            if (!highlights.isEmpty()) {
                rules.add(new Rule(highlights, highlights));
            }
        } else {
            for (ArcsBlock.Match m : b.matches()) {
                List<TextRange> shows = new ArrayList<>(m.shows());
                if (m.withHighlights()) {
                    shows.addAll(highlights);
                }
                shows.sort(Comparator.comparingInt(TextRange::getStartOffset));
                rules.add(new Rule(m.triggers(), shows));
            }
        }
        return rules;
    }

    /**
     * The text to grey out: the content of excluded branches and the excluded conditions of an if / elseif, those
     * that are not evaluated (see {@link States}; not again inside a branch that is already greyed). Switch case
     * groups / match arms (user decisions 2026-12-14, see {@link #caseText}): per case.
     */
    private static List<TextRange> excludedText(Model model, Map<Block, Branch[]> states,
                                                Map<Block, Branch[]> condStates, Map<Block, Detail> details,
                                                String caseGrey) {
        List<Block> blocks = model.blocks();
        List<TextRange> excluded = new ArrayList<>();
        for (Map.Entry<Block, Branch[]> e : states.entrySet()) {
            Block block = e.getKey();
            if (block.parent() >= 0) {
                Block p = blocks.get(block.parent());
                Branch[] ps = states.get(p);
                if (ps != null && ps[p.branchAt(block.range().getStartOffset())].ruledOut()) {
                    continue; // already greyed with the parent's branch
                }
            }
            Branch[] st = e.getValue();
            boolean arms = block.parent() >= 0 && blocks.get(block.parent()).cases() == ArcsBlock.Cases.MATCH;
            for (int branch = 0; branch < st.length; branch++) {
                if (block.caseGroups() && block.labels() != null && !block.labels().get(branch).isEmpty()) {
                    Detail d = details.get(block);
                    caseText(block, branch, st[branch], d != null && d.k() == branch ? d : null, arms, caseGrey, excluded);
                } else if (st[branch] == Branch.EXCLUDED) {
                    excluded.add(block.branchContent(branch));
                }
            }
            Branch[] cs = condStates.get(block);
            for (int branch = 0; cs != null && branch < cs.length; branch++) {
                ArcsCondition c = block.conds().get(branch);
                if (c != null && cs[branch] == Branch.EXCLUDED) {
                    excluded.add(c.range());
                }
            }
        }
        excluded.sort(Comparator.comparingInt(TextRange::getStartOffset));
        return excluded;
    }

    /**
     * Greying in a switch case group / match arm (user decisions 2026-12-14). Per line with case labels (match:
     * values) j: label j and code j, from label j (the tag for the first) to label j + 1 (the end: the group's content
     * end, its {@code break;} / {@code return ...;} or the arm's comma, {@link ArcsBlock#branchEnds}). Match: the values
     * are no code; label j runs on to the next value line, the last one through "=>", and the code is only the result.
     * {@link CodeBlockArcsSettings#CASE_GREY_NEVER}: when the branch is excluded, only the code. Default
     * ({@link CodeBlockArcsSettings#CASE_GREY_EXCLUDED}): label j greyed when its own state (the caret's group:
     * {@link Detail}) is excluded; code j only when labels 0…j all are (else it may run by falling through); match:
     * "=>" goes with the result, so it stays while any value or the result can be reached.
     */
    private static void caseText(Block block, int branch, Branch st, @Nullable Detail d, boolean arms, String caseGrey,
                                 List<TextRange> out) {
        // labels grouped by line, as for the opening arcs: per line its first start and last end
        List<int[]> lines = new ArrayList<>(); // {start, end}
        int previousLine = -1;
        for (TextRange label : block.labels().get(branch)) {
            int line = lineIndex(block, branch, label.getStartOffset());
            if (!lines.isEmpty() && line == previousLine) {
                lines.get(lines.size() - 1)[1] = Math.max(lines.get(lines.size() - 1)[1], label.getEndOffset());
            } else {
                lines.add(new int[]{label.getStartOffset(), label.getEndOffset()});
            }
            previousLine = line;
        }
        int n = lines.size();
        int tagEnd = block.tags().get(branch).getEndOffset();
        int contentEnd = block.branchEnds() != null ? block.branchEnds()[branch] : block.tags().get(branch + 1).getStartOffset();
        int[] la = new int[n];
        int[] lb = new int[n];
        int[] codeA = new int[n];
        int[] codeB = new int[n];
        for (int j = 0; j < n; j++) {
            la[j] = lines.get(j)[0];
        }
        for (int j = 0; j < n; j++) {
            lb[j] = arms ? (j + 1 < n ? la[j + 1] : tagEnd) : lines.get(j)[1];
            codeA[j] = j == 0 && !arms ? tagEnd : lb[j];
            codeB[j] = j + 1 < n ? la[j + 1] : contentEnd;
        }
        if (CodeBlockArcsSettings.CASE_GREY_NEVER.equals(caseGrey)) {
            if (st == Branch.EXCLUDED) {
                for (int j = 0; j < n; j++) {
                    addRange(out, codeA[j], codeB[j]);
                }
            }
            return;
        }
        boolean all = true;
        for (int j = 0; j < n; j++) {
            boolean x = (d != null && d.opens().length == n ? d.opens()[j] : st) == Branch.EXCLUDED;
            int labelEnd = arms && j == n - 1 ? lines.get(j)[1] : lb[j];
            if (x) {
                addRange(out, la[j], labelEnd);
            }
            all &= x;
            if (all) {
                addRange(out, arms && j == n - 1 ? labelEnd : codeA[j], codeB[j]);
            }
        }
    }

    /** A number that is the same for labels on one line: the label's line in the block (by the open lines' ends). */
    private static int lineIndex(Block block, int branch, int offset) {
        int[] ends = block.openEnds() == null ? null : block.openEnds()[branch];
        if (ends == null) {
            return 0; // all labels on one line
        }
        for (int j = 0; j < ends.length; j++) {
            if (offset <= ends[j]) {
                return j;
            }
        }
        return ends.length - 1;
    }

    private static void addRange(List<TextRange> out, int a, int b) {
        if (b > a) {
            out.add(new TextRange(a, b));
        }
    }

    /** Test hook: the text that the caret at {@code offset} greys out, one piece per line. */
    static List<String> describeGreyed(ArcsLanguage language, PsiFile root, Document document, int offset) {
        Model model = buildModel(language, root, document, document.getModificationStamp());
        States states = branchStates(model, offset);
        List<String> out = new ArrayList<>();
        CharSequence text = document.getCharsSequence();
        List<TextRange> greyed = new ArrayList<>(excludedText(model, states.branches(), states.conditions(),
                details(model, document, offset),
                CodeBlockArcsSettings.getInstance().getCaseGrey()));
        greyed.addAll(ternaryText(model, offset));
        greyed.sort(Comparator.comparingInt(TextRange::getStartOffset));
        for (TextRange r : greyed) {
            out.add(r.subSequence(text).toString().strip());
        }
        return out;
    }

    /**
     * For tests: what the caret at {@code offset} produces, one line per block with branch states (in pre-order,
     * "line: STATE STATE ..." with 1-based line of the first tag; blocks without states are "line: -"; where a
     * condition's state differs from its branch's: " | conditions STATE ...", one per branch with a condition), then
     * "matched: ..." (texts of what the matching rule under the caret highlights, in document order). Read action.
     */
    static String describe(ArcsLanguage language, PsiFile root, Document document, int offset) {
        Model model = buildModel(language, root, document, document.getModificationStamp());
        States all = branchStates(model, offset);
        Map<Block, Branch[]> states = all.branches();
        CharSequence text = document.getCharsSequence();
        StringBuilder out = new StringBuilder();
        for (Block b : model.blocks()) {
            Branch[] st = states.get(b);
            out.append(b.tagLines()[0] + 1).append(':');
            if (st == null) {
                out.append(" -");
            } else {
                for (Branch branch : st) {
                    out.append(' ').append(branch);
                }
                Branch[] cs = all.conditions().get(b);
                if (cs != null && !Arrays.equals(cs, st)) {
                    out.append(" | conditions");
                    for (int k = 0; k < cs.length; k++) {
                        if (b.conds().get(k) != null) {
                            out.append(' ').append(cs[k]);
                        }
                    }
                }
            }
            out.append('\n');
        }
        out.append("matched:");
        for (TextRange r : matchedAt(model, offset)) {
            out.append(' ').append(r.subSequence(text));
        }
        for (Map.Entry<Block, Detail> e : details(model, document, offset).entrySet()) {
            out.append("\ndetail ").append(e.getKey().tagLines()[0] + 1).append(": opens");
            for (Branch br : e.getValue().opens()) {
                out.append(' ').append(br);
            }
            out.append(" | segs");
            for (Branch br : e.getValue().segs()) {
                out.append(' ').append(br);
            }
        }
        return out.toString();
    }

    /**
     * For tests: builds the curves for the caret at {@code offset} in a real (test) editor, as painting would, and
     * describes them: one line per curve, "STYLE top-bottom" in line heights from the top. Read action, UI thread.
     */
    static String describeCurves(ArcsLanguage language, PsiFile root, Editor editor, int offset) {
        StringBuilder out = new StringBuilder();
        float lh = editor.getLineHeight();
        for (Curve c : testCurves(language, root, editor, offset)) {
            out.append(c.style()).append(String.format(java.util.Locale.ROOT, " %.2f-%.2f%n", c.top() / lh, c.bottom() / lh));
        }
        return out.toString().trim();
    }

    /**
     * Test hook for skipping blocks outside the painted area: the curves that painting would draw in {@code clip}
     * (content y), built with skipping ({@code skip}) or for the whole file, each as "STYLE top-bottom bounds".
     */
    static String describeCurvesIn(ArcsLanguage language, PsiFile root, Editor editor, int offset, Rectangle clip,
                                   boolean skip) {
        StringBuilder out = new StringBuilder();
        for (Curve c : curves(editor, testState(language, root, editor, offset), null, skip ? clip : null, 0, null)) {
            if (c.bottom() < clip.y - 4 || c.top() > clip.y + clip.height + 4) {
                continue;
            }
            java.awt.geom.Rectangle2D r = c.path().getBounds2D();
            out.append(String.format(java.util.Locale.ROOT, "%s %.2f-%.2f [%.2f %.2f %.2f %.2f]%n", c.style(), c.top(),
                    c.bottom(), r.getMinX(), r.getMinY(), r.getMaxX(), r.getMaxY()));
        }
        return out.toString().trim();
    }

    /**
     * Test hook: per curve (order of {@link #describeCurves}) its line: DOTS, SCOPE (functions), CLASS or PLAIN
     * (non-conditional blocks and parts).
     */
    static List<String> describeCurveLines(ArcsLanguage language, PsiFile root, Editor editor, int offset) {
        List<String> out = new ArrayList<>();
        for (Curve c : testCurves(language, root, editor, offset)) {
            out.add(c.line().name());
        }
        return out;
    }

    /** Test hook: the leftmost x of each function's / class's outline (for the glow and the teeth), in pre-order. */
    static List<Float> describeEdgeLefts(ArcsLanguage language, PsiFile root, Editor editor, int offset) {
        List<Edge> edges = new ArrayList<>();
        curves(editor, testState(language, root, editor, offset), null, null, 0, edges);
        List<Float> out = new ArrayList<>();
        for (Edge e : edges) {
            float left = Float.MAX_VALUE;
            for (Path2D run : e.runs()) {
                left = Math.min(left, (float) run.getBounds2D().getMinX());
            }
            out.add(left);
        }
        return out;
    }

    /** Test hook: the leftmost x of each curve (content coordinates), in the order of {@link #describeCurves}. */
    static List<Float> describeCurveLefts(ArcsLanguage language, PsiFile root, Editor editor, int offset) {
        List<Float> out = new ArrayList<>();
        for (Curve c : testCurves(language, root, editor, offset)) {
            out.add((float) c.path().getBounds2D().getMinX());
        }
        return out;
    }

    /**
     * Test hook for re-fitting the arcs to the visible code: per curve (order of {@link #describeCurves}) its leftmost
     * and rightmost x, laid out for the horizontal scroll position {@code shift} (as the curves are built, before the
     * text area's painter shifts them back), followed by the x where the text starts.
     */
    static List<float[]> describeCurveSpans(ArcsLanguage language, PsiFile root, Editor editor, int offset, int shift) {
        List<float[]> out = new ArrayList<>();
        for (Curve c : curves(editor, testState(language, root, editor, offset), null, null, shift, null)) {
            java.awt.geom.Rectangle2D r = c.path().getBounds2D();
            out.add(new float[]{(float) r.getMinX(), (float) r.getMaxX()});
        }
        out.add(new float[]{editor.logicalPositionToXY(new LogicalPosition(0, 0)).x});
        return out;
    }

    /**
     * Test hook: per curve (order of {@link #describeCurves}) the x of its start and end point minus its leftmost x:
     * 0 where it ends in the vertical part (a missing tag), more where it turns towards the tag.
     */
    static List<String> describeCurveEnds(ArcsLanguage language, PsiFile root, Editor editor, int offset) {
        List<String> out = new ArrayList<>();
        for (Curve c : testCurves(language, root, editor, offset)) {
            double left = c.path().getBounds2D().getMinX();
            double[] first = null;
            double[] point = new double[6];
            for (java.awt.geom.PathIterator it = c.path().getPathIterator(null); !it.isDone(); it.next()) {
                it.currentSegment(point);
                if (first == null) {
                    first = new double[]{point[0]};
                }
            }
            double end = c.path().getCurrentPoint().getX();
            out.add((first[0] - left > 0.5 ? "turn" : "open") + "-" + (end - left > 0.5 ? "turn" : "open"));
        }
        return out;
    }

    /**
     * Test hook: per curve (order of {@link #describeCurves}) its start and end point {x0, y0, x1, y1}, followed by
     * the x where the text starts.
     */
    static List<float[]> describeCurvePoints(ArcsLanguage language, PsiFile root, Editor editor, int offset) {
        List<float[]> out = new ArrayList<>();
        for (Curve c : testCurves(language, root, editor, offset)) {
            double[] first = null;
            double[] point = new double[6];
            for (PathIterator it = c.path().getPathIterator(null); !it.isDone(); it.next()) {
                it.currentSegment(point);
                if (first == null) {
                    first = new double[]{point[0], point[1]};
                }
            }
            java.awt.geom.Point2D end = c.path().getCurrentPoint();
            out.add(new float[]{(float) first[0], (float) first[1], (float) end.getX(), (float) end.getY()});
        }
        out.add(new float[]{editor.logicalPositionToXY(new LogicalPosition(0, 0)).x});
        return out;
    }

    private static List<Curve> testCurves(ArcsLanguage language, PsiFile root, Editor editor, int offset) {
        return curves(editor, testState(language, root, editor, offset));
    }

    private static State testState(ArcsLanguage language, PsiFile root, Editor editor, int offset) {
        Document document = editor.getDocument();
        State state = new State();
        Model model = buildModel(language, root, document, document.getModificationStamp());
        state.applied = model;
        States states = branchStates(model, offset);
        state.states = states.branches();
        state.condStates = states.conditions();
        state.details = details(model, document, offset);
        return state;
    }

    /**
     * Test hook for a real look: installs the painters on the (test) editor with the states for the caret at
     * {@code offset} and paints its gutter and text area side by side into an image.
     */
    static BufferedImage renderForTest(ArcsLanguage language, PsiFile root, Editor editor, int offset) {
        State state = testState(language, root, editor, offset);
        editor.putUserData(STATE_KEY, state);
        ensurePainters(editor, state, editor.getMarkupModel());
        EditorEx ex = (EditorEx) editor;
        JComponent gutter = ex.getGutterComponentEx();
        JComponent content = editor.getContentComponent();
        gutter.setSize(gutter.getPreferredSize());
        content.setSize(Math.max(600, content.getPreferredSize().width), content.getPreferredSize().height);
        gutter.doLayout();
        // a first paint lets the area probe report the gutter's free area
        BufferedImage image = new BufferedImage(gutter.getWidth() + content.getWidth(),
                Math.max(gutter.getHeight(), content.getHeight()), BufferedImage.TYPE_INT_RGB);
        for (int pass = 0; pass < 2; pass++) {
            Graphics2D g = image.createGraphics();
            g.setColor(editor.getColorsScheme().getDefaultBackground());
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.setClip(0, 0, gutter.getWidth(), gutter.getHeight());
            gutter.paint(g);
            g.setClip(null);
            g.translate(gutter.getWidth(), 0);
            g.setClip(0, 0, content.getWidth(), content.getHeight());
            content.paint(g);
            g.dispose();
        }
        return image;
    }

    /**
     * Test hook for the class background: per line, whether it covers the upper and the lower half far right
     * ("T" / "."), then whether it covers the point just left of the line's first character ("-": blank line).
     */
    static String describeTint(ArcsLanguage language, PsiFile root, Editor editor) {
        State state = testState(language, root, editor, 0);
        Area tint = classTint(editor, state, null, 0);
        Layout layout = state.layout;
        Document doc = editor.getDocument();
        float lh = editor.getLineHeight();
        float tagGap = JBUIScale.scale((float) TAG_GAP);
        StringBuilder out = new StringBuilder();
        for (int l = 0; l < doc.getLineCount(); l++) {
            float top = editor.logicalPositionToXY(new LogicalPosition(l, 0)).y;
            out.append(l + 1).append(": ");
            out.append(tint != null && tint.contains(FAR_RIGHT / 2, top + lh / 4) ? 'T' : '.');
            out.append(tint != null && tint.contains(FAR_RIGHT / 2, top + 3 * lh / 4) ? 'T' : '.');
            out.append(' ');
            if (indentColumn(editor, doc, l) < 0 || layout == null) {
                out.append('-');
            } else {
                float x = layout.tagX(editor, l) + tagGap - 1;
                out.append(tint != null && tint.contains(x, top + lh / 4) ? 'T' : '.');
            }
            out.append('\n');
        }
        return out.toString().trim();
    }

    // ---------------------------------------------------------------- apply (UI thread)

    private static void apply(@NotNull Editor editor, @NotNull State state, @Nullable Result result,
                              @NotNull Disposable parent) {
        if (editor.isDisposed()) {
            return;
        }
        disposeAll(state.caretHighlighters);
        if (result == null) {
            state.applied = null;
            state.states = Map.of();
            state.condStates = Map.of();
            state.details = Map.of();
            repaint(editor);
            return;
        }
        int length = editor.getDocument().getTextLength();
        MarkupModel markup = editor.getMarkupModel();
        ensurePainters(editor, state, markup);

        state.applied = result.model();
        state.states = result.states();
        state.condStates = result.condStates();
        state.details = result.details();

        addAll(markup, state.caretHighlighters, result.matched(), CodeBlockArcsColors.MATCHED_TAG, LAYER, length);

        List<TextRange> excluded = excludedText(result.model(), result.states(), result.condStates(), result.details(),
                CodeBlockArcsSettings.getInstance().getCaseGrey());
        addAll(markup, state.caretHighlighters, excluded, CodeBlockArcsColors.EXCLUDED_TEXT, EXCLUDED_TEXT_LAYER, length);
        addAll(markup, state.caretHighlighters, result.ternaries(), CodeBlockArcsColors.EXCLUDED_TEXT, EXCLUDED_TEXT_LAYER, length);

        repaint(editor);
    }

    private static void addAll(MarkupModel markup, List<RangeHighlighter> out, List<TextRange> ranges,
                               TextAttributesKey key, int layer, int length) {
        for (TextRange range : ranges) {
            TextRange r = clamp(range, length);
            if (!r.isEmpty()) {
                out.add(markup.addRangeHighlighter(key, r.getStartOffset(), r.getEndOffset(), layer, HighlighterTargetArea.EXACT_RANGE));
            }
        }
    }

    /** Whole-document highlighters that paint the curves (text area, gutter) and locate the gutter's free area. */
    private static void ensurePainters(Editor editor, State state, MarkupModel markup) {
        if (state.textPainter == null || !state.textPainter.isValid()) {
            RangeHighlighter h = wholeDocument(editor, markup, HighlighterTargetArea.EXACT_RANGE);
            h.setCustomRenderer(new TextPainter(state));
            state.textPainter = h;
        }
        if (state.gutterPainter == null || !state.gutterPainter.isValid()) {
            RangeHighlighter h = wholeDocument(editor, markup, HighlighterTargetArea.LINES_IN_RANGE);
            h.setLineMarkerRenderer(new GutterPainter(state));
            state.gutterPainter = h;
        }
        if (state.areaProbe == null || !state.areaProbe.isValid()) {
            RangeHighlighter h = wholeDocument(editor, markup, HighlighterTargetArea.LINES_IN_RANGE);
            h.setLineMarkerRenderer(new AreaProbe(state));
            state.areaProbe = h;
        }
        if (state.textTint == null || !state.textTint.isValid()) {
            RangeHighlighter h = wholeDocument(editor, markup, HighlighterTargetArea.EXACT_RANGE, TINT_LAYER);
            h.setCustomRenderer(new TextTintPainter(state));
            state.textTint = h;
        }
        if (state.textGlow == null || !state.textGlow.isValid()) {
            RangeHighlighter h = wholeDocument(editor, markup, HighlighterTargetArea.EXACT_RANGE, TINT_LAYER);
            h.setCustomRenderer(new GlowPainter(state));
            state.textGlow = h;
        }
        if (state.gutterTint == null || !state.gutterTint.isValid()) {
            RangeHighlighter h = wholeDocument(editor, markup, HighlighterTargetArea.LINES_IN_RANGE, TINT_LAYER);
            h.setLineMarkerRenderer(new GutterTintPainter(state));
            state.gutterTint = h;
        }
    }

    private static RangeHighlighter wholeDocument(Editor editor, MarkupModel markup, HighlighterTargetArea area) {
        return wholeDocument(editor, markup, area, LAYER);
    }

    private static RangeHighlighter wholeDocument(Editor editor, MarkupModel markup, HighlighterTargetArea area, int layer) {
        RangeHighlighter h = markup.addRangeHighlighter(null, 0, editor.getDocument().getTextLength(), layer, area);
        h.setGreedyToLeft(true);
        h.setGreedyToRight(true);
        return h;
    }

    private static void repaint(Editor editor) {
        editor.getContentComponent().repaint();
        if (editor instanceof EditorEx ex) {
            ex.getGutterComponentEx().repaint();
        }
    }

    /**
     * Removes everything the engine added to {@code editor}: its painters, its caret highlighters and its state. Called
     * when the editor's listeners are disposed: the editor closes, or the plugin is unloaded (an update installed
     * without restarting the IDE). Without it, an unloaded version would keep painting in the open editors, with
     * classes of its own class loader. UI thread.
     */
    static void uninstall(@NotNull Editor editor) {
        State state = editor.getUserData(STATE_KEY);
        editor.putUserData(STATE_KEY, null);
        if (state == null || editor.isDisposed()) {
            return;
        }
        disposeAll(state.caretHighlighters);
        List<RangeHighlighter> painters = new ArrayList<>();
        for (RangeHighlighter h : new RangeHighlighter[]{state.textPainter, state.gutterPainter, state.areaProbe,
                state.textTint, state.textGlow, state.gutterTint}) {
            if (h != null) {
                painters.add(h);
            }
        }
        disposeAll(painters);
        repaint(editor);
    }

    private static void disposeAll(List<RangeHighlighter> highlighters) {
        for (RangeHighlighter h : highlighters) {
            if (h.isValid()) {
                h.dispose();
            }
        }
        highlighters.clear();
    }

    private static TextRange clamp(TextRange r, int length) {
        int start = Math.min(r.getStartOffset(), length);
        int end = Math.min(r.getEndOffset(), length);
        return new TextRange(start, Math.max(start, end));
    }

    // ---------------------------------------------------------------- geometry (UI thread, at paint time)

    private static @Nullable Layout layout(Editor editor, State state, int shift) {
        Model model = state.applied;
        if (model == null) {
            return null;
        }
        int space = EditorUtil.getPlainSpaceWidth(editor);
        Layout layout = state.layout;
        if (layout != null && layout.model() == model && layout.spaceWidth() == space) {
            if (layout.shift() != shift) {
                layout = new Layout(model, space, layout.textStart(), layout.lineX(), shift); // same per-line cache
                state.layout = layout;
            }
            return layout;
        }
        int textStart = editor.logicalPositionToXY(new LogicalPosition(0, 0)).x;
        layout = new Layout(model, space, textStart, new HashMap<>(), shift);
        state.layout = layout;
        return layout;
    }

    /**
     * How far the curves are shifted for the horizontal scroll position: the visible area's x when the arcs are
     * re-fitted to the visible code (setting), else 0 (the gutter part of the arcs stays, the rest scrolls with the
     * text).
     */
    static int horizontalShift(Editor editor) {
        return CodeBlockArcsSettings.getInstance().isFitWhenScrolled()
                ? Math.max(0, editor.getScrollingModel().getVisibleArea().x) : 0;
    }

    /** Logical column of the first non-whitespace character on the line, or -1 for a blank line. */
    private static int indentColumn(Editor editor, Document doc, int line) {
        CharSequence text = doc.getCharsSequence();
        int end = doc.getLineEndOffset(line);
        for (int i = doc.getLineStartOffset(line); i < end; i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                return editor.offsetToLogicalPosition(i).column;
            }
        }
        return -1;
    }

    /** All branch curves, in content coordinates (negative x = in the gutter). */
    private static List<Curve> curves(Editor editor, State state) {
        return curves(editor, state, null, null, 0, null);
    }

    /**
     * Branch curves, in content coordinates (negative x = in the gutter). With {@code clip} (content y): only the
     * curves of blocks whose lines reach into it, with a line of margin; the others are not built at all. The result
     * for those blocks is the same: a curve depends only on its own lines and its parent's curve, and the parent of a
     * block that reaches into the clip reaches into it too (it contains the block). With {@code regions}: also
     * collects the left edges of the arcs of classes and of the functions directly in a class (in pre-order), for the
     * class background. {@code shift}: see {@link Layout}. With {@code edges}: also collects the outlines of
     * functions and classes (for the glow and the teeth).
     */
    private static List<Curve> curves(Editor editor, State state, @Nullable List<Region> regions,
                                      @Nullable Rectangle clip, int shift, @Nullable List<Edge> edges) {
        Layout layout = layout(editor, state, shift);
        if (layout == null || !(editor instanceof EditorEx ex)) {
            return List.of();
        }
        EditorGutterComponentEx gutter = ex.getGutterComponentEx();
        int gutterWidth = gutter.getWidth();
        int areaX = state.leftAreaX >= 0 ? state.leftAreaX : gutter.getIconAreaOffset();
        float rootLimit = areaX - gutterWidth + JBUIScale.scale((float) PAD_LEFT);
        float nestStep = JBUIScale.scale((float) NEST_STEP);

        Document doc = editor.getDocument();
        int lineCount = doc.getLineCount();
        int lineHeight = editor.getLineHeight();
        Map<Block, Branch[]> states = state.states;
        Map<Block, Branch[]> condStates = state.condStates;
        List<Block> blocks = layout.model().blocks();
        float[][] lefts = new float[blocks.size()][];
        // per block, per branch: the largest arc radius of its drawn curve (for the radius limit of nested curves)
        float[][] radii = new float[blocks.size()][];
        List<Curve> curves = new ArrayList<>();

        boolean caseJoints = CodeBlockArcsSettings.getInstance().isCaseJoints();
        // one arc per case (setting): the outer block of a switch / match draws its inner block's arcs too
        boolean fanMode = CodeBlockArcsSettings.SWITCH_CASES.equals(CodeBlockArcsSettings.getInstance().getSwitchArcs());
        int[] innerOf = new int[blocks.size()];
        Arrays.fill(innerOf, -1);
        for (int j = 0; fanMode && j < blocks.size(); j++) {
            Block in = blocks.get(j);
            if (in.caseGroups() && in.parent() >= 0 && blocks.get(in.parent()).cases() != null) {
                innerOf[in.parent()] = j;
            }
        }
        boolean[] fanned = new boolean[blocks.size()];
        String teethMode = CodeBlockArcsSettings.getInstance().getTeeth();
        float teethLength = JBUIScale.scale(TEETH_LENGTH);
        boolean doubleLoops = CodeBlockArcsSettings.LOOPS_DOUBLE.equals(CodeBlockArcsSettings.getInstance().getLoopLines());
        float doubleExtra = JBUIScale.scale((PLAIN_LINE + LOOP_GAP) / 2);
        float q = lineHeight / 4f;
        float counterGap = JBUIScale.scale(COUNTER_GAP) + JBUIScale.scale(DOT_ACTIVE) / 2;
        float tagGap = JBUIScale.scale((float) TAG_GAP);
        Map<Block, Detail> details = state.details;

        for (int i = 0; i < blocks.size(); i++) {
            Block b = blocks.get(i);
            int[] lines = b.tagLines();
            int[] ends = b.endLines();
            if (lines[lines.length - 1] >= lineCount || ends[ends.length - 1] >= lineCount) {
                lefts[i] = new float[]{rootLimit};
                continue;
            }
            if (clip != null) {
                // from the doc comment, if any: the class background leaves it out
                int first = b.docLine() >= 0 ? Math.min(b.docLine(), lines[0]) : lines[0];
                if (lineY(editor, ends[ends.length - 1]) + lineHeight < clip.y
                        || lineY(editor, first) - lineHeight > clip.y + clip.height) {
                    continue; // lefts[i] stays null; its children are outside the clip too
                }
            }
            if (b.isSingleLine()) {
                // no arc on one line (user decision): arcs are per-line decorations and look awkward there. The block
                // still has states and matching keywords. Blocks inside it are on that line too.
                continue;
            }
            if (fanned[i]) {
                continue; // drawn with its switch / match (lefts and radii set there)
            }
            float limit = rootLimit;
            if (b.parent() >= 0 && lefts[b.parent()] != null) {
                Block p = blocks.get(b.parent());
                float[] pl = lefts[b.parent()];
                int pb = p.branchAt(b.range().getStartOffset());
                limit = pl[Math.min(pb, pl.length - 1)] + nestStep;
                // inside a loop's double line: keep clear of its inner line
                if (doubleLoops && doubleLine(p, pb)) {
                    limit += doubleExtra;
                }
            }
            // a double line reaches further left than a single one
            if (doubleLoops && doubleLine(b, 0)) {
                limit += doubleExtra;
            }
            // room for the teeth (user): a function's own teeth reach left, a class's teeth reach right into it
            if (b.kind() == ArcsBlock.Kind.SCOPE && !b.classLike() && !CodeBlockArcsSettings.TEETH_NONE.equals(teethMode)) {
                limit += teethLength;
            }
            if (b.parent() >= 0 && blocks.get(b.parent()).classLike() && CodeBlockArcsSettings.TEETH_CLASSES.equals(teethMode)) {
                limit += teethLength;
            }
            // with teeth, they replace the line (also the counter arcs and connectors)
            boolean hide = teeth(b, teethMode);
            Branch[] st = states.get(b);
            if (innerOf[i] >= 0) {
                int in = innerOf[i];
                float parentRadius = 0;
                if (b.parent() >= 0 && radii[b.parent()] != null) {
                    float[] pr = radii[b.parent()];
                    parentRadius = pr[Math.min(blocks.get(b.parent()).branchAt(b.range().getStartOffset()), pr.length - 1)];
                }
                Fan fan = fan(editor, layout, curves, b, blocks.get(in), states, details, limit, parentRadius, tagGap, counterGap);
                lefts[i] = new float[]{fan.left()};
                radii[i] = new float[]{fan.radius()};
                lefts[in] = fan.groupLefts();
                radii[in] = fan.groupRadii();
                fanned[in] = true;
                continue;
            }
            Line lineStyle = b.kind() != ArcsBlock.Kind.SCOPE ? Line.DOTS : b.classLike() ? Line.CLASS : Line.SCOPE;
            boolean[] plain = b.kind() == ArcsBlock.Kind.SCOPE ? null : b.nonConditional();

            int nb = b.branchCount();
            // Drawn parts: one per branch, two for a branch with a head (setting, see ArcsBlock.Head): the head from
            // its tag to the ")" line, the body from the "{" line. pk[v]: branch of part v; pl[v] / pe[v]: the lines
            // where part v starts / ends; body[v]: part v is the body after a head.
            int nv = nb;
            if (b.heads() != null) {
                for (int[] h : b.heads()) {
                    nv += h == null ? 0 : 1;
                }
            }
            int[] pk = new int[nv];
            int[] pl = new int[nv];
            int[] pe = new int[nv];
            boolean[] body = new boolean[nv];
            for (int k = 0, v = 0; k < nb; k++) {
                int[] h = b.heads() == null ? null : b.heads()[k];
                pk[v] = k;
                pl[v] = lines[k];
                if (h != null) {
                    pe[v] = h[0];
                    v++;
                    pk[v] = k;
                    pl[v] = h[1];
                    body[v] = true;
                }
                pe[v] = ends[k + 1];
                v++;
            }
            // Per part its style: the branch's state; the head of an if / elseif (its condition over several lines)
            // has the state of the condition (see States).
            Branch[] cs = st == null ? null : condStates.get(b);
            Style[] partStyle = new Style[nv];
            for (int v = 0; v < nv; v++) {
                boolean head = !body[v] && b.heads() != null && b.heads()[pk[v]] != null;
                partStyle[v] = st == null ? Style.DEFAULT : style(head && cs != null ? cs[pk[v]] : st[pk[v]]);
            }
            // Per part: top and bottom y. A part on one line gets a small half circle (a quarter line above and
            // below the middle). With parallel opening arcs: close at least half a line below the last opening.
            float[] y0 = new float[nv];
            float[] y1 = new float[nv];
            float[] lastOpen = new float[nv];
            int[][] opens = new int[nv][];
            float half = lineHeight / 2f;
            for (int v = 0; v < nv; v++) {
                y0[v] = lineY(editor, pl[v]);
                y1[v] = lineY(editor, pe[v]);
                // missing start / end tag: from the top / to the bottom of the placeholder's line
                if (v == 0 && b.openStart()) {
                    y0[v] -= half;
                }
                if (v == nv - 1 && b.openEnd()) {
                    y1[v] += half;
                }
                if (y1[v] - y0[v] < 1) {
                    y0[v] -= q;
                    y1[v] += q;
                }
                // (a branch split into head and body has no labels)
                boolean split = b.heads() != null && b.heads()[pk[v]] != null;
                int[] open = b.openLines() == null || split ? null : b.openLines()[pk[v]];
                opens[v] = open;
                lastOpen[v] = open == null ? Float.NaN : lineY(editor, open[open.length - 1]);
                if (open != null && y1[v] - lastOpen[v] < 2 * q) {
                    y1[v] = lastOpen[v] + 2 * q;
                }
            }
            // Joints (user decision: counter arc, full 180°): where a part ends on another line than the next
            // starts (} / else, break; / case, comma / arm, ")" / "{"), a right-bulging half circle (radius at most
            // half a line, a vertical middle if longer) whose dots keep COUNTER_GAP from the code; the neighbouring
            // curves turn horizontal at its x. Case groups / match arms only with the setting.
            boolean joints = !b.caseGroups() || caseJoints;
            float[] jointX = new float[nv + 1];
            Arrays.fill(jointX, Float.NaN);
            for (int v = 1; v < nv; v++) {
                if (joints && y0[v] - y1[v - 1] > 1) {
                    float r = Math.min((y0[v] - y1[v - 1]) / 2, lineHeight / 2f);
                    float text = Math.min(layout.tagX(editor, pe[v - 1]), layout.tagX(editor, pl[v])) + tagGap;
                    jointX[v] = text - counterGap - r;
                }
            }

            // All branches of a block are aligned (user decision): their curves start at the leftmost of the block's
            // tag / end / opening lines; a more indented tag (e.g. one case indented further) gets a longer connector.
            // A placeholder for a missing tag doesn't count.
            float blockX = Float.MAX_VALUE;
            for (int v = 0; v < nv; v++) {
                if (v > 0 || !b.openStart()) {
                    blockX = Math.min(blockX, layout.tagX(editor, pl[v]));
                }
                if (v < nv - 1 || !b.openEnd()) {
                    blockX = Math.min(blockX, layout.tagX(editor, pe[v]));
                }
                if (opens[v] != null) {
                    for (int line : opens[v]) {
                        blockX = Math.min(blockX, layout.tagX(editor, line));
                    }
                }
            }
            // Radius limit (user decision 2026-12-13, always on): a curve's radius is at most the radius of the parent
            // branch it is in, so its vertical part stays as far right of its start as the parent's does: with
            // properly indented code, nested curves stay one indent right of their parent's instead of all reaching
            // into the gutter. Done as a nesting limit (a curve's radius is the room between its start and the
            // limit), so every shape (joints, hearts, open ends, parallel openings) follows.
            if (b.parent() >= 0 && radii[b.parent()] != null) {
                float[] pr = radii[b.parent()];
                float r = pr[Math.min(blocks.get(b.parent()).branchAt(b.range().getStartOffset()), pr.length - 1)];
                if (r > 0) {
                    limit = Math.max(limit, blockX - r);
                }
            }
            // Heart (user design): where a head's ")" and the body's "{" are on one line, the two parts are cut from
            // arcs with the radius R they would have there (at most the room to the left, leaving room in each part's
            // height for its other end), where they cross: each arrives at 45°, together at a right angle, in a point
            // R / sqrt(2) left of where they would touch. heartX[v]: x of the point between part v-1 and v, or NaN.
            float[] heartX = new float[nv + 1];
            Arrays.fill(heartX, Float.NaN);
            for (int v = 1; v < nv; v++) {
                if (body[v] && pe[v - 1] == pl[v] && !(v == nv - 1 && b.openEnd())) {
                    float r = Math.min(blockX - limit, Math.min(y1[v - 1] - y0[v - 1], y1[v] - y0[v]) / (1 + HALF_SQRT2));
                    if (r >= JBUIScale.scale(2f)) {
                        heartX[v] = blockX - r * HALF_SQRT2;
                    }
                }
            }

            lefts[i] = new float[nb];
            Arrays.fill(lefts[i], Float.MAX_VALUE);
            radii[i] = new float[nb];
            boolean region = regions != null && (b.classLike()
                    || (b.kind() == ArcsBlock.Kind.SCOPE && b.parent() >= 0 && blocks.get(b.parent()).classLike()));
            Path2D boundary = region ? new Path2D.Float() : null;
            // the outline for the glow / teeth: runs of connected parts (joined by a counter arc or a heart)
            List<Path2D> runs = edges != null && b.kind() == ArcsBlock.Kind.SCOPE ? new ArrayList<>() : null;
            Style edgeStyle = null;
            for (int v = 0; v < nv; v++) {
                int k = pk[v];
                float t0 = layout.tagX(editor, pl[v]);
                float t1 = layout.tagX(editor, pe[v]);
                float tx = blockX;
                boolean jt = !Float.isNaN(jointX[v]);
                boolean jb = !Float.isNaN(jointX[v + 1]);
                boolean ht = !Float.isNaN(heartX[v]);
                boolean hb = !Float.isNaN(heartX[v + 1]);
                float xTop = jt ? jointX[v] : tx;
                float xBot = jb ? jointX[v + 1] : tx;
                if ((jt || jb) && y1[v] - y0[v] <= 2 * q + 0.5f) {
                    xTop = xBot = Math.min(xTop, xBot); // one-line part between joints: half circle
                }
                int[] open = opens[v];
                boolean openTop = v == 0 && b.openStart();
                boolean openBottom = v == nv - 1 && b.openEnd();
                Outline sh = ht || hb ? outlineHeart(xTop, y0[v], xBot, y1[v], limit, heartX[v], heartX[v + 1])
                        : openTop || openBottom ? outlineOpen(openTop ? xBot : xTop, y0[v], y1[v], limit, openTop)
                        : open != null ? outlineMulti(xTop, y0[v], xBot, y1[v], lastOpen[v], limit)
                        : (jt || jb) ? outlineXY(xTop, y0[v], xBot, y1[v], limit)
                        : outline(tx, y0[v], y1[v], limit);
                lefts[i][k] = Math.min(lefts[i][k], sh.left());
                for (Piece piece : sh.pieces()) {
                    if (!piece.vertical()) {
                        radii[i][k] = Math.max(radii[i][k], piece.r());
                    }
                }
                if (boundary != null) {
                    appendRange(boundary, sh.pieces(), y0[v], y1[v]);
                }
                Style base = partStyle[v];
                Line partLine = plain != null && plain[k] ? (doubleLoops && doubleLine(b, k) ? Line.DOUBLE : Line.PLAIN) : lineStyle;
                float[] topConn = jt || ht || openTop ? null : new float[]{t0, xTop, y0[v]};
                float[] botConn = jb || hb || openBottom ? null : new float[]{xBot, t1, y1[v]};
                // ends next to a counter arc that the curve's turn doesn't reach (outlineXY): a horizontal piece
                if (jt && startX(sh) < xTop - 0.01f) {
                    topConn = new float[]{xTop, xTop, y0[v]};
                }
                if (jb && endX(sh) < xBot - 0.01f) {
                    botConn = new float[]{xBot, xBot, y1[v]};
                }
                if (open == null) {
                    Path2D path = new Path2D.Float();
                    if (topConn != null) {
                        path.moveTo(topConn[0], topConn[2]);
                        path.lineTo(topConn[1], topConn[2]);
                    }
                    appendRange(path, sh.pieces(), y0[v], y1[v]);
                    if (botConn != null) {
                        path.lineTo(botConn[1], botConn[2]);
                    }
                    if (!hide) {
                        curves.add(new Curve(path, base, y0[v], y1[v], partLine));
                    }
                    if (runs != null) {
                        if (jt && !runs.isEmpty()) {
                            runs.get(runs.size() - 1).append(counterPath(jointX[v], y1[v - 1], y0[v], lineHeight / 2f), true);
                        }
                        if ((jt || ht) && !runs.isEmpty()) {
                            runs.get(runs.size() - 1).append(path, true);
                        } else {
                            runs.add(new Path2D.Float(path));
                        }
                        edgeStyle = edgeStyle == null || edgeStyle == base ? base : Style.DEFAULT;
                    }
                } else {
                    Detail d = details.get(b);
                    multiCurves(editor, layout, curves, sh.pieces(), open, y0[v], y1[v], topConn, botConn, base,
                            d != null && d.k() == k ? d : null, partLine);
                }
            }
            if (boundary != null && boundary.getCurrentPoint() != null) {
                regions.add(new Region(b, boundary, y0[0], y1[nv - 1]));
            }
            if (runs != null && !runs.isEmpty()) {
                edges.add(new Edge(b, runs, edgeStyle, y0[0], y1[nv - 1]));
            }
            for (int v = 1; v < nv; v++) {
                if (!Float.isNaN(jointX[v])) {
                    Style above = partStyle[v - 1];
                    Style below = partStyle[v];
                    // user decision: blue unless both neighbours have the same state
                    Style style = above == below ? above : Style.DEFAULT;
                    // between two non-conditional parts (try / finally) thin too, else as the block (try / catch: dots)
                    Line jointLine = plain != null && plain[pk[v - 1]] && plain[pk[v]]
                            ? (doubleLoops && doubleLine(b, pk[v - 1]) && doubleLine(b, pk[v]) ? Line.DOUBLE : Line.PLAIN)
                            : lineStyle;
                    if (!hide) {
                        curves.add(new Curve(counterPath(jointX[v], y1[v - 1], y0[v], lineHeight / 2f), style, y1[v - 1], y0[v], jointLine));
                    }
                }
            }
        }
        return curves;
    }

    /** Result of {@link #fan}: the outer block's leftmost x and largest radius, and per case group / arm the same. */
    private record Fan(float left, float radius, float[] groupLefts, float[] groupRadii) {
    }

    /**
     * Switch / match drawn as one arc per case / arm (setting, the default; user design 2026-12-13, decisions
     * 2026-12-14), instead of the inner block's arc per case group / arm: from the switch / match line, one arc to
     * every line with case labels (switch; two labels on one line share it) or to every arm's first value (match), and
     * the outer arc to the closing brace. Every arc has its own shape with the same nesting limit, so short ones are
     * half circles and long ones share the top turn and the vertical line (overlapping arcs). The start, top turn and
     * vertical part are neutral (non-conditional: {@link Line#PLAIN}, the outer block's state), stroked as one path so
     * overlaps don't add up; the outer arc too. Only the last turn into a case is conditional: a {@link Line#GROW}
     * line in the case's state, drawn by state (excluded first, active last, on top).
     *
     * <p>States: the case groups / arms of the inner block are its branches. A switch case gets its group's state;
     * in the caret's group with several label lines the opening's state from {@link Detail} (on a label: that case
     * active, the others excluded; in the content after case j: later cases excluded, earlier ones undecided, or
     * active if j is the first). A match arm: its state.
     *
     * <p>A head over several lines ({@code switch (} … {@code )}, {@link Block#fanHead}; user decisions 2026-12-13):
     * its own arc from the switch line to the {@code )} line, joined to the case arcs by a counter arc (also where
     * {@code )} and {@code {} share a line: no heart). The case arcs start in the middle of the {@code {} line, where
     * the counter arc ends; it starts at the {@code )} line, or where {@code ) {} share a line, a line above (at least
     * half a line, less than a line if the head's arc would get under a line of height). The head's arc has the same
     * radius in its upper and lower turn; its lower turn meets the counter arc tangentially wherever that is, so the
     * joint may be diagonal (circles bending opposite ways: center distance = the sum of the radii); the radius is
     * the largest that the nesting limit and the height allow. If none fits: a horizontal joint ({@link #outlineXY}).
     * After the counter arc, the case arcs start at its x and their lower turn ends at the switch's x, so it may be
     * bigger than the upper one; the upper one keeps at least the counter arc's radius (see {@link #fromCounter}).
     *
     * <p>Blocks inside case group k keep right of (and within the radius of) the arc that passes them: the arc to the
     * next group's first case, or the outer arc.
     */
    private static Fan fan(Editor editor, Layout layout, List<Curve> curves, Block b, Block inner,
                           Map<Block, Branch[]> states, Map<Block, Detail> details, float limit, float parentRadius,
                           float tagGap, float counterGap) {
        int[] lines = b.tagLines();
        int startLine = lines[0];
        int closeLine = lines[lines.length - 1];
        int[] head = b.fanHead(); // {")" line, "{" line}
        int topLine = head != null ? head[1] : startLine; // where the case arcs start
        Branch[] outerStates = states.get(b);
        Style outerStyle = outerStates == null ? Style.DEFAULT : style(outerStates[0]);
        Branch[] innerStates = states.get(inner);
        Detail detail = details.get(inner);
        boolean match = b.cases() == ArcsBlock.Cases.MATCH;

        // the ends: per case line / arm {group, line}; the outer arc's group is -1
        List<int[]> ends = new ArrayList<>();
        List<Style> endStyles = new ArrayList<>();
        int groups = inner.branchCount();
        for (int k = 0; k < groups; k++) {
            int[] open = inner.openLines() == null ? null : inner.openLines()[k];
            int[] labelLines = open != null ? open : new int[]{inner.tagLines()[k]};
            for (int j = 0; j < labelLines.length && !(match && j > 0); j++) {
                if (labelLines[j] <= topLine) {
                    continue;
                }
                Branch s = innerStates == null ? Branch.DEFAULT : innerStates[k];
                if (!match && open != null && detail != null && detail.k() == k) {
                    s = detail.opens()[j];
                }
                ends.add(new int[]{k, labelLines[j]});
                endStyles.add(style(s));
            }
        }
        if (closeLine > topLine) {
            ends.add(new int[]{-1, closeLine});
            endStyles.add(outerStyle);
        }
        int m = ends.size();

        float bx = layout.tagX(editor, startLine);
        for (int[] e : ends) {
            bx = Math.min(bx, layout.tagX(editor, e[1]));
        }
        if (head != null) {
            bx = Math.min(bx, Math.min(layout.tagX(editor, head[0]), layout.tagX(editor, head[1])));
        }
        if (parentRadius > 0) {
            limit = Math.max(limit, bx - parentRadius);
        }
        float lh = editor.getLineHeight();
        float yS = lineY(editor, startLine);
        float yT = lineY(editor, topLine);
        float headLeft = bx;
        float headRadius = 0;
        float jx = Float.NaN; // x of the head's counter arc
        float headRc = 0;
        if (head != null) {
            float yH = lineY(editor, head[0]);
            float yC = yH; // where the counter arc starts
            if (head[0] == head[1]) {
                yC = Math.max(yT - lh, Math.min(yT - lh / 2, yS + lh));
            }
            int lineAbove = yC < yH - 0.01f ? 1 : 0; // the counter arc also passes the line above ")"
            float tx = Float.MAX_VALUE;
            for (int l = head[0] - lineAbove; l <= head[1]; l++) {
                tx = Math.min(tx, layout.tagX(editor, l));
            }
            float rc = Math.min((yT - yC) / 2, lh / 2);
            headRc = rc;
            jx = tx + tagGap - counterGap - rc;
            float ycc = yT - rc;
            float dx = bx - jx;
            Path2D path = new Path2D.Float();
            path.moveTo(layout.tagX(editor, startLine), yS);
            path.lineTo(bx, yS);
            float lo = Math.max(0.5f, Math.abs(dx) - rc + 0.01f);
            float hi = Math.max(lo, bx - limit);
            Outline sh;
            if (headFits(lo, rc, dx, ycc, yS)) {
                if (headFits(hi, rc, dx, ycc, yS)) {
                    lo = hi;
                } else {
                    for (int it = 0; it < 40; it++) {
                        float mid = (lo + hi) / 2;
                        if (headFits(mid, rc, dx, ycc, yS)) {
                            lo = mid;
                        } else {
                            hi = mid;
                        }
                    }
                }
                float r = lo;
                float cy = headCenterY(r, rc, dx, ycc);
                float d = r + rc;
                float qx = bx + (jx - bx) * r / d; // the joint
                float qy = cy + (ycc - cy) * r / d;
                sh = new Outline(bx - r, List.of(Piece.arc(bx, yS + r, r, yS, yS + r), Piece.line(bx - r, yS + r, cy),
                        Piece.arc(bx, cy, r, cy, qy)));
                appendRange(path, sh.pieces(), yS, qy);
                // the counter arc from the joint down to the "{" line (Arc2D: degrees counterclockwise, y up)
                double from = -Math.toDegrees(Math.atan2(qy - ycc, qx - jx));
                path.append(new Arc2D.Float(jx - rc, ycc - rc, 2 * rc, 2 * rc, (float) from, (float) (-90 - from),
                        Arc2D.OPEN), true);
            } else { // no tangential joint fits: a horizontal one at yC
                sh = outlineXY(bx, yS, jx, yC, limit);
                appendRange(path, sh.pieces(), yS, yC);
                path.lineTo(jx, yC);
                path.append(counterPath(jx, yC, yT, lh / 2), true);
            }
            curves.add(new Curve(path, outerStyle, yS, yT, Line.PLAIN));
            headLeft = sh.left();
            for (Piece p : sh.pieces()) {
                if (!p.vertical()) {
                    headRadius = Math.max(headRadius, p.r());
                }
            }
        }
        float[] yE = new float[m];
        for (int i = 0; i < m; i++) {
            yE[i] = lineY(editor, ends.get(i)[1]);
        }
        // match arms with values on several lines: the inverse S from the first value down to the last (the "=>"
        // line); the arm's arc then ends at its counter arc
        ArmS[] armS = new ArmS[m];
        for (int i = 0; match && i < m; i++) {
            int k = ends.get(i)[0];
            int[] open = k < 0 || inner.openLines() == null ? null : inner.openLines()[k];
            if (open != null) {
                armS[i] = armS(editor, layout, ends.get(i)[1], open[open.length - 1], yE[i], limit, tagGap, counterGap);
            }
        }
        Outline[] shapes = new Outline[m];
        for (int i = 0; i < m; i++) {
            float xe = armS[i] != null ? armS[i].cx() : bx;
            shapes[i] = head != null ? fromCounter(jx, yT, xe, yE[i], limit, headRc)
                    : xe == bx ? outline(bx, yT, yE[i], limit) : outlineXY(bx, yT, xe, yE[i], limit);
        }

        // the neutral parts, one path
        Path2D neutral = new Path2D.Float();
        for (int i = 0; i < m; i++) {
            boolean outer = ends.get(i)[0] < 0;
            neutral.moveTo(head != null ? jx : startX(shapes[i]), yT);
            appendRange(neutral, shapes[i].pieces(), yT, outer ? yE[i] : splitY(shapes[i]));
            if (outer) {
                neutral.lineTo(layout.tagX(editor, closeLine), yE[i]);
            }
        }
        if (m > 0) {
            if (head == null) {
                neutral.moveTo(bx, yS);
                neutral.lineTo(layout.tagX(editor, startLine), yS);
            }
            curves.add(new Curve(neutral, outerStyle, yT, yE[m - 1], Line.PLAIN));
        }

        // the conditional turns, by state: excluded / unreachable first, active / inferred last (on top)
        Integer[] order = new Integer[m];
        for (int i = 0; i < m; i++) {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingInt(i -> rank(endStyles.get(i))));
        for (int i : order) {
            if (ends.get(i)[0] < 0) {
                continue;
            }
            Outline sh = shapes[i];
            float split = splitY(sh);
            Path2D path = new Path2D.Float();
            appendRange(path, sh.pieces(), split, yE[i]);
            if (path.getCurrentPoint() == null) {
                path.moveTo(endX(sh), yE[i]);
            }
            ArmS a = armS[i];
            path.lineTo(a != null ? a.cx() : layout.tagX(editor, ends.get(i)[1]), yE[i]);
            // where a longer arc's vertical line goes on below this turn's start, the turn first runs on top of it
            float trunk = Float.NaN;
            for (Piece p : sh.pieces()) {
                if (p.vertical() && p.b() > p.a()) {
                    for (int i2 = 0; i2 < m; i2++) {
                        if (i2 != i && yE[i2] > yE[i] && Math.abs(shapes[i2].left() - p.x()) < 0.5f) {
                            trunk = p.x();
                        }
                    }
                }
            }
            curves.add(new Curve(path, endStyles.get(i), split, yE[i], Line.GROW, outerStyle, trunk));
            if (a != null) {
                // the counter arc from its top clockwise to the joint (Arc2D: degrees counterclockwise, y up), then
                // the arc bulging left down to the "=>" line
                Path2D s = new Path2D.Float();
                s.moveTo(a.cx(), yE[i]);
                double to = -Math.toDegrees(Math.atan2(a.qy() - a.ycc(), a.qx() - a.cx()));
                s.append(new Arc2D.Float(a.cx() - a.rc(), a.ycc() - a.rc(), 2 * a.rc(), 2 * a.rc(), 90, (float) (to - 90),
                        Arc2D.OPEN), true);
                appendRange(s, a.pieces(), a.qy(), a.yB());
                curves.add(new Curve(s, endStyles.get(i), yE[i], a.yB(), Line.GROWN));
            }
        }

        float all = Math.min(bx, headLeft);
        float radius = headRadius;
        float[] lefts = new float[m];
        float[] rads = new float[m];
        for (int i = 0; i < m; i++) {
            lefts[i] = shapes[i].left();
            for (Piece p : shapes[i].pieces()) {
                if (!p.vertical()) {
                    rads[i] = Math.max(rads[i], p.r());
                }
            }
            all = Math.min(all, lefts[i]);
            radius = Math.max(radius, rads[i]);
        }
        float[] groupLefts = new float[groups];
        float[] groupRadii = new float[groups];
        for (int k = 0; k < groups; k++) {
            int next = -1;
            for (int i = 0; i < m && next < 0; i++) {
                if (ends.get(i)[0] < 0 || ends.get(i)[0] > k) {
                    next = i;
                }
            }
            groupLefts[k] = next >= 0 ? lefts[next] : all;
            groupRadii[k] = next >= 0 ? rads[next] : 0;
        }
        return new Fan(all, radius, groupLefts, groupRadii);
    }

    /**
     * A match arm's inverse S (see {@link #armS}): counter arc (center (cx, ycc), radius rc) from the first value's
     * line, joint at (qx, qy), then {@code pieces} (an arc bulging left, the same radius in both turns) down to yB,
     * the last value's line, ending at its text.
     */
    private record ArmS(float cx, float ycc, float rc, float qx, float qy, float yB, List<Piece> pieces) {
    }

    /**
     * A match arm whose values span several lines (user decisions 2026-12-13 / 14): from the arm's first value
     * ({@code yA}) an inverse S down to the last value's line (the "=>" line), the head's shape flipped vertically: a
     * counter arc (keeping clear of the code) from the first value line, then an arc bulging left with the same
     * radius R in both turns, ending right at the last line's text (no horizontal piece); the two meet tangentially
     * (circles bending opposite ways: center distance R + rc), on the left half of the upper turn since that end is
     * right of the counter arc's center. Also with only two value lines. Null if it doesn't fit.
     */
    private static @Nullable ArmS armS(Editor editor, Layout layout, int firstLine, int lastLine, float yA, float limit,
                                       float tagGap, float counterGap) {
        if (lastLine <= firstLine) {
            return null;
        }
        float lh = editor.getLineHeight();
        float yB = lineY(editor, lastLine);
        float rc = Math.min(lh / 2, (yB - yA) / 4);
        float tx = Float.MAX_VALUE;
        for (int l = firstLine; l <= lastLine; l++) {
            tx = Math.min(tx, layout.tagX(editor, l));
        }
        float cx = tx + tagGap - counterGap - rc;
        float xe = layout.tagX(editor, lastLine);
        float ycc = yA + rc;
        float dx = xe - cx;
        if (dx <= 0) {
            return null;
        }
        float lo = Math.max(0.5f, Math.abs(dx) - rc + 0.01f);
        float hi = Math.max(lo, xe - limit);
        if (!armFits(lo, rc, dx, ycc, yB)) {
            return null;
        }
        if (armFits(hi, rc, dx, ycc, yB)) {
            lo = hi;
        } else {
            for (int it = 0; it < 40; it++) {
                float mid = (lo + hi) / 2;
                if (armFits(mid, rc, dx, ycc, yB)) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
        }
        float r = lo;
        float d = r + rc;
        float cy = ycc + (float) Math.sqrt(d * d - dx * dx);
        float qx = cx + (xe - cx) * rc / d;
        float qy = ycc + (cy - ycc) * rc / d;
        return new ArmS(cx, ycc, rc, qx, qy, yB, List.of(Piece.arc(xe, cy, r, qy, cy), Piece.line(xe - r, cy, yB - r),
                Piece.arc(xe, yB - r, r, yB - r, yB)));
    }

    /** Whether an arm's S arc of radius r fits: its upper turn's center at most r above the last line. */
    private static boolean armFits(float r, float rc, float dx, float ycc, float yB) {
        float d = r + rc;
        return d * d >= dx * dx && ycc + (float) Math.sqrt(d * d - dx * dx) <= yB - r;
    }

    /** The center y of a head's lower turn (radius r) that meets the counter arc (radius rc, center (bx - dx, ycc)) tangentially, or NaN. */
    private static float headCenterY(float r, float rc, float dx, float ycc) {
        float d = r + rc;
        return d * d >= dx * dx ? ycc - (float) Math.sqrt(d * d - dx * dx) : Float.NaN;
    }

    /** Whether a head arc of radius r fits: its lower turn's center at least r below its upper turn's end. */
    private static boolean headFits(float r, float rc, float dx, float ycc, float yS) {
        float cy = headCenterY(r, rc, dx, ycc);
        return !Float.isNaN(cy) && cy >= yS + r;
    }

    /**
     * A case arc after a head's counter arc: from (jx, y0) down to (xe, y1). Its upper turn keeps at least the counter
     * arc's radius (at most half the height): with one line of height it was squeezed to a corner-like radius next to
     * the counter arc's. Its lower turn may be bigger; where it can't reach xe, the caller's connector leads on.
     */
    private static Outline fromCounter(float jx, float y0, float xe, float y1, float limit, float counterRadius) {
        Outline sh = outlineXY(jx, y0, xe, y1, limit);
        if (xe <= jx) {
            return sh;
        }
        float h = y1 - y0;
        float rMin = Math.min(counterRadius, h / 2);
        Piece top = sh.pieces().get(0);
        if (!top.vertical() && top.r() >= rMin - 0.01f) {
            return sh;
        }
        float left = jx - rMin;
        float rc = Math.min(xe - left, h - rMin);
        return new Outline(left, List.of(Piece.arc(jx, y0 + rMin, rMin, y0, y0 + rMin),
                Piece.line(left, y0 + rMin, y1 - rc), Piece.arc(left + rc, y1 - rc, rc, y1 - rc, y1)));
    }

    /** Where an arc's neutral part ends and its turn into the case starts: a half circle at its middle, else where its last turn starts. */
    private static float splitY(Outline sh) {
        List<Piece> pieces = sh.pieces();
        Piece last = pieces.get(pieces.size() - 1);
        if (pieces.size() == 1 && !last.vertical()) {
            return (last.a() + last.b()) / 2;
        }
        return last.vertical() ? last.b() : last.a();
    }

    /** Drawing order of states: excluded / unreachable below, active / inferred on top. */
    private static int rank(Style style) {
        return switch (style) {
            case EXCLUDED, UNREACHABLE -> 0;
            case DEFAULT -> 1;
            case ACTIVE, INFERRED -> 2;
        };
    }

    private static float lineY(Editor editor, int line) {
        return editor.logicalPositionToXY(new LogicalPosition(line, 0)).y + editor.getLineHeight() / 2f;
    }

    /**
     * Part of a curve outline: a quarter / half circle on the left side of its circle (center cx, cy, radius r) or a
     * vertical line at x, covering y from a to b.
     */
    record Piece(boolean vertical, float x, float cx, float cy, float r, float a, float b) {
        static Piece arc(float cx, float cy, float r, float a, float b) {
            return new Piece(false, Float.NaN, cx, cy, r, a, b);
        }

        static Piece line(float x, float a, float b) {
            return new Piece(true, x, Float.NaN, Float.NaN, 0, a, b);
        }

        /** x at height y (y within a..b). */
        float xAt(float y) {
            return vertical ? x : cx - (float) Math.sqrt(Math.max(0, r * r - (y - cy) * (y - cy)));
        }
    }

    /** A curve from top to bottom, bulging left; {@code left}: its leftmost x. */
    record Outline(float left, List<Piece> pieces) {
    }

    /** Half circle from (x, y0) to (x, y1) if it stays right of the limit, else quarter + vertical + quarter. */
    private static Outline outline(float x, float y0, float y1, float limit) {
        float r = (y1 - y0) / 2;
        if (x - r >= limit) {
            return new Outline(x - r, List.of(Piece.arc(x, (y0 + y1) / 2, r, y0, y1)));
        }
        float radius = Math.max(0, Math.min(r, x - limit));
        if (radius < 0.5f) {
            return new Outline(x, List.of(Piece.line(x, y0, y1)));
        }
        return new Outline(x - radius, List.of(Piece.arc(x, y0 + radius, radius, y0, y0 + radius),
                Piece.line(x - radius, y0 + radius, y1 - radius), Piece.arc(x, y1 - radius, radius, y1 - radius, y1)));
    }

    /**
     * A curve with one end missing (block without start / end tag): a quarter circle at the existing end ({@code x}),
     * a vertical line to the other end, which stays open. Radius as in {@link #outline}.
     */
    private static Outline outlineOpen(float x, float y0, float y1, float limit, boolean openTop) {
        float r = Math.max(0, Math.min((y1 - y0) / 2, x - limit));
        if (r < 0.5f) {
            return new Outline(x, List.of(Piece.line(x, y0, y1)));
        }
        return new Outline(x - r, openTop
                ? List.of(Piece.line(x - r, y0, y1 - r), Piece.arc(x, y1 - r, r, y1 - r, y1))
                : List.of(Piece.arc(x, y0 + r, r, y0, y0 + r), Piece.line(x - r, y0 + r, y1)));
    }

    /**
     * A curve whose ends turn horizontal at different x (next to a counter arc): quarter circle of radius xTop - L,
     * vertical line at L, quarter circle of radius xBot - L. L as far left as the radii fit the height, not left of
     * the limit. Where the ends are further apart than the height allows, the turn at the nearer end takes at most
     * half the height, the other one the rest, and the end further right is reached by a horizontal piece: the
     * curve's end at the top / bottom is then left of xTop / xBot, and the caller draws that piece (see
     * {@link #startX} / {@link #endX}). Before, a turn got a radius larger than the height and the curve ran back up.
     */
    static Outline outlineXY(float xTop, float y0, float xBot, float y1, float limit) {
        float h = y1 - y0;
        float left = Math.max(limit, (xTop + xBot - h) / 2);
        if (left <= Math.min(xTop, xBot) - 0.5f) {
            return quarters(xTop, y0, xBot, y1, left);
        }
        float near = Math.min(xTop, xBot);
        float r = Math.max(0.5f, Math.min(near - limit, h / 2));
        left = near - r;
        boolean topNear = xTop == near;
        float ro = topNear ? r : Math.min(xTop - left, h - r);
        float rc = topNear ? Math.min(xBot - left, h - r) : r;
        return new Outline(left, List.of(Piece.arc(left + ro, y0 + ro, ro, y0, y0 + ro),
                Piece.line(left, y0 + ro, y1 - rc), Piece.arc(left + rc, y1 - rc, rc, y1 - rc, y1)));
    }

    /** x where the outline starts at its top (y0): the top turn's end; left of xTop after a horizontal piece. */
    static float startX(Outline outline) {
        Piece p = outline.pieces().get(0);
        return p.vertical() ? p.x() : p.cx();
    }

    /** x where the outline ends at its bottom (y1). */
    static float endX(Outline outline) {
        Piece p = outline.pieces().get(outline.pieces().size() - 1);
        return p.vertical() ? p.x() : p.cx();
    }

    /**
     * A branch with parallel opening arcs: quarter + vertical + quarter, so each further opening can join the
     * vertical part with the same radius. The radius is half the room below the last opening: then the last
     * opening's quarter circle is the upper half of the closing turn's circle and flows into it tangentially. No
     * cap at one line (user decision 2026-12-14: long groups get big curves).
     */
    static Outline outlineMulti(float xTop, float y0, float xBot, float y1, float lastOpen, float limit) {
        float room = Math.max(1, (y1 - lastOpen) / 2);
        float left = Math.max(limit, Math.max(xTop, xBot) - room);
        left = Math.min(left, Math.min(xTop, xBot) - 0.5f);
        return quarters(xTop, y0, xBot, y1, left);
    }

    /** sin 45°: a heart end's circle reaches the point R * HALF_SQRT2 above / below its center, as far right. */
    private static final float HALF_SQRT2 = (float) Math.sqrt(0.5);

    /**
     * A curve with a heart end at the top / bottom ({@code pTop} / {@code pBot}: x of the heart's point, NaN for a
     * plain end turning horizontal at {@code xTop} / {@code xBot}): the end's circle touches the vertical line at L
     * and passes through the point at 45°, so its radius is (p - L) / (1 - sin 45°) and it takes radius * sin 45° of
     * the height. L as far left as the ends fit the height, not left of the limit (if it does not fit at all: the
     * limit gives way).
     */
    private static Outline outlineHeart(float xTop, float y0, float xBot, float y1, float limit, float pTop, float pBot) {
        boolean ht = !Float.isNaN(pTop);
        boolean hb = !Float.isNaN(pBot);
        float g = 1 / (1 - HALF_SQRT2);
        // height used by an end, as a function of L: c * (e - L)
        float cTop = ht ? g * HALF_SQRT2 : 1;
        float eTop = ht ? pTop : xTop;
        float cBot = hb ? g * HALF_SQRT2 : 1;
        float eBot = hb ? pBot : xBot;
        float left = Math.max(limit, (cTop * eTop + cBot * eBot - (y1 - y0)) / (cTop + cBot));
        left = Math.min(left, Math.min(eTop, eBot) - 0.5f);
        Piece top;
        if (ht) {
            float r = (pTop - left) * g;
            top = Piece.arc(left + r, y0 + r * HALF_SQRT2, r, y0, y0 + r * HALF_SQRT2);
        } else {
            float r = xTop - left;
            top = Piece.arc(xTop, y0 + r, r, y0, y0 + r);
        }
        Piece bottom;
        if (hb) {
            float r = (pBot - left) * g;
            bottom = Piece.arc(left + r, y1 - r * HALF_SQRT2, r, y1 - r * HALF_SQRT2, y1);
        } else {
            float r = xBot - left;
            bottom = Piece.arc(xBot, y1 - r, r, y1 - r, y1);
        }
        return new Outline(left, List.of(top, Piece.line(left, top.b(), bottom.a()), bottom));
    }

    private static Outline quarters(float xTop, float y0, float xBot, float y1, float left) {
        float ro = xTop - left;
        float rc = xBot - left;
        return new Outline(left, List.of(Piece.arc(xTop, y0 + ro, ro, y0, y0 + ro),
                Piece.line(left, y0 + ro, y1 - rc), Piece.arc(xBot, y1 - rc, rc, y1 - rc, y1)));
    }

    /** Appends the part of the outline between ya and yb (continuing the path, or starting it). */
    private static void appendRange(Path2D path, List<Piece> pieces, float ya, float yb) {
        for (Piece p : pieces) {
            float lo = Math.max(p.a(), ya);
            float hi = Math.min(p.b(), yb);
            if (hi <= lo) {
                continue;
            }
            if (p.vertical()) {
                if (path.getCurrentPoint() == null) {
                    path.moveTo(p.x(), lo);
                } else {
                    path.lineTo(p.x(), lo);
                }
                path.lineTo(p.x(), hi);
            } else if (p.r() > 0) {
                // Arc2D angles: degrees counterclockwise from 3 o'clock; on the left side y = cy - r sin(angle)
                double from = 180 - Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, (p.cy() - lo) / p.r()))));
                double to = 180 - Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, (p.cy() - hi) / p.r()))));
                path.append(new Arc2D.Float(p.cx() - p.r(), p.cy() - p.r(), 2 * p.r(), 2 * p.r(),
                        (float) from, (float) (to - from), Arc2D.OPEN), true);
            }
        }
    }

    /** Right-bulging counter arc from (x, ya) down to (x, yb): half circle, or quarter + vertical + quarter. */
    private static Path2D counterPath(float x, float ya, float yb, float maxRadius) {
        float r = Math.min((yb - ya) / 2, maxRadius);
        Path2D path = new Path2D.Float();
        path.moveTo(x, ya);
        path.append(new Arc2D.Float(x - r, ya, 2 * r, 2 * r, 90, -90, Arc2D.OPEN), true);
        path.lineTo(x + r, yb - r);
        path.append(new Arc2D.Float(x - r, yb - 2 * r, 2 * r, 2 * r, 0, -90, Arc2D.OPEN), true);
        return path;
    }

    /**
     * A branch with parallel opening arcs, in parts with their own states (see {@link Detail}): opening 0 (top
     * connector + top quarter), segment j of the shared curve (from where opening j joins to where opening j+1
     * joins; the last one down to the closing, with the bottom connector), and the further openings: quarter circles
     * from their tag into the curve. Without detail, every part gets the branch's style.
     */
    private static void multiCurves(Editor editor, Layout layout, List<Curve> curves, List<Piece> pieces, int[] open,
                                    float y0, float y1, float @Nullable [] topConn, float @Nullable [] botConn,
                                    Style base, @Nullable Detail d, Line lineStyle) {
        int m = open.length;
        // further openings: where they join the curve (fixed point: radius = tag x - curve x at y + radius)
        float[] joinY = new float[m];
        float[][] arcs = new float[m][];
        for (int j = 1; j < m; j++) {
            float y = lineY(editor, open[j]);
            float te = layout.tagX(editor, open[j]);
            float r = 0;
            boolean ok = true;
            for (int it = 0; it < 30; it++) {
                Float x = xAt(pieces, Math.min(y + r, y1));
                if (x == null) {
                    ok = false;
                    break;
                }
                float next = te - x;
                if (Math.abs(next - r) < 0.01f) {
                    r = next;
                    break;
                }
                r = next;
            }
            r = Math.min(r, y1 - y);
            if (ok && r > 0.5f) {
                arcs[j] = new float[]{te, y, r};
                joinY[j] = y + r;
            } else {
                joinY[j] = Float.NaN;
            }
        }
        Piece first = pieces.get(0);
        float topEnd = Math.max(y0, Math.min(first.vertical() ? y0 : first.b(), y1));
        Path2D p0 = new Path2D.Float();
        if (topConn != null) {
            p0.moveTo(topConn[0], topConn[2]);
            p0.lineTo(topConn[1], topConn[2]);
        }
        appendRange(p0, pieces, y0, topEnd);
        curves.add(new Curve(p0, d == null ? base : style(d.opens()[0]), y0, topEnd, lineStyle));
        float from = topEnd;
        for (int j = 0; j < m; j++) {
            float to = j + 1 < m ? (Float.isNaN(joinY[j + 1]) ? from : Math.max(from, joinY[j + 1])) : y1;
            Path2D seg = new Path2D.Float();
            appendRange(seg, pieces, from, to);
            if (j == m - 1 && botConn != null) {
                if (seg.getCurrentPoint() == null) {
                    seg.moveTo(botConn[0], botConn[2]);
                }
                seg.lineTo(botConn[1], botConn[2]);
            }
            if (seg.getCurrentPoint() != null) {
                curves.add(new Curve(seg, d == null ? base : style(d.segs()[j]), from, to, lineStyle));
            }
            from = to;
        }
        for (int j = 1; j < m; j++) {
            if (arcs[j] == null) {
                continue;
            }
            float te = arcs[j][0];
            float y = arcs[j][1];
            float r = arcs[j][2];
            Path2D path = new Path2D.Float();
            path.moveTo(te, y);
            path.append(new Arc2D.Float(te - r, y, 2 * r, 2 * r, 90, 90, Arc2D.OPEN), true);
            curves.add(new Curve(path, d == null ? base : style(d.opens()[j]), y, y + r, lineStyle));
        }
    }

    private static @Nullable Float xAt(List<Piece> pieces, float y) {
        for (Piece p : pieces) {
            if (p.b() >= p.a() && y >= p.a() - 0.01f && y <= p.b() + 0.01f) {
                return p.xAt(y);
            }
        }
        return null;
    }

    /**
     * Appends a curve from (x, y0) down to (x, y1), bulging left: a half circle if it stays right of {@code limit},
     * otherwise a vertical line at the limit with a quarter circle at each end. Returns the leftmost x.
     */
    private static float appendCurve(Path2D path, float x, float y0, float y1, float limit) {
        float r = (y1 - y0) / 2;
        if (x - r >= limit) {
            path.append(new Arc2D.Float(x - r, y0, 2 * r, 2 * r, 90, 180, Arc2D.OPEN), true);
            return x - r;
        }
        float radius = Math.max(0, Math.min(r, x - limit));
        if (radius < 0.5f) {
            path.lineTo(x, y1);
            return x;
        }
        path.append(new Arc2D.Float(x - radius, y0, 2 * radius, 2 * radius, 90, 90, Arc2D.OPEN), true);
        path.lineTo(x - radius, y1 - radius);
        path.append(new Arc2D.Float(x - radius, y1 - 2 * radius, 2 * radius, 2 * radius, 180, 90, Arc2D.OPEN), true);
        return x - radius;
    }

    private static float min(float[] values) {
        float m = Float.MAX_VALUE;
        for (float v : values) {
            m = Math.min(m, v);
        }
        return m;
    }

    private static Style style(Branch branch) {
        return switch (branch) {
            case DEFAULT -> Style.DEFAULT;
            case ACTIVE -> Style.ACTIVE;
            case EXCLUDED -> Style.EXCLUDED;
            case INFERRED -> Style.INFERRED;
            case UNREACHABLE -> Style.UNREACHABLE;
        };
    }

    // ---------------------------------------------------------------- painting

    /**
     * Class background (user design, see spec/class-background.md): the area inside the arcs of classes, without the
     * arcs of the functions directly in a class and without the doc comments of both (comment lines directly above; from the
     * least indented of their lines to the right, down to the arc's top). In pre-order, so a class inside a method
     * is tinted again. Null if there is no class arc.
     */
    private static @Nullable Area classTint(Editor editor, State state, @Nullable Rectangle clip, int shift) {
        List<Region> regions = new ArrayList<>();
        curves(editor, state, regions, clip, shift, null);
        Layout layout = state.layout;
        if (regions.isEmpty() || layout == null) {
            return null;
        }
        Document doc = editor.getDocument();
        float tagGap = JBUIScale.scale((float) TAG_GAP);
        Area tint = new Area();
        boolean any = false;
        for (Region r : regions) {
            Block b = r.block();
            int docLine = b.docLine();
            if (docLine >= 0 && docLine < doc.getLineCount()) {
                float x = Float.MAX_VALUE;
                for (int l = docLine; l < b.tagLines()[0] && l < doc.getLineCount(); l++) {
                    if (indentColumn(editor, doc, l) >= 0) {
                        x = Math.min(x, layout.tagX(editor, l) + tagGap);
                    }
                }
                float top = editor.logicalPositionToXY(new LogicalPosition(docLine, 0)).y;
                if (x < Float.MAX_VALUE && r.top() > top) {
                    tint.subtract(new Area(new Rectangle2D.Float(x, top, FAR_RIGHT - x, r.top() - top)));
                }
            }
            if (b.classLike()) {
                tint.add(r.area());
                any = true;
            } else {
                tint.subtract(r.area());
            }
        }
        return any ? tint : null;
    }

    /**
     * Fills the class background, if enabled; {@code dx} shifts content coordinates into the target component. In the
     * gutter, the caret row is left out: the gutter paints it before the line markers. {@code shift}: see
     * {@link Layout}.
     */
    private static void paintTint(Editor editor, State state, Graphics g, int dx, int shift, boolean gutter) {
        if (!CodeBlockArcsSettings.getInstance().isClassBackground()) {
            return;
        }
        Color color = editor.getColorsScheme().getColor(CodeBlockArcsColors.CLASS_BACKGROUND);
        if (color == null) {
            return;
        }
        Area tint = classTint(editor, state, g.getClipBounds(), shift);
        if (tint == null) {
            return;
        }
        if (gutter && editor.getSettings().isCaretRowShown()) {
            int lineHeight = editor.getLineHeight();
            for (Caret caret : editor.getCaretModel().getAllCarets()) {
                if (!caret.hasSelection()) {
                    int y = editor.visualLineToY(caret.getVisualPosition().line);
                    tint.subtract(new Area(new Rectangle2D.Float(-FAR_RIGHT, y, 2 * FAR_RIGHT, lineHeight)));
                }
            }
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(dx, 0);
            g2.setColor(color);
            g2.fill(tint);
        } finally {
            g2.dispose();
        }
    }

    /**
     * Whether branch {@code k} of {@code b} is a loop's body (non-conditional; not the else of Twig's for ... else),
     * drawn as a double line when the setting asks for it.
     */
    private static boolean doubleLine(Block b, int k) {
        boolean[] plain = b.nonConditional();
        return b.kind() == ArcsBlock.Kind.LOOP && plain != null && k < plain.length && plain[k];
    }

    /** Whether the teeth setting covers {@code b}: functions and methods, or also classes. */
    private static boolean teeth(Block b, String mode) {
        if (b.kind() != ArcsBlock.Kind.SCOPE || CodeBlockArcsSettings.TEETH_NONE.equals(mode)) {
            return false;
        }
        return !b.classLike() || CodeBlockArcsSettings.TEETH_CLASSES.equals(mode);
    }

    /** Whether the glow setting covers {@code b}: functions (not in a class), or also methods. */
    private static boolean glows(List<Block> blocks, Block b, String mode) {
        if (b.kind() != ArcsBlock.Kind.SCOPE || b.classLike() || CodeBlockArcsSettings.GLOW_NONE.equals(mode)) {
            return false;
        }
        boolean method = b.parent() >= 0 && blocks.get(b.parent()).classLike();
        return !method || CodeBlockArcsSettings.GLOW_METHODS.equals(mode);
    }

    /**
     * The glow on the outside (left) of function arcs (setting): strokes of decreasing width along each run of the
     * outline, clipped to its outside (the area right of the run, closed far to the right, is cut away), in bands
     * from the widest to the narrowest. On a separate layer, each band's stroke replaces what is there (Src), so a
     * pixel ends with the opacity of the narrowest band over it, i.e. of the nearest arc: overlapping glows (between
     * two methods) combine by their maximum instead of adding up. Butt caps: the glow ends where the outline meets
     * the code. {@code dx} shifts content coordinates into the target component; {@code shift}: see {@link Layout}.
     */
    private static void paintGlow(Editor editor, State state, Graphics g, int dx, int shift) {
        String mode = CodeBlockArcsSettings.getInstance().getGlow();
        Rectangle clip = g.getClipBounds();
        if (CodeBlockArcsSettings.GLOW_NONE.equals(mode) || clip == null || clip.isEmpty()) {
            return;
        }
        Rectangle area = new Rectangle(clip.x - dx, clip.y, clip.width, clip.height); // content coordinates
        List<Edge> edges = new ArrayList<>();
        curves(editor, state, null, area, shift, edges);
        Layout layout = state.layout;
        if (layout == null) {
            return;
        }
        List<Block> blocks = layout.model().blocks();
        edges.removeIf(e -> !glows(blocks, e.block(), mode));
        if (edges.isEmpty()) {
            return;
        }
        float width = editor.getLineHeight();
        List<Color> colors = new ArrayList<>();
        List<List<Shape>> outsides = new ArrayList<>();
        for (Edge e : edges) {
            colors.add(editor.getColorsScheme().getColor(e.style().key));
            List<Shape> out = new ArrayList<>();
            for (Path2D run : e.runs()) {
                Area outside = new Area(new Rectangle2D.Float(-FAR_RIGHT, e.top() - 2 * width, 2 * FAR_RIGHT,
                        e.bottom() - e.top() + 4 * width));
                Point2D start = firstPoint(run);
                Point2D end = run.getCurrentPoint();
                Path2D right = new Path2D.Float(run);
                right.lineTo(FAR_RIGHT, end.getY());
                right.lineTo(FAR_RIGHT, start.getY());
                right.closePath();
                outside.subtract(new Area(right));
                out.add(outside);
            }
            outsides.add(out);
        }
        BufferedImage layer = ImageUtil.createImage(g, clip.width, clip.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D lg = layer.createGraphics();
        try {
            lg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            lg.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            lg.setComposite(AlphaComposite.Src);
            lg.translate(-clip.x + dx, -clip.y);
            AffineTransform base = lg.getTransform();
            float band = JBUIScale.scale(GLOW_BAND);
            for (float d = width; d > 0; d -= band) {
                float t = Math.max(0, d - band / 2) / width;
                float alpha = GLOW_ALPHA * (1 - t) * (1 - t);
                lg.setStroke(new BasicStroke(2 * d, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                for (int i = 0; i < edges.size(); i++) {
                    Color c = colors.get(i);
                    if (c == null) {
                        continue;
                    }
                    lg.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(c.getAlpha() * alpha)));
                    List<Path2D> runs = edges.get(i).runs();
                    for (int k = 0; k < runs.size(); k++) {
                        lg.setTransform(base);
                        lg.setClip(outsides.get(i).get(k));
                        lg.draw(runs.get(k));
                    }
                }
            }
        } finally {
            lg.dispose();
        }
        UIUtil.drawImage(g, layer, clip.x, clip.y, null);
    }

    private static Point2D firstPoint(Path2D path) {
        float[] c = new float[6];
        PathIterator it = path.getPathIterator(null);
        it.currentSegment(c);
        return new Point2D.Float(c[0], c[1]);
    }

    /**
     * Draws the curves in round dots (SCOPE blocks: a thin faint solid line); {@code dx} shifts content coordinates
     * into the target component. {@code shift}: see {@link Layout}.
     */
    private static void paintCurves(Editor editor, State state, Graphics g, int dx, int shift) {
        Rectangle clip = g.getClipBounds();
        String teethMode = CodeBlockArcsSettings.getInstance().getTeeth();
        List<Edge> edges = CodeBlockArcsSettings.TEETH_NONE.equals(teethMode) ? null : new ArrayList<>();
        List<Curve> curves = curves(editor, state, null, clip, shift, edges);
        if (curves.isEmpty() && (edges == null || edges.isEmpty())) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.translate(dx, 0);
            for (Curve curve : curves) {
                if (clip != null && (curve.bottom() < clip.y - 4 || curve.top() > clip.y + clip.height + 4)) {
                    continue;
                }
                Style style = curve.style();
                Color color = editor.getColorsScheme().getColor(style.key);
                if (color == null) {
                    continue;
                }
                if (curve.line() == Line.GROW) {
                    paintGrowing(editor, g2, curve, color);
                    continue;
                }
                if (curve.line() == Line.GROWN) {
                    boolean active = style == Style.ACTIVE || style == Style.INFERRED;
                    g2.setColor(color);
                    g2.setStroke(new BasicStroke(JBUIScale.scale(active ? DOT_ACTIVE : DOT),
                            BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                    g2.draw(curve.path());
                    continue;
                }
                if (curve.line() == Line.DOUBLE) {
                    // a wide stroke with its middle cut out: two lines that follow the path exactly
                    boolean active = style == Style.ACTIVE || style == Style.INFERRED;
                    float alpha = active ? PLAIN_ALPHA_ACTIVE : PLAIN_ALPHA;
                    g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(),
                            Math.round(color.getAlpha() * alpha)));
                    float gap = JBUIScale.scale(LOOP_GAP);
                    Area area = new Area(new BasicStroke(2 * JBUIScale.scale(PLAIN_LINE) + gap,
                            BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND).createStrokedShape(curve.path()));
                    area.subtract(new Area(new BasicStroke(gap, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND)
                            .createStrokedShape(curve.path())));
                    g2.fill(area);
                    continue;
                }
                if (curve.line() != Line.DOTS) {
                    boolean active = style == Style.ACTIVE || style == Style.INFERRED;
                    boolean plain = curve.line() == Line.PLAIN;
                    float alpha = plain ? (active ? PLAIN_ALPHA_ACTIVE : PLAIN_ALPHA)
                            : curve.line() == Line.CLASS ? CLASS_ALPHA : SCOPE_ALPHA;
                    g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(),
                            Math.round(color.getAlpha() * alpha)));
                    float width = plain ? PLAIN_LINE : active ? SCOPE_LINE_ACTIVE : SCOPE_LINE;
                    g2.setStroke(new BasicStroke(JBUIScale.scale(width),
                            BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                    g2.draw(curve.path());
                    continue;
                }
                float dot = JBUIScale.scale(style.dot);
                float period = dot + JBUIScale.scale(style.gap);
                Color altColor = style.alternating ? editor.getColorsScheme().getColor(Style.DEFAULT.key) : null;
                paintDots(g2, curve.path(), period, dot, color, JBUIScale.scale(Style.DEFAULT.dot), altColor);
            }
            if (edges != null) {
                float reach = JBUIScale.scale(TEETH_LENGTH);
                for (Edge e : edges) {
                    if (!teeth(e.block(), teethMode) || clip != null
                            && (e.bottom() < clip.y - reach || e.top() > clip.y + clip.height + reach)) {
                        continue;
                    }
                    Color color = editor.getColorsScheme().getColor(e.style().key);
                    if (color != null) {
                        boolean inward = e.block().classLike();
                        float alpha = inward ? CLASS_ALPHA : SCOPE_ALPHA;
                        g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(),
                                Math.round(color.getAlpha() * alpha)));
                        g2.fill(teethShape(e.runs(), inward));
                    }
                }
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * A {@link Line#GROW} curve: along its flattened path, segment by segment, the width grows from the PLAIN line's
     * to the dots', the opacity from the PLAIN line's to full, and the color from {@code from}'s to the curve's
     * style's. Where it still runs on a shared PLAIN vertical line ({@code trunkX}), the two strokes would add up
     * (30% + 30% looks like 51%); there it only adds the opacity that is missing.
     */
    private static void paintGrowing(Editor editor, Graphics2D g2, Curve curve, Color c1) {
        Style from = curve.from() == null ? Style.DEFAULT : curve.from();
        Color c0 = editor.getColorsScheme().getColor(from.key);
        if (c0 == null) {
            c0 = c1;
        }
        float w0 = JBUIScale.scale(PLAIN_LINE);
        boolean active1 = curve.style() == Style.ACTIVE || curve.style() == Style.INFERRED;
        float w1 = JBUIScale.scale(active1 ? DOT_ACTIVE : DOT);
        float a0 = from == Style.ACTIVE || from == Style.INFERRED ? PLAIN_ALPHA_ACTIVE : PLAIN_ALPHA;
        List<float[]> pts = new ArrayList<>();
        float[] seg = new float[6];
        for (PathIterator it = curve.path().getPathIterator(null, 0.05); !it.isDone(); it.next()) {
            int type = it.currentSegment(seg);
            if (type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_LINETO) {
                pts.add(new float[]{seg[0], seg[1]});
            }
        }
        float total = 0;
        float[] len = new float[pts.size()];
        for (int k = 1; k < pts.size(); k++) {
            total += (float) Math.hypot(pts.get(k)[0] - pts.get(k - 1)[0], pts.get(k)[1] - pts.get(k - 1)[1]);
            len[k] = total;
        }
        if (total <= 0) {
            return;
        }
        for (int k = 1; k < pts.size(); k++) {
            float[] p = pts.get(k - 1);
            float[] q = pts.get(k);
            float t = (len[k - 1] + len[k]) / 2 / total;
            float w = w0 + (w1 - w0) * t;
            float alpha = a0 + (1 - a0) * t;
            if (!Float.isNaN(curve.trunkX())) {
                float d = Math.abs((p[0] + q[0]) / 2 - curve.trunkX());
                float f = Math.max(0, Math.min(1, 1 - d / ((w + w0) / 2))); // how much of the vertical line it covers
                float missing = Math.max(0, 1 - (1 - alpha) / (1 - a0)); // over a0, what gives alpha in total
                alpha = alpha + (missing - alpha) * f;
            }
            g2.setColor(mix(c0, c1, t, alpha));
            g2.setStroke(new BasicStroke(w, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g2.draw(new java.awt.geom.Line2D.Float(p[0], p[1], q[0], q[1]));
        }
    }

    /** {@code c0} mixed with {@code c1} by {@code t}, at the given opacity. */
    private static Color mix(Color c0, Color c1, float t, float alpha) {
        int r = Math.round(c0.getRed() + (c1.getRed() - c0.getRed()) * t);
        int g = Math.round(c0.getGreen() + (c1.getGreen() - c0.getGreen()) * t);
        int b = Math.round(c0.getBlue() + (c1.getBlue() - c0.getBlue()) * t);
        float a = (c0.getAlpha() + (c1.getAlpha() - c0.getAlpha()) * t) / 255f;
        return new Color(r, g, b, Math.max(0, Math.min(255, Math.round(255 * a * alpha))));
    }

    /**
     * The teeth along an outline (see {@code TEETH_*}), as one shape (overlapping bases don't get darker). Outward =
     * left of the direction of travel (the runs go from top to bottom), so on a counter arc its concave side; inward
     * (classes): right. The radius of the curve at a place is the radius of the circle through three neighbouring
     * points of the flattened outline (straight: none); its center tells whether a tooth points inside the curve.
     */
    private static Path2D teethShape(List<Path2D> runs, boolean inward) {
        float step = JBUIScale.scale(TEETH_SPACING);
        float full = JBUIScale.scale(TEETH_LENGTH);
        float overlap = JBUIScale.scale(TEETH_OVERLAP);
        float h = JBUIScale.scale(TEETH_SAMPLE);
        float sg = inward ? -1 : 1;
        Path2D shape = new Path2D.Float();
        for (Path2D run : runs) {
            // the flattened outline, without repeated points
            List<float[]> pts = new ArrayList<>();
            float[] c = new float[6];
            for (PathIterator it = run.getPathIterator(null, 0.2); !it.isDone(); it.next()) {
                int type = it.currentSegment(c);
                if (type == PathIterator.SEG_CLOSE) {
                    continue;
                }
                float[] last = pts.isEmpty() ? null : pts.get(pts.size() - 1);
                if (last == null || Math.hypot(c[0] - last[0], c[1] - last[1]) > 1e-3) {
                    pts.add(new float[]{c[0], c[1]});
                }
            }
            int n = pts.size();
            if (n < 2) {
                continue;
            }
            // per point: radius and center of the circle through it and its neighbours
            float[] radius = new float[n];
            float[][] center = new float[n][];
            Arrays.fill(radius, Float.POSITIVE_INFINITY);
            for (int i = 1; i < n - 1; i++) {
                float[] a = pts.get(i - 1);
                float[] b = pts.get(i);
                float[] d = pts.get(i + 1);
                double det = 2 * (a[0] * (b[1] - d[1]) + b[0] * (d[1] - a[1]) + d[0] * (a[1] - b[1]));
                if (Math.abs(det) < 1e-9) {
                    continue;
                }
                double sa = a[0] * a[0] + a[1] * a[1];
                double sb = b[0] * b[0] + b[1] * b[1];
                double sd = d[0] * d[0] + d[1] * d[1];
                double ux = (sa * (b[1] - d[1]) + sb * (d[1] - a[1]) + sd * (a[1] - b[1])) / det;
                double uy = (sa * (d[0] - b[0]) + sb * (a[0] - d[0]) + sd * (b[0] - a[0])) / det;
                radius[i] = (float) Math.hypot(ux - b[0], uy - b[1]);
                center[i] = new float[]{(float) ux, (float) uy};
            }
            // samples every h px: position, normal, tangent, longest tooth there
            List<float[]> samples = new ArrayList<>(); // {x, y, nx, ny, tx, ty, length}
            float walked = 0;
            for (int i = 1; i < n; i++) {
                float[] p0 = pts.get(i - 1);
                float[] p1 = pts.get(i);
                float len = (float) Math.hypot(p1[0] - p0[0], p1[1] - p0[1]);
                float tx = (p1[0] - p0[0]) / len;
                float ty = (p1[1] - p0[1]) / len;
                float nx = -sg * ty;
                float ny = sg * tx;
                for (float d = samples.size() * h - walked; d <= len; d += h) {
                    float px = p0[0] + tx * d;
                    float py = p0[1] + ty * d;
                    int v = d < len / 2 ? i - 1 : i;
                    float max = full;
                    if (center[v] != null) {
                        boolean inside = (center[v][0] - px) * nx + (center[v][1] - py) * ny > 0;
                        max = Math.min(full, radius[v] * (inside ? 0.5f : 1));
                    }
                    samples.add(new float[]{px, py, nx, ny, tx, ty, max});
                }
                walked += len;
            }
            int m = samples.size();
            if (m == 0) {
                continue;
            }
            for (int i = 1; i < m; i++) {
                samples.get(i)[6] = Math.min(samples.get(i)[6], samples.get(i - 1)[6] + TEETH_GROWTH * h);
            }
            for (int i = m - 2; i >= 0; i--) {
                samples.get(i)[6] = Math.min(samples.get(i)[6], samples.get(i + 1)[6] + TEETH_GROWTH * h);
            }
            float total = (m - 1) * h;
            java.util.function.IntFunction<float[]> sampleAt = k -> samples.get(Math.max(0, Math.min(m - 1, k)));
            java.util.function.DoubleUnaryOperator width = d -> step * Math.max(TEETH_MIN_SCALE,
                    Math.min(1, sampleAt.apply(Math.round((float) d / h))[6] / full));
            // each base starts where the previous one ends: d' = d + w(d)/2 + w(d')/2, solved by iteration
            double d = width.applyAsDouble(0) / 2;
            while (d <= total + width.applyAsDouble(d) / 2 - 0.5) {
                float[] s = sampleAt.apply((int) Math.round(d / h));
                float w = (float) width.applyAsDouble(d) + overlap;
                float bx = s[4] * w / 2;
                float by = s[5] * w / 2;
                shape.moveTo(s[0] - bx, s[1] - by);
                shape.lineTo(s[0] + bx, s[1] + by);
                shape.lineTo(s[0] + s[2] * s[6], s[1] + s[3] * s[6]);
                shape.closePath();
                double e = d + width.applyAsDouble(d);
                for (int k = 0; k < 3; k++) {
                    e = d + width.applyAsDouble(d) / 2 + width.applyAsDouble(e) / 2;
                }
                d = e;
            }
        }
        return shape;
    }

    /**
     * Places round dots along the path, {@code period} apart, starting at its first point. The same path gives the
     * same dots in the text area and in the gutter, so the two halves line up. With {@code altColor}, every other
     * dot is drawn in that color and {@code altDot} size instead.
     */
    private static void paintDots(Graphics2D g, Path2D path, float period, float dot, Color color,
                                  float altDot, @Nullable Color altColor) {
        g.setColor(color);
        int index = 0;
        float[] c = new float[6];
        float px = 0;
        float py = 0;
        float next = 0; // distance along the path to the next dot
        for (PathIterator it = path.getPathIterator(null, 0.2); !it.isDone(); it.next()) {
            int type = it.currentSegment(c);
            if (type == PathIterator.SEG_MOVETO) {
                px = c[0];
                py = c[1];
                continue;
            }
            if (type != PathIterator.SEG_LINETO) {
                continue;
            }
            float sx = c[0] - px;
            float sy = c[1] - py;
            float length = (float) Math.hypot(sx, sy);
            while (next <= length) {
                float t = length == 0 ? 0 : next / length;
                float x = px + sx * t;
                float y = py + sy * t;
                float d = dot;
                if (altColor != null) {
                    boolean alt = index++ % 2 == 1;
                    g.setColor(alt ? altColor : color);
                    d = alt ? altDot : dot;
                }
                g.fill(new Ellipse2D.Float(x - d / 2, y - d / 2, d, d));
                next += period;
            }
            next -= length;
            px = c[0];
            py = c[1];
        }
    }

    /** Paints the curves in the text area. */
    private record TextPainter(State state) implements CustomHighlighterRenderer {
        @Override
        public void paint(@NotNull Editor editor, @NotNull RangeHighlighter highlighter, @NotNull Graphics g) {
            int shift = horizontalShift(editor);
            paintCurves(editor, state, g, shift, shift);
        }
    }

    /**
     * Paints the class background in the text area, before any other background (caret row, selection, search
     * results, ...). {@link CustomHighlighterOrder} is experimental API (verifyPlugin: "Compatible", 3 experimental
     * usages); it is the replacement of {@code isForeground()}, which is deprecated for removal and could only place
     * it after the other backgrounds (an opaque tint would hide them).
     */
    private record TextTintPainter(State state) implements CustomHighlighterRenderer {
        @Override
        public void paint(@NotNull Editor editor, @NotNull RangeHighlighter highlighter, @NotNull Graphics g) {
            int shift = horizontalShift(editor);
            paintTint(editor, state, g, shift, shift, false);
        }

        @Override
        public @NotNull CustomHighlighterOrder getOrder() {
            return CustomHighlighterOrder.BEFORE_BACKGROUND;
        }
    }

    /**
     * Paints the glow of function arcs in the text area: after the backgrounds (caret row, selection, ...), before the
     * text (experimental {@link CustomHighlighterOrder}, as for the class background).
     */
    private record GlowPainter(State state) implements CustomHighlighterRenderer {
        @Override
        public void paint(@NotNull Editor editor, @NotNull RangeHighlighter highlighter, @NotNull Graphics g) {
            int shift = horizontalShift(editor);
            paintGlow(editor, state, g, shift, shift);
        }

        @Override
        public @NotNull CustomHighlighterOrder getOrder() {
            return CustomHighlighterOrder.AFTER_BACKGROUND;
        }
    }

    /** Paints the class background where it lies in the gutter (lowest layer: under the other line markers). */
    private record GutterTintPainter(State state) implements LineMarkerRendererEx {
        @Override
        public @NotNull Position getPosition() {
            return Position.CUSTOM;
        }

        @Override
        public void paint(@NotNull Editor editor, @NotNull Graphics g, @NotNull Rectangle r) {
            paintTint(editor, state, g, r.x + r.width, horizontalShift(editor), true);
        }
    }

    /**
     * Paints the parts of the glow and of the curves that lie left of the text area, in the gutter. (The glow here,
     * not after the class background in {@link GutterTintPainter}: there the class background covered it.)
     */
    private record GutterPainter(State state) implements LineMarkerRendererEx {
        @Override
        public @NotNull Position getPosition() {
            return Position.CUSTOM;
        }

        @Override
        public void paint(@NotNull Editor editor, @NotNull Graphics g, @NotNull Rectangle r) {
            paintGlow(editor, state, g, r.x + r.width, horizontalShift(editor));
            paintCurves(editor, state, g, r.x + r.width, horizontalShift(editor));
        }
    }

    /**
     * Paints nothing; makes the gutter show its left free painters area and reports where that area starts,
     * which is the left limit for the curves.
     */
    private record AreaProbe(State state) implements LineMarkerRendererEx {
        @Override
        public @NotNull Position getPosition() {
            return Position.LEFT;
        }

        @Override
        public void paint(@NotNull Editor editor, @NotNull Graphics g, @NotNull Rectangle r) {
            if (state.leftAreaX != r.x) {
                state.leftAreaX = r.x;
                ApplicationManager.getApplication().invokeLater(() -> {
                    if (!editor.isDisposed()) {
                        repaint(editor);
                    }
                });
            }
        }
    }
}
