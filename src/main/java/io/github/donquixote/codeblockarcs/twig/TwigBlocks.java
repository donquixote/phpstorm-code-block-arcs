package io.github.donquixote.codeblockarcs.twig;

import com.intellij.lang.ASTNode;
import com.intellij.openapi.progress.ProcessCanceledException;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.impl.source.tree.TreeUtil;
import com.intellij.psi.tree.IElementType;
import com.jetbrains.twig.TwigTokenTypes;
import com.jetbrains.twig.elements.TwigElementTypes;
import com.jetbrains.twig.elements.TwigTag;
import io.github.donquixote.codeblockarcs.ArcsAssignment;
import io.github.donquixote.codeblockarcs.ArcsBlock;
import io.github.donquixote.codeblockarcs.ArcsBlock.Kind;
import io.github.donquixote.codeblockarcs.ArcsCondition;
import io.github.donquixote.codeblockarcs.ArcsStructure;
import io.github.donquixote.codeblockarcs.ArcsTernary;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds Twig blocks (ported from Twig Arcs' {@code TwigArcsHighlighter}, tag {@code TWIG_ARCS_FINAL}).
 *
 * <p>Twig PSI shape (from the Twig plugin's {@code TwigBlockStatements}):
 * <pre>
 * IF_STATEMENT
 *   IF_TAG, content,
 *   ELSEIF_STATEMENT (ELSEIF_TAG, content, [further ELSEIF_STATEMENT / ELSE_STATEMENT nested here]),
 *   ELSE_STATEMENT (ELSE_TAG, content),
 *   ENDIF_TAG
 * </pre>
 * {@code for ... else} is built the same way. Other statements ({@code block}, {@code macro}, {@code embed},
 * {@code set ... endset}, ...): opening tag, content, structural end tag. A block is an element whose first child is
 * a tag and which has at least one more block tag (else / elseif or a structural end tag); single tags like
 * {@code {% set x = 1 %}} or {@code {% include %}} are not blocks.
 *
 * <p>Tags the Twig plugin doesn't know by name ({@code apply}, {@code cache}, {@code guard}, Drupal's {@code trans},
 * a project's own tags): the Twig parser pairs any {@code {% x %}} with a later {@code {% endx %}} into a generic
 * {@code TWIG_STATEMENT} element (Twig's convention: a block tag ends with {@code end<name>}), with the tags in
 * between as its children. Branch tags inside it: {@code else} / {@code elseif}, and the names in
 * {@link #MIDDLE_TAGS}; any other tag inside is content (it may be a single tag like {@code {% include %}}).
 *
 * <p>Missing tags (while typing): the Twig parser builds no statement for an opening tag without its end tag; the
 * tag and its else / elseif tags are then loose children of the enclosing statement (or the file). A loose opening tag
 * of a kind that always has an end tag ({@link #NEEDS_END}, {@link #NEEDS_END_NAMES}; {@code {% block %}} only
 * without a value) gives a block with a missing end ({@link ArcsBlock#openEnd()}) that reaches to the last content
 * before the enclosing statement's next tag. A loose end tag ({@code {% endif %}}, or any {@code {% endx %}}) gives
 * one with a missing start ({@link ArcsBlock#openStart()}) from the first content after the enclosing statement's
 * previous tag.
 *
 * <p>Blocks whose first and last tag are on one line get no arc: they are no block, only their tags are reported for
 * the matching highlight ({@link ArcsStructure#matchOnly()}), since the IDE doesn't match Twig tags itself.
 *
 * <p>Tags = the whole {@code {% ... %}} tags; they are also the matching highlight. Kinds: {@code if} CONDITIONAL,
 * {@code for} LOOP, {@code macro} SCOPE, anything else OTHER. Conditions: the text between the tag name and
 * {@code %}}, whitespace-normalized, outer parentheses removed; {@code not X} is a negation only if X is a single
 * operand ({@code not a and b} is {@code (not a) and b}: kept opaque); variables = its word tokens. Assignments:
 * {@code {% set a %}} and {@code {% set a, b = ... %}}. Comments: {@code {# #}}. Ternaries: by
 * scanning the tokens of each tag, see {@link #ternaries}.
 */
final class TwigBlocks {

    private static final Pattern SET_NAMES = Pattern.compile("^\\{%-?~?\\s*set\\s+(\\w+(?:\\s*,\\s*\\w+)*)");
    private static final Pattern WORD = Pattern.compile("[A-Za-z_]\\w*");

    /**
     * Branch tags of tags unknown to the Twig plugin, by name: Drupal's {@code {% trans %} ... {% plural n %} ...
     * {% endtrans %}}. Twig itself can't tell a branch tag from a single tag inside a block without the PHP class that
     * parses the tag (its token parser), so these are listed here.
     */
    private static final Set<String> MIDDLE_TAGS = Set.of("plural");

    /** Opening tags that always have an end tag ({@code {% block %}} only without a value, see {@link #needsEnd}). */
    private static final Set<IElementType> NEEDS_END = Set.of(TwigElementTypes.IF_TAG, TwigElementTypes.FOR_TAG,
            TwigElementTypes.MACRO_TAG, TwigElementTypes.EMBED_TAG, TwigElementTypes.FILTER_TAG,
            TwigElementTypes.AUTOESCAPE_TAG, TwigElementTypes.SPACELESS_TAG, TwigElementTypes.SANDBOX_TAG,
            TwigElementTypes.WITH_TAG, TwigElementTypes.VERBATIM_TAG, TwigElementTypes.RAW_TAG,
            TwigElementTypes.BLOCK_TAG);
    /** The same for tags the Twig plugin doesn't know by name (Twig core, Drupal / Symfony {@code trans}). */
    private static final Set<String> NEEDS_END_NAMES = Set.of("apply", "cache", "guard", "trans");

    private TwigBlocks() {
    }

    static ArcsStructure collect(PsiFile root) {
        List<ArcsBlock> blocks = new ArrayList<>();
        List<ArcsAssignment> assignments = new ArrayList<>();
        List<TextRange> comments = new ArrayList<>();
        List<List<TextRange>> matchOnly = new ArrayList<>();
        walk(root, blocks, assignments, comments, matchOnly);
        List<ArcsTernary> ternaries = List.of();
        try {
            ternaries = ternaries(root);
        } catch (RuntimeException ex) {
            if (ex instanceof ProcessCanceledException pce) {
                throw pce;
            }
            // Unexpected PSI shape: no greying of ternaries rather than nothing for the file.
        }
        return new ArcsStructure(blocks, assignments, comments, ternaries, matchOnly);
    }

    /** Opening and closing brackets in a Twig expression: ( ), [ ], { }. */
    private static final Set<IElementType> OPENING = Set.of(TwigTokenTypes.LBRACE, TwigTokenTypes.LBRACE_SQ,
            TwigTokenTypes.LBRACE_CURL);
    private static final Set<IElementType> CLOSING = Set.of(TwigTokenTypes.RBRACE, TwigTokenTypes.RBRACE_SQ,
            TwigTokenTypes.RBRACE_CURL);
    /** Keywords that end an expression in a tag: {@code with} / {@code only} (include, embed), {@code as} (import), {@code if} (for). */
    private static final Set<IElementType> EXPRESSION_END = Set.of(TwigTokenTypes.COMMA, TwigTokenTypes.WITH_KEYWORD,
            TwigTokenTypes.ONLY_KEYWORD, TwigTokenTypes.AS_KEYWORD, TwigTokenTypes.IF_KEYWORD);

    /**
     * The ternaries {@code a ? b : c} in the {@code {{ }}} and {@code {% %}} tags. The Twig PSI has no element for
     * them (an expression is a flat list of tokens, with a few elements such as literals and function calls), so this
     * scans the tokens of each tag. A {@code ?} is a ternary if it is not next to another {@code ?} (null coalescing),
     * not followed by {@code :} (the short ternary {@code a ?: b}) or {@code .}, and if its {@code :} comes before the
     * end of the expression ({@code a ? b} without else, which Twig allows, has nothing to grey out). An expression
     * part ends at a comma or one of {@link #EXPRESSION_END} outside brackets, at a closing bracket of an outer level,
     * at the end of the tag, and at a {@code :} of the same level that belongs to no inner ternary. Chains nest to the
     * right: in {@code a ? b : c ? d : e}, the else branch is {@code c ? d : e}.
     */
    private static List<ArcsTernary> ternaries(PsiElement root) {
        List<ArcsTernary> out = new ArrayList<>();
        List<ASTNode> tokens = new ArrayList<>();
        boolean inside = false;
        for (ASTNode leaf = TreeUtil.findFirstLeaf(root.getNode()); leaf != null; leaf = TreeUtil.nextLeaf(leaf)) {
            IElementType type = leaf.getElementType();
            if (type == TwigTokenTypes.PRINT_BLOCK_START || type == TwigTokenTypes.STATEMENT_BLOCK_START) {
                inside = true;
                tokens.clear();
            } else if (type == TwigTokenTypes.PRINT_BLOCK_END || type == TwigTokenTypes.STATEMENT_BLOCK_END) {
                if (inside) {
                    ternariesInTag(tokens, out);
                }
                inside = false;
            } else if (inside && type != TwigTokenTypes.WHITE_SPACE && !leaf.getText().isBlank()) {
                tokens.add(leaf);
            }
        }
        if (inside) {
            ternariesInTag(tokens, out); // a tag without its end, while typing
        }
        return out;
    }

    private static void ternariesInTag(List<ASTNode> t, List<ArcsTernary> out) {
        for (int i = 0; i < t.size(); i++) {
            if (!ternaryQuestion(t, i)) {
                continue;
            }
            int colon = expressionEnd(t, i + 1);
            if (colon == i + 1 || colon >= t.size() || t.get(colon).getElementType() != TwigTokenTypes.COLON) {
                continue;
            }
            int end = expressionEnd(t, colon + 1);
            if (end == colon + 1) {
                continue;
            }
            out.add(new ArcsTernary(
                    new TextRange(t.get(i + 1).getStartOffset(), t.get(colon - 1).getTextRange().getEndOffset()),
                    new TextRange(t.get(colon + 1).getStartOffset(), t.get(end - 1).getTextRange().getEndOffset())));
        }
    }

    /** Whether token {@code i} is the {@code ?} of a ternary (see {@link #ternaries}). */
    private static boolean ternaryQuestion(List<ASTNode> t, int i) {
        if (t.get(i).getElementType() != TwigTokenTypes.QUESTION || i + 1 >= t.size()) {
            return false;
        }
        IElementType next = t.get(i + 1).getElementType();
        return (i == 0 || t.get(i - 1).getElementType() != TwigTokenTypes.QUESTION)
                && next != TwigTokenTypes.QUESTION && next != TwigTokenTypes.COLON && next != TwigTokenTypes.DOT;
    }

    /** The index after the last token of the expression part that starts at {@code i} (see {@link #ternaries}). */
    private static int expressionEnd(List<ASTNode> t, int i) {
        int depth = 0;
        int pending = 0; // inner ternaries waiting for their ":"
        for (; i < t.size(); i++) {
            IElementType type = t.get(i).getElementType();
            if (OPENING.contains(type)) {
                depth++;
            } else if (CLOSING.contains(type)) {
                if (--depth < 0) {
                    return i;
                }
            } else if (depth > 0) {
                continue;
            } else if (EXPRESSION_END.contains(type)) {
                return i;
            } else if (ternaryQuestion(t, i)) {
                pending++;
            } else if (type == TwigTokenTypes.COLON) {
                if (pending == 0) {
                    return i;
                }
                pending--;
            }
        }
        return i;
    }

    private static void walk(PsiElement parent, List<ArcsBlock> blocks, List<ArcsAssignment> assignments,
                             List<TextRange> comments, List<List<TextRange>> matchOnly) {
        for (PsiElement c = parent.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (c.getFirstChild() == null) {
                continue; // leaf
            }
            IElementType type = c.getNode().getElementType();
            if (type == TwigElementTypes.COMMENT_BLOCK) {
                comments.add(c.getTextRange());
            } else if (type == TwigElementTypes.SET_TAG) {
                Matcher m = SET_NAMES.matcher(c.getText());
                if (m.find()) {
                    for (String name : m.group(1).split("\\s*,\\s*")) {
                        assignments.add(new ArcsAssignment(c.getTextRange().getStartOffset(), name));
                    }
                }
            }
            try {
                ArcsBlock block = type == TwigElementTypes.TWIG_STATEMENT ? genericBlock(c) : toBlock(c);
                if (block != null) {
                    add(c, block, blocks, matchOnly);
                }
            } catch (RuntimeException ex) {
                if (ex instanceof ProcessCanceledException pce) {
                    throw pce;
                }
                // Unexpected PSI shape: no arc for this construct rather than none for the file.
            }
            walk(c, blocks, assignments, comments, matchOnly);
        }
        try {
            looseTags(parent, blocks, matchOnly);
        } catch (RuntimeException ex) {
            if (ex instanceof ProcessCanceledException pce) {
                throw pce;
            }
        }
    }

    /** A loose opening tag (no end tag) with its loose else / elseif tags. */
    private record Loose(PsiElement opener, List<TextRange> tags, List<PsiElement> elements) {
    }

    /**
     * Blocks with a missing start or end tag among the direct children of {@code parent}, see the class comment.
     * The parent's own tags (else / elseif statements, end tag, middle tags) split its children into segments; loose
     * tags only pair within a segment.
     */
    private static void looseTags(PsiElement parent, List<ArcsBlock> out, List<List<TextRange>> matchOnly) {
        ArcsBlock own = parent instanceof PsiFile ? null
                : parent.getNode().getElementType() == TwigElementTypes.TWIG_STATEMENT ? genericBlock(parent)
                : toBlock(parent);
        Set<TextRange> ownTags = own == null ? Set.of() : Set.copyOf(own.tags());
        PsiElement first = parent.getFirstChild();
        List<Loose> stack = new ArrayList<>();
        int segmentStart = -1; // first content in the current segment
        int contentEnd = -1;   // end of the last content so far
        for (PsiElement c = first; ; c = c.getNextSibling()) {
            boolean boundary = c == null || isBranchStatement(c) || ownTags.contains(c.getTextRange())
                    || (c == first && isBranchStatement(parent)); // the else / elseif tag starting the branch
            if (boundary) {
                for (Loose l : stack) {
                    closeLoose(l, contentEnd, out);
                }
                stack.clear();
                segmentStart = -1;
                contentEnd = -1;
                if (c == null) {
                    return;
                }
                continue;
            }
            if (c.getText().isBlank()) {
                continue;
            }
            if (segmentStart < 0) {
                segmentStart = c.getTextRange().getStartOffset();
            }
            contentEnd = c.getTextRange().getEndOffset();
            if (!isTag(c)) {
                continue;
            }
            IElementType type = c.getNode().getElementType();
            String name = tagName(c);
            if (needsEnd(c, type, name)) {
                List<TextRange> tags = new ArrayList<>(List.of(c.getTextRange()));
                List<PsiElement> elements = new ArrayList<>(List.of(c));
                stack.add(new Loose(c, tags, elements));
                segmentStart = -1;
            } else if (name != null && name.startsWith("end") && closesLoose(stack, name.substring(3))) {
                // the parser gave up on the statement (e.g. a stray end tag inside it): pair them here; loose
                // openers inside it stay open up to the content before this end tag
                int before = contentBefore(c);
                while (true) {
                    Loose l = stack.remove(stack.size() - 1);
                    if (name.substring(3).equals(tagName(l.opener()))) {
                        l.tags().add(c.getTextRange());
                        l.elements().add(c);
                        ArcsBlock b = block(kind(l.opener()), new TextRange(l.opener().getTextRange().getStartOffset(),
                                c.getTextRange().getEndOffset()), l.tags(), l.elements(), List.copyOf(l.tags()));
                        add(c, b, out, matchOnly);
                        break;
                    }
                    closeLoose(l, before, out);
                }
                segmentStart = -1;
            } else if ((type == TwigElementTypes.ELSE_TAG || type == TwigElementTypes.ELSEIF_TAG) && !stack.isEmpty()) {
                Loose top = stack.get(stack.size() - 1);
                IElementType openerType = top.opener().getNode().getElementType();
                if (openerType == TwigElementTypes.IF_TAG
                        || (openerType == TwigElementTypes.FOR_TAG && type == TwigElementTypes.ELSE_TAG)) {
                    top.tags().add(c.getTextRange());
                    top.elements().add(c);
                }
            } else if (name != null && name.matches("end\\w+")) {
                // stray end tag: from the first content of the segment
                int start = segmentStart;
                if (start < c.getTextRange().getStartOffset()) {
                    List<TextRange> tags = List.of(new TextRange(start, start), c.getTextRange());
                    ArcsBlock b = block(Kind.OTHER, new TextRange(start, c.getTextRange().getEndOffset()), tags,
                            java.util.Arrays.asList(null, c), List.of(c.getTextRange())).withOpen(true, false);
                    if (!singleLine(c, b)) {
                        out.add(b);
                    }
                }
                segmentStart = -1;
            }
        }
    }

    /** Whether one of the loose openers is {@code {% name %}}. */
    private static boolean closesLoose(List<Loose> stack, String name) {
        for (Loose l : stack) {
            if (name.equals(tagName(l.opener()))) {
                return true;
            }
        }
        return false;
    }

    /** End of the last non-blank sibling before {@code e}, or the start of {@code e}. */
    private static int contentBefore(PsiElement e) {
        for (PsiElement p = e.getPrevSibling(); p != null; p = p.getPrevSibling()) {
            if (!p.getText().isBlank()) {
                return p.getTextRange().getEndOffset();
            }
        }
        return e.getTextRange().getStartOffset();
    }

    private static Kind kind(PsiElement opener) {
        IElementType type = opener.getNode().getElementType();
        return type == TwigElementTypes.IF_TAG ? Kind.CONDITIONAL
                : type == TwigElementTypes.FOR_TAG ? Kind.LOOP
                : type == TwigElementTypes.MACRO_TAG ? Kind.SCOPE
                : Kind.OTHER;
    }

    private static void closeLoose(Loose l, int contentEnd, List<ArcsBlock> out) {
        int start = l.opener().getTextRange().getStartOffset();
        int end = Math.max(contentEnd, l.tags().get(l.tags().size() - 1).getEndOffset());
        List<TextRange> highlights = List.copyOf(l.tags());
        List<TextRange> tags = new ArrayList<>(l.tags());
        tags.add(new TextRange(end, end));
        List<PsiElement> elements = new ArrayList<>(l.elements());
        elements.add(null);
        ArcsBlock b = block(kind(l.opener()), new TextRange(start, end), tags, elements, highlights).withOpen(false, true);
        if (!singleLine(l.opener(), b)) {
            out.add(b);
        }
    }

    /** Whether a loose opening tag lacks its end tag (instead of being a single tag like {@code {% block a 'x' %}}). */
    private static boolean needsEnd(PsiElement tag, IElementType type, @Nullable String name) {
        if (type == TwigElementTypes.BLOCK_TAG) {
            // {% block name %} needs an end tag, the short form {% block name value %} doesn't
            int words = 0;
            for (ASTNode n = tag.getNode().getFirstChildNode(); n != null; n = n.getTreeNext()) {
                IElementType t = n.getElementType();
                if (t != TwigTokenTypes.STATEMENT_BLOCK_START && t != TwigTokenTypes.STATEMENT_BLOCK_END
                        && t != TwigTokenTypes.TAG_NAME && !n.getText().isBlank()) {
                    words++;
                }
            }
            return words <= 1;
        }
        return NEEDS_END.contains(type) || (type == TwigElementTypes.TAG && NEEDS_END_NAMES.contains(name));
    }

    /** A tag is a composite element starting with the "{%" token. */
    private static boolean isTag(@NotNull PsiElement e) {
        ASTNode node = e.getNode();
        if (node == null) {
            return false;
        }
        ASTNode first = node.getFirstChildNode();
        return first != null && first.getElementType() == TwigTokenTypes.STATEMENT_BLOCK_START;
    }

    /** ELSE_STATEMENT / ELSEIF_STATEMENT: an else/elseif tag plus the content of that branch. */
    private static boolean isBranchStatement(@NotNull PsiElement e) {
        IElementType type = e.getNode() == null ? null : e.getNode().getElementType();
        return type == TwigElementTypes.ELSE_STATEMENT || type == TwigElementTypes.ELSEIF_STATEMENT;
    }

    /** Structural end tag, e.g. {% endif %}. Content tags like {% include %} are not. */
    private static boolean isEndTag(@NotNull PsiElement e) {
        return isTag(e)
                && e.getNode().getElementType() instanceof TwigTag tag
                && tag.isStructural()
                && tag.getTagName().startsWith("end");
    }

    private static @Nullable ArcsBlock toBlock(@NotNull PsiElement e) {
        if (e instanceof PsiFile || isTag(e) || isBranchStatement(e)) {
            return null;
        }
        PsiElement opener = e.getFirstChild();
        if (opener == null || !isTag(opener)) {
            return null;
        }
        List<TextRange> tags = new ArrayList<>();
        List<PsiElement> tagElements = new ArrayList<>();
        tags.add(opener.getTextRange());
        tagElements.add(opener);
        collectBlockTags(opener.getNextSibling(), tags, tagElements);
        if (tags.size() < 2 || !isEndTag(tagElements.get(tagElements.size() - 1))) {
            return null; // no end tag (incomplete code)
        }
        return block(e, tags, tagElements);
    }

    private static ArcsBlock block(PsiElement e, List<TextRange> tags, List<PsiElement> tagElements) {
        IElementType type = e.getNode().getElementType();
        Kind kind = type == TwigElementTypes.IF_STATEMENT ? Kind.CONDITIONAL
                : type == TwigElementTypes.FOR_STATEMENT ? Kind.LOOP
                : type == TwigElementTypes.MACRO_STATEMENT ? Kind.SCOPE
                : Kind.OTHER;
        TextRange range = e.getTextRange();
        for (TextRange t : tags) {
            range = range.union(t);
        }
        return block(kind, range, tags, tagElements, List.copyOf(tags));
    }

    /** A {@code TWIG_STATEMENT}: {@code {% x %}} ... {@code {% endx %}} of a tag the Twig plugin doesn't know by name. */
    private static @Nullable ArcsBlock genericBlock(@NotNull PsiElement e) {
        PsiElement opener = e.getFirstChild();
        String name = opener == null || !isTag(opener) ? null : tagName(opener);
        if (name == null) {
            return null;
        }
        List<TextRange> tags = new ArrayList<>();
        List<PsiElement> tagElements = new ArrayList<>();
        tags.add(opener.getTextRange());
        tagElements.add(opener);
        boolean ended = false;
        for (PsiElement c = opener.getNextSibling(); c != null; c = c.getNextSibling()) {
            if (!isTag(c)) {
                continue;
            }
            IElementType type = c.getNode().getElementType();
            String n = tagName(c);
            if (("end" + name).equals(n)) {
                tags.add(c.getTextRange());
                tagElements.add(c);
                ended = true;
                break;
            }
            if (type == TwigElementTypes.ELSE_TAG || type == TwigElementTypes.ELSEIF_TAG || MIDDLE_TAGS.contains(n)) {
                tags.add(c.getTextRange());
                tagElements.add(c);
            }
        }
        return ended ? block(e, tags, tagElements) : null;
    }

    private static @Nullable String tagName(@NotNull PsiElement tag) {
        for (ASTNode n = tag.getNode().getFirstChildNode(); n != null; n = n.getTreeNext()) {
            if (n.getElementType() == TwigTokenTypes.TAG_NAME) {
                return n.getText();
            }
        }
        return null;
    }

    /**
     * Adds the block, or only its tags for the matching highlight if it is on one line (see the class comment). A block
     * with a missing tag on one line adds nothing: it has at most one tag to match.
     */
    private static void add(PsiElement e, ArcsBlock block, List<ArcsBlock> blocks, List<List<TextRange>> matchOnly) {
        if (!singleLine(e, block)) {
            blocks.add(block);
        } else if (!block.openStart() && !block.openEnd() && block.highlights().size() >= 2) {
            matchOnly.add(block.highlights());
        }
    }

    /** Whether the first and the last tag start on the same line. */
    private static boolean singleLine(PsiElement e, ArcsBlock block) {
        CharSequence text = e.getContainingFile().getViewProvider().getContents();
        int from = block.anchors()[0];
        int to = block.anchors()[block.anchors().length - 1];
        for (int i = from; i < to && i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                return false;
            }
        }
        return true;
    }

    /** {@code tagElements}: per tag its element, null for a placeholder of a missing tag. */
    private static ArcsBlock block(Kind kind, TextRange range, List<TextRange> tags, List<PsiElement> tagElements,
                                   List<TextRange> highlights) {
        // Not conditional (thin line): a for's body (not its else), and other blocks (block, embed, ...) with a
        // single branch; not with a missing start tag (unknown what it closes), not with else / plural (alternatives)
        boolean[] nonConditional = null;
        if (tagElements.get(0) != null && (kind == Kind.LOOP || (kind == Kind.OTHER && tags.size() == 2))) {
            nonConditional = new boolean[tags.size() - 1];
            nonConditional[0] = true;
        }
        List<ArcsCondition> conditions = null;
        if (kind == Kind.CONDITIONAL) {
            conditions = new ArrayList<>();
            for (int i = 0; i < tags.size() - 1; i++) {
                PsiElement tag = tagElements.get(i);
                ArcsCondition c = condition(tag);
                if (c == null && tag.getNode().getElementType() != TwigElementTypes.ELSE_TAG) {
                    conditions = null; // if / elseif without a condition (broken code)
                    kind = Kind.OTHER;
                    break;
                }
                conditions.add(c);
            }
        }
        int[] anchors = tags.stream().mapToInt(TextRange::getStartOffset).toArray();
        return new ArcsBlock(range, kind, tags, anchors, null, null, null, conditions, highlights)
                .withNonConditional(nonConditional);
    }

    /**
     * Adds the else/elseif tags and the end tag found among {@code first} and its next siblings, in document order.
     * Branch statements can be nested: the Twig parser ends an ELSEIF_STATEMENT only at the end tag, so in
     * if/elseif/elseif/else the following elseif and else statements are children of the first ELSEIF_STATEMENT.
     */
    private static void collectBlockTags(@Nullable PsiElement first, List<TextRange> tags, List<PsiElement> elements) {
        for (PsiElement child = first; child != null; child = child.getNextSibling()) {
            if (isBranchStatement(child) && child.getFirstChild() != null && isTag(child.getFirstChild())) {
                PsiElement tag = child.getFirstChild();
                tags.add(tag.getTextRange());
                elements.add(tag);
                collectBlockTags(tag.getNextSibling(), tags, elements);
            } else if (isEndTag(child)) {
                tags.add(child.getTextRange());
                elements.add(child);
            }
        }
    }

    /** Condition of an if/elseif tag: the text between the tag name and "%}", normalized; null for other tags. */
    static @Nullable ArcsCondition condition(@NotNull PsiElement tag) {
        IElementType type = tag.getNode().getElementType();
        if (type != TwigElementTypes.IF_TAG && type != TwigElementTypes.ELSEIF_TAG) {
            return null;
        }
        int start = -1;
        int end = -1;
        boolean afterName = false;
        for (ASTNode n = tag.getNode().getFirstChildNode(); n != null; n = n.getTreeNext()) {
            IElementType t = n.getElementType();
            if (t == TwigTokenTypes.TAG_NAME) {
                afterName = true;
            } else if (t == TwigTokenTypes.STATEMENT_BLOCK_END) {
                break;
            } else if (afterName && !n.getText().isBlank()) {
                if (start < 0) {
                    start = n.getStartOffset();
                }
                end = n.getStartOffset() + n.getTextLength();
            }
        }
        if (start < 0) {
            return null;
        }
        TextRange range = new TextRange(start, end);
        String text = range.substring(tag.getContainingFile().getText()).trim().replaceAll("\\s+", " ");
        boolean negated = false;
        text = stripParens(text);
        while (text.startsWith("not ")) {
            String rest = text.substring(4).trim();
            String operand = rest;
            while (operand.startsWith("not ")) {
                operand = operand.substring(4).trim();
            }
            if (!isSingleOperand(operand)) {
                break; // "not a and b" is "(not a) and b": keep it as an opaque condition
            }
            negated = !negated;
            text = stripParens(rest);
        }
        Set<String> variables = new LinkedHashSet<>();
        Matcher m = WORD.matcher(text);
        while (m.find()) {
            variables.add(m.group());
        }
        return new ArcsCondition(text, negated, range, variables);
    }

    /** Removes parentheses that wrap the whole text: "(a and b)" -> "a and b". */
    private static String stripParens(String s) {
        while (s.startsWith("(") && s.endsWith(")") && closingParen(s) == s.length() - 1) {
            s = s.substring(1, s.length() - 1).trim();
        }
        return s;
    }

    /** Index of the parenthesis that closes the one at index 0, or -1. */
    private static int closingParen(String s) {
        int depth = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                return i;
            }
        }
        return -1;
    }

    /** No space outside brackets and quotes, e.g. "user.roles[0]" or "is_granted('ROLE_ADMIN')". */
    private static boolean isSingleOperand(String s) {
        int depth = 0;
        char quote = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
            } else if (c == '\'' || c == '"') {
                quote = c;
            } else if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            } else if (c == ' ' && depth == 0) {
                return false;
            }
        }
        return true;
    }
}
