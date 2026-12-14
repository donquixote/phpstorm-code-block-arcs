package io.github.donquixote.codeblockarcs.php;

import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiRecursiveElementWalkingVisitor;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.tree.TokenSet;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtilCore;
import com.jetbrains.php.lang.lexer.PhpTokenTypes;
import com.jetbrains.php.lang.psi.elements.AssignmentExpression;
import com.jetbrains.php.lang.psi.elements.Catch;
import com.jetbrains.php.lang.psi.elements.DoWhile;
import com.jetbrains.php.lang.psi.elements.Else;
import com.jetbrains.php.lang.psi.elements.ElseIf;
import com.jetbrains.php.lang.psi.elements.Finally;
import com.jetbrains.php.lang.psi.elements.For;
import com.jetbrains.php.lang.psi.elements.ForeachStatement;
import com.jetbrains.php.lang.psi.elements.Function;
import com.jetbrains.php.lang.psi.elements.GroupStatement;
import com.jetbrains.php.lang.psi.elements.If;
import com.jetbrains.php.lang.psi.elements.MultiassignmentExpression;
import com.jetbrains.php.lang.psi.elements.ParenthesizedExpression;
import com.jetbrains.php.lang.psi.elements.PhpBreak;
import com.jetbrains.php.lang.psi.elements.PhpAttributesList;
import com.jetbrains.php.lang.psi.elements.PhpCase;
import com.jetbrains.php.lang.psi.elements.PhpClass;
import com.jetbrains.php.lang.psi.elements.PhpMatchArm;
import com.jetbrains.php.lang.psi.elements.PhpMatchExpression;
import com.jetbrains.php.lang.psi.elements.PhpNamespace;
import com.jetbrains.php.lang.psi.elements.PhpContinue;
import com.jetbrains.php.lang.psi.elements.PhpExit;
import com.jetbrains.php.lang.psi.elements.PhpPsiElement;
import com.jetbrains.php.lang.psi.elements.PhpReturn;
import com.jetbrains.php.lang.psi.elements.PhpSwitch;
import com.jetbrains.php.lang.psi.elements.PhpYield;
import com.jetbrains.php.lang.psi.elements.PhpThrowExpression;
import com.jetbrains.php.lang.psi.elements.PhpUnset;
import com.jetbrains.php.lang.psi.elements.Try;
import com.jetbrains.php.lang.psi.elements.UnaryExpression;
import com.jetbrains.php.lang.psi.elements.Variable;
import com.jetbrains.php.lang.psi.elements.While;
import io.github.donquixote.codeblockarcs.ArcsAssignment;
import io.github.donquixote.codeblockarcs.ArcsBlock;
import io.github.donquixote.codeblockarcs.ArcsBlock.Kind;
import io.github.donquixote.codeblockarcs.ArcsCondition;
import io.github.donquixote.codeblockarcs.ArcsHeads;
import io.github.donquixote.codeblockarcs.ArcsStructure;
import io.github.donquixote.codeblockarcs.CodeBlockArcsSettings;
import com.intellij.openapi.util.text.StringUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds PHP blocks: if/elseif/else (incl. {@code else if}, flattened into one chain), try/catch/finally,
 * for/foreach/while/do-while, functions/methods/closures, classes (only with more than one class in the file, or
 * inside a braced namespace), switch and match. Both brace syntax and alternative syntax ({@code if (...): ...
 * endif;}) are supported.
 *
 * <p>switch / match give two blocks each: an outer one-branch block from the header to {@code }}, and an inner one
 * with one branch per case group / arm. A case group starts at its first {@code case} and ends at the break /
 * continue / return / throw / exit that is the case's last direct statement; a case that may fall through belongs
 * to the next group. A match arm starts at its first condition and ends at the comma after it (or at its end, a
 * virtual comma, for the last arm without one). Both blocks highlight all keywords of the switch / match.
 *
 * <p>Tags: the header of each branch, from the keyword (or the {@code }} closing the previous branch) up to and
 * including the {@code {} or {@code :} that opens the body; in templates, a surrounding {@code <?php} / {@code ?>}
 * is included. The end tag is the closing {@code }} or {@code endif;} (etc.).
 *
 * <p>Matching highlight: the keywords, braces / colons and end keywords ({@code endif}) of the block, not the
 * conditions. Conditions (for inference): the {@code if}/{@code elseif} condition with outer parentheses and
 * {@code !} negations of the whole condition removed, key = its tokens joined by spaces. Assignments: write accesses
 * of variables (also {@code $a->b = }, {@code $a[] = }, {@code ++}, {@code unset()}: the base variable counts). Not
 * detected: writes through references ({@code preg_match($p, $s, $m)}), side effects of calls in conditions.
 *
 * <p>Skipped: blocks whose branches have no braces and no colon ({@code if ($a) foo();}), single-line blocks
 * ({@code if ($a) { return; }}: brace matching is enough), a single class outside a braced namespace (an arc
 * around the whole file adds nothing), anonymous classes, namespaces, declare.
 *
 * <p>Missing tags (while typing): a construct whose last body lacks its {@code }} (or {@code endif;} etc.) gives a
 * block with a missing end ({@link ArcsBlock#openEnd()}; the parser lets it run to the end of the file, or to the
 * {@code }} of an enclosing block, which then lacks it); its placeholder is at the end of its content. Not for
 * switch / match. A stray {@code }} or {@code endif;} (a direct child of a group statement that it doesn't close)
 * gives a block with a missing start ({@link ArcsBlock#openStart()}) from the first code of that group statement,
 * or after the previous stray one.
 */
final class PhpBlocks {

    private static final TokenSet ALT_END = PhpTokenTypes.ALT_SYNTAX_END_KEYWORDS;

    /**
     * A branch: its keywords (the first one is the anchor; {@code else if} has two), the element owning its body's
     * opener, the body, and its condition ({@code if}/{@code elseif} only).
     */
    private record Part(List<PsiElement> keywords, PsiElement owner, @Nullable PsiElement body,
                        @Nullable PsiElement condition) {
        Part(PsiElement keyword, PsiElement owner, @Nullable PsiElement body) {
            this(List.of(keyword), owner, body, null);
        }

        PsiElement keyword() {
            return keywords.get(0);
        }
    }

    private PhpBlocks() {
    }

    static ArcsStructure collect(PsiFile root) {
        List<ArcsBlock> out = new ArrayList<>();
        List<ArcsAssignment> assignments = new ArrayList<>();
        List<TextRange> comments = new ArrayList<>();
        String attributes = CodeBlockArcsSettings.getInstance().getAttributes();
        long classes = PsiTreeUtil.findChildrenOfType(root, PhpClass.class).stream().filter(c -> !c.isAnonymous()).count();
        root.accept(new PsiRecursiveElementWalkingVisitor() {
            @Override
            public void visitElement(@NotNull PsiElement e) {
                List<ArcsBlock> blocks = List.of();
                if (e instanceof PsiComment) {
                    comments.add(e.getTextRange());
                }
                try {
                    if (e instanceof PhpClass c) {
                        ArcsBlock block = classes > 1 || inBracedNamespace(c) ? classBlock(c, attributes) : null;
                        blocks = block == null ? List.of() : List.of(block);
                    } else {
                        blocks = toBlocks(e, attributes);
                    }
                    ArcsBlock stray = strayBlock(e);
                    if (stray != null) {
                        blocks = List.of(stray);
                    }
                    collectAssignment(e, assignments);
                } catch (RuntimeException ex) {
                    if (ex instanceof com.intellij.openapi.progress.ProcessCanceledException pce) {
                        throw pce;
                    }
                    // Unexpected PSI shape: no arc for this construct rather than none for the file.
                }
                for (ArcsBlock block : blocks) {
                    if (!singleLine(e, block)) {
                        out.add(block);
                    }
                }
                super.visitElement(e);
            }
        });
        return new ArcsStructure(out, assignments, comments);
    }

    /**
     * Start of a declaration's tag: the first of the modifiers directly before the keyword on its line
     * ({@code public static function}, {@code final class}), else the keyword. Anything else before it on the line
     * (an attribute {@code #[Pure]}, {@code $f = }) is not part of the tag, so the caret-sensitive area does not start
     * at the line start there (user decision).
     */
    private static int declarationStart(PsiElement construct, PsiElement keyword) {
        int start = start(keyword);
        TextRange range = construct.getTextRange();
        for (PsiElement p = PsiTreeUtil.prevLeaf(keyword); p != null && range.contains(p.getTextRange()); p = PsiTreeUtil.prevLeaf(p)) {
            if (p instanceof PsiWhiteSpace || p.getTextLength() == 0) {
                if (p.textContains('\n')) {
                    break;
                }
                continue;
            }
            if (!PhpTokenTypes.tsMODIFIERS.contains(PsiUtilCore.getElementType(p)) && !"readonly".equalsIgnoreCase(p.getText())) {
                break;
            }
            start = p.getTextRange().getStartOffset();
        }
        return start;
    }

    private static boolean inBracedNamespace(PhpClass c) {
        PhpNamespace ns = PsiTreeUtil.getParentOfType(c, PhpNamespace.class);
        return ns != null && ns.isBraced();
    }

    /** A named class / interface / trait / enum: its keyword through {@code {}, then {@code }}. Kind SCOPE. */
    private static @Nullable ArcsBlock classBlock(PhpClass c, String attributes) {
        if (c.isAnonymous()) {
            return null;
        }
        PsiElement keyword = firstChild(c, TokenSet.create(PhpTokenTypes.kwCLASS, PhpTokenTypes.kwINTERFACE,
                PhpTokenTypes.kwTRAIT, PhpTokenTypes.kwENUM));
        PsiElement open = firstChild(c, TokenSet.create(PhpTokenTypes.chLBRACE));
        PsiElement close = lastChild(c, PhpTokenTypes.chRBRACE);
        if (keyword == null || open == null || close == open) {
            return null;
        }
        return declarationBlock(c, keyword, open, close, attributes).asClass();
    }

    /**
     * A function / class declaration: from its modifiers (see {@link #declarationStart}) through {@code {}, then
     * {@code }}; kind SCOPE. Attributes on the lines above (setting): {@code separate} (default) gives them an own
     * first branch from the first to the last of them, joined to the declaration like {@code }} / {@code else}
     * (both parts always active together); {@code include} starts the declaration's tag at the first attribute;
     * {@code exclude} leaves them out. An attribute on the declaration's own line is not part of it in either case.
     */
    private static ArcsBlock declarationBlock(PsiElement construct, PsiElement keyword, PsiElement open,
                                              @Nullable PsiElement close, String mode) {
        if (close == null) {
            // missing }: placeholder end tag at the end of the content
            int end = contentEnd(construct);
            ArcsBlock b = declarationBlock(construct, keyword, open, new TextRange(end, end), List.of(keyword.getTextRange(),
                    open.getTextRange()), mode);
            return b.withOpen(false, true);
        }
        return declarationBlock(construct, keyword, open, close.getTextRange(), List.of(keyword.getTextRange(),
                open.getTextRange(), close.getTextRange()), mode);
    }

    private static ArcsBlock declarationBlock(PsiElement construct, PsiElement keyword, PsiElement open, TextRange close,
                                              List<TextRange> highlights, String mode) {
        CharSequence text = construct.getContainingFile().getViewProvider().getContents();
        int kw = keyword.getTextRange().getStartOffset();
        int kwLine = StringUtil.offsetToLineNumber(text, kw);
        List<PhpAttributesList> above = new ArrayList<>();
        for (PhpAttributesList a : PsiTreeUtil.findChildrenOfType(construct, PhpAttributesList.class)) {
            if (a.getTextRange().getEndOffset() <= kw && StringUtil.offsetToLineNumber(text, a.getTextRange().getStartOffset()) < kwLine) {
                above.add(a); // attributes of this declaration on earlier lines (not of parameters / nested ones)
            }
        }
        above.sort(Comparator.comparingInt(a -> a.getTextRange().getStartOffset()));
        int closeStart = close.getStartOffset();
        if (above.isEmpty() || CodeBlockArcsSettings.ATTRIBUTES_EXCLUDE.equals(mode)) {
            List<TextRange> tags = List.of(new TextRange(declarationStart(construct, keyword), end(open)), close);
            return new ArcsBlock(union(construct.getTextRange(), tags), Kind.SCOPE, tags, new int[]{kw, closeStart},
                    null, null, null, null, highlights);
        }
        TextRange first = above.get(0).getTextRange();
        TextRange last = above.get(above.size() - 1).getTextRange();
        if (CodeBlockArcsSettings.ATTRIBUTES_INCLUDE.equals(mode)) {
            List<TextRange> tags = List.of(new TextRange(first.getStartOffset(), end(open)), close);
            return new ArcsBlock(union(construct.getTextRange(), tags), Kind.SCOPE, tags,
                    new int[]{first.getStartOffset(), closeStart}, null, null, null, null, highlights);
        }
        List<TextRange> tags = List.of(new TextRange(first.getStartOffset(), last.getEndOffset()),
                new TextRange(last.getStartOffset(), end(open)), close);
        return new ArcsBlock(union(construct.getTextRange(), tags), Kind.SCOPE, tags,
                new int[]{first.getStartOffset(), kw, closeStart}, new boolean[]{true, false}, null,
                new boolean[]{true, true}, null, highlights,
                new int[]{first.getStartOffset(), last.getStartOffset(), closeStart}, null, false);
    }

    private static void collectAssignment(PsiElement e, List<ArcsAssignment> out) {
        if (e instanceof Variable v && v.isWriteAccess()) {
            addWrite(v, out);
        } else if (e instanceof MultiassignmentExpression m) {
            for (PsiElement target : m.getVariables()) {
                addWrite(target, out);
            }
        } else if (e instanceof AssignmentExpression a && a.getVariable() != null) {
            addWrite(a.getVariable(), out);
        } else if (e instanceof UnaryExpression u && u.getValue() != null
                && PhpTokenTypes.tsUNARY_POSTFIX_OPS.contains(PsiUtilCore.getElementType(u.getOperation()))) {
            addWrite(u.getValue(), out); // ++ / --
        } else if (e instanceof PhpUnset) {
            for (Variable v : PsiTreeUtil.findChildrenOfType(e, Variable.class)) {
                addWrite(v, out);
            }
        }
    }

    /** A write to {@code target}: the variable itself or, for {@code $a->b} / {@code $a['x']}, its base variable. */
    private static void addWrite(PsiElement target, List<ArcsAssignment> out) {
        Variable v = target instanceof Variable var ? var : PsiTreeUtil.findChildOfType(target, Variable.class);
        String name = v == null ? null : v.getName();
        if (name != null && !name.isEmpty()) {
            out.add(new ArcsAssignment(target.getTextRange().getStartOffset(), name));
        }
    }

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

    private static List<ArcsBlock> toBlocks(PsiElement e, String attributes) {
        if (e instanceof PhpSwitch s) {
            return switchBlocks(s);
        }
        if (e instanceof PhpMatchExpression m) {
            return matchBlocks(m);
        }
        ArcsBlock block = e instanceof Function ? functionBlock(e, attributes) : toBlock(e);
        return block == null ? List.of() : List.of(block);
    }

    private static @Nullable ArcsBlock functionBlock(PsiElement e, String attributes) {
        PsiElement keyword = firstChild(e, TokenSet.create(PhpTokenTypes.kwFUNCTION));
        GroupStatement body = PsiTreeUtil.getChildOfType(e, GroupStatement.class);
        if (keyword == null || body == null || !hasOpenBrace(body)) {
            return null;
        }
        ArcsBlock b = declarationBlock(e, keyword, body.getFirstChild(), hasBraces(body) ? body.getLastChild() : null, attributes);
        // a parameter list over several lines: the declaration's branch (the last one; the first is the attributes')
        return b.withHead(b.branchCount() - 1, ArcsHeads.find(e, keyword.getTextRange().getEndOffset(),
                body.getFirstChild().getTextRange().getStartOffset()))
                .withExits(exits(b, declarationStart(e, keyword), keyword, body.getFirstChild(), null,
                        exitKeywords(body, e)));
    }

    // ---------------------------------------------------------------- exit points

    /**
     * Exit points of a function or loop (see {@link ArcsBlock.Exits}): the caret areas are the declaration / loop
     * keyword from {@code start} (modifiers) up to the {@code (} of the parameters / condition (so the name counts, the
     * parameters don't), the {@code {} / {@code :}, the end tag (unless missing) and {@code extra} (do-while's
     * {@code while}).
     */
    private static ArcsBlock.Exits exits(ArcsBlock b, int start, PsiElement keyword, PsiElement opener,
                                         @Nullable PsiElement extra, List<TextRange> keywords) {
        int headEnd = keyword.getTextRange().getEndOffset();
        for (PsiElement leaf = PsiTreeUtil.nextLeaf(keyword); leaf != null && leaf.getTextRange().getStartOffset()
                < opener.getTextRange().getStartOffset(); leaf = PsiTreeUtil.nextLeaf(leaf)) {
            if (PsiUtilCore.getElementType(leaf) == PhpTokenTypes.chLPAREN) {
                headEnd = leaf.getTextRange().getStartOffset();
                break;
            }
        }
        List<TextRange> areas = new ArrayList<>();
        areas.add(new TextRange(start, Math.max(start, headEnd)));
        areas.add(opener.getTextRange());
        if (extra != null) {
            areas.add(extra.getTextRange());
        }
        if (!b.openEnd()) {
            areas.add(b.tags().get(b.tags().size() - 1));
        }
        return new ArcsBlock.Exits(areas, keywords);
    }

    private static final TokenSet EXIT_KEYWORDS = TokenSet.create(PhpTokenTypes.kwRETURN, PhpTokenTypes.kwTHROW,
            PhpTokenTypes.kwYIELD, PhpTokenTypes.kwEXIT, PhpTokenTypes.kwDIE);

    /**
     * The exit keywords in a function's body: {@code return}, {@code throw}, {@code yield} (and the {@code from} of
     * {@code yield from}), {@code exit}, {@code die}; not those of nested functions / closures / classes.
     */
    private static List<TextRange> exitKeywords(PsiElement body, PsiElement function) {
        List<TextRange> out = new ArrayList<>();
        collectLeaves(body, function, leaf -> {
            IElementType type = PsiUtilCore.getElementType(leaf);
            if (EXIT_KEYWORDS.contains(type)) {
                out.add(leaf.getTextRange());
            } else if ("from".equalsIgnoreCase(leaf.getText()) && leaf.getParent() instanceof PhpYield) {
                out.add(leaf.getTextRange());
            }
        });
        return out;
    }

    /** Keywords that leave a loop from anywhere inside it (and the function around it): not {@code yield}. */
    private static final TokenSet LOOP_LEAVING = TokenSet.create(PhpTokenTypes.kwRETURN, PhpTokenTypes.kwTHROW,
            PhpTokenTypes.kwEXIT, PhpTokenTypes.kwDIE);

    /**
     * Exits of a loop or switch ({@code loop}): the {@code break} / {@code continue} keywords that leave or continue
     * it or a loop / switch around it (which
     * leaves this one too; user, 2026-12-14): {@code break n} counts the enclosing loops and switches (a switch counts
     * for {@code continue} too, as in PHP); and every {@code return},
     * {@code throw}, {@code exit} and {@code die} in it (user, 2026-12-14), which leave it too. Not inside nested
     * functions.
     */
    private static List<TextRange> breakingExits(PsiElement loop) {
        List<TextRange> out = new ArrayList<>();
        collectLeaves(loop, loop, leaf -> {
            IElementType type = PsiUtilCore.getElementType(leaf);
            if (LOOP_LEAVING.contains(type)) {
                out.add(leaf.getTextRange());
            } else if ((type == PhpTokenTypes.kwBREAK || type == PhpTokenTypes.kwCONTINUE)
                    && leaf.getParent() instanceof com.jetbrains.php.lang.psi.elements.StatementWithArgument statement
                    && loopTarget(statement) instanceof PsiElement target && PsiTreeUtil.isAncestor(target, loop, false)) {
                out.add(leaf.getTextRange());
            }
        });
        return out;
    }

    /** The loop or switch that a {@code break n} / {@code continue n} leaves (n = 1 without a number), or null. */
    private static @Nullable PsiElement loopTarget(com.jetbrains.php.lang.psi.elements.StatementWithArgument statement) {
        int levels = 1;
        if (statement.getArgument() != null) {
            try {
                levels = Integer.parseInt(statement.getArgument().getText().trim());
            } catch (NumberFormatException ex) {
                return null; // not a literal level
            }
        }
        for (PsiElement p = statement.getParent(); p != null && !(p instanceof PsiFile); p = p.getParent()) {
            if (p instanceof Function || p instanceof PhpClass) {
                return null;
            }
            if (p instanceof ForeachStatement || p instanceof For || p instanceof While || p instanceof DoWhile
                    || p instanceof PhpSwitch) {
                if (--levels <= 0) {
                    return p;
                }
            }
        }
        return null;
    }

    /** Every leaf under {@code e}, without the contents of functions / classes nested in {@code owner}. */
    private static void collectLeaves(PsiElement e, PsiElement owner, java.util.function.Consumer<PsiElement> out) {
        for (PsiElement c = e.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (c != owner && (c instanceof Function || c instanceof PhpClass)) {
                continue;
            }
            if (c.getFirstChild() == null) {
                out.accept(c);
            } else {
                collectLeaves(c, owner, out);
            }
        }
    }

    private static @Nullable ArcsBlock toBlock(PsiElement e) {
        if (e instanceof If ifStatement) {
            if (e.getParent() instanceof Else) {
                return null; // "else if": part of the outer if's chain
            }
            return ifBlock(ifStatement);
        }
        if (e instanceof ForeachStatement || e instanceof For || e instanceof While || e instanceof DoWhile) {
            PsiElement keyword = firstChild(e, TokenSet.create(PhpTokenTypes.kwFOREACH, PhpTokenTypes.kwFOR,
                    PhpTokenTypes.kwWHILE, PhpTokenTypes.kwDO));
            ArcsBlock b = keyword == null ? null : build(e, Kind.LOOP, List.of(new Part(keyword, e, body(e))), null, null, null);
            PsiElement opener = opener(e, body(e));
            if (b == null || opener == null) {
                return b;
            }
            // do { ... } while (...);: the while keyword counts like the end tag
            PsiElement doWhile = e instanceof DoWhile ? lastChild(e, PhpTokenTypes.kwWHILE) : null;
            return b.withExits(exits(b, start(keyword), keyword, opener, doWhile, breakingExits(e)));
        }
        if (e instanceof Try t) {
            return tryBlock(t);
        }
        return null;
    }

    private static @Nullable ArcsBlock ifBlock(If ifStatement) {
        List<Part> parts = new ArrayList<>();
        If current = ifStatement;
        PsiElement elseKeyword = null; // of "else if"
        while (true) {
            PsiElement keyword = firstChild(current, TokenSet.create(PhpTokenTypes.kwIF));
            if (keyword == null) {
                return null;
            }
            List<PsiElement> keywords = elseKeyword == null ? List.of(keyword) : List.of(elseKeyword, keyword);
            parts.add(new Part(keywords, current, body(current), current.getCondition()));
            for (ElseIf elseIf : current.getElseIfBranches()) {
                PsiElement kw = firstChild(elseIf, TokenSet.create(PhpTokenTypes.kwELSEIF));
                if (kw == null) {
                    return null;
                }
                parts.add(new Part(List.of(kw), elseIf, body(elseIf), elseIf.getCondition()));
            }
            Else elseBranch = current.getElseBranch();
            if (elseBranch == null) {
                break;
            }
            PsiElement kw = firstChild(elseBranch, TokenSet.create(PhpTokenTypes.kwELSE));
            if (kw == null) {
                return null;
            }
            PsiElement elseBody = elseBranch.getStatement();
            if (elseBody instanceof If nested && !hasOpener(elseBranch, elseBody)) {
                current = nested; // "else if": continue the chain with the nested if's branches
                elseKeyword = kw;
                continue;
            }
            parts.add(new Part(kw, elseBranch, elseBody));
            break;
        }
        return build(ifStatement, Kind.CONDITIONAL, parts, null, null, null);
    }

    private static @Nullable ArcsBlock tryBlock(Try t) {
        List<Part> parts = new ArrayList<>();
        PsiElement keyword = firstChild(t, TokenSet.create(PhpTokenTypes.kwTRY));
        if (keyword == null) {
            return null;
        }
        parts.add(new Part(keyword, t, t.getStatement()));
        for (Catch c : t.getCatchClauses()) {
            PsiElement kw = firstChild(c, TokenSet.create(PhpTokenTypes.kwCATCH));
            if (kw == null) {
                return null;
            }
            parts.add(new Part(kw, c, body(c)));
        }
        Finally f = t.getFinallyBlock();
        if (f != null) {
            PsiElement kw = firstChild(f, TokenSet.create(PhpTokenTypes.kwFINALLY));
            if (kw == null) {
                return null;
            }
            parts.add(new Part(kw, f, body(f)));
        }
        // try may continue into catch (exception) and anything into finally: nothing is excluded. A catch or the
        // finally running means the try ran (shown active too); other catches stay undecided.
        boolean[] through = new boolean[parts.size()];
        Arrays.fill(through, true);
        int[] also = new int[parts.size()];
        also[0] = -1; // the rest: 0 = the try
        // The try (and the finally) ran when the caret is after the block (if the block was certainly reached).
        boolean[] always = new boolean[parts.size()];
        always[0] = true;
        always[parts.size() - 1] |= f != null;
        // The catches are alternatives: with the caret in one, the others did not run.
        boolean[] catches = new boolean[parts.size()];
        Arrays.fill(catches, 1, parts.size() - (f != null ? 1 : 0), true);
        ArcsBlock block = build(t, Kind.OTHER, parts, through, also, always);
        // try and finally are not conditional (thin line), the catches are
        return block == null ? null : block.withAlternatives(catches).withNonConditional(always);
    }

    /**
     * Switch: an outer block ({@code switch (...) {} to {@code }}) and an inner one with a branch per case group
     * (see the class comment). Group tags: the first one from the first {@code case} to its colon, later ones from
     * the previous group's terminating statement (break / return ...) to the colon of the group's first case; the
     * end tag is the last group's terminating statement (or its last statement, without one).
     */
    private static List<ArcsBlock> switchBlocks(PhpSwitch s) {
        PsiElement keyword = firstChild(s, TokenSet.create(PhpTokenTypes.kwSWITCH));
        PsiElement opener = firstChild(s, TokenSet.create(PhpTokenTypes.chLBRACE, PhpTokenTypes.opCOLON));
        if (keyword == null || opener == null) {
            return List.of();
        }
        PsiElement close = opener.getNode().getElementType() == PhpTokenTypes.chLBRACE ? lastChild(s, PhpTokenTypes.chRBRACE) : null;
        TextRange endTag = endTag(s, close);
        if (endTag == null) {
            return List.of();
        }
        List<PhpCase> cases = new ArrayList<>(Arrays.asList(s.getAllCases()));
        cases.sort(Comparator.comparingInt(PsiElement::getTextOffset));
        cases.removeIf(c -> caseKeyword(c) == null);

        List<TextRange> highlights = new ArrayList<>(List.of(keyword.getTextRange(), opener.getTextRange()));
        List<TextRange> tags = new ArrayList<>();
        List<Integer> anchors = new ArrayList<>();
        List<Integer> endAnchors = new ArrayList<>();
        List<List<TextRange>> labels = new ArrayList<>(); // per group: its case labels
        List<Integer> branchEnds = new ArrayList<>(); // per group: the end of its terminating statement
        PsiElement previousEnd = null; // terminating statement of the previous group
        boolean open = false;
        for (PhpCase c : cases) {
            PsiElement kw = caseKeyword(c);
            highlights.add(kw.getTextRange());
            if (!open) {
                int start = previousEnd == null ? start(kw) : previousEnd.getTextRange().getStartOffset();
                tags.add(new TextRange(start, caseHeaderEnd(c)));
                anchors.add(kw.getTextRange().getStartOffset());
                endAnchors.add(previousEnd == null ? kw.getTextRange().getStartOffset() : previousEnd.getTextRange().getStartOffset());
                labels.add(new ArrayList<>());
                open = true;
            }
            labels.get(labels.size() - 1).add(new TextRange(kw.getTextRange().getStartOffset(), caseHeaderEnd(c)));
            PsiElement terminator = terminator(c);
            if (terminator != null) {
                highlights.add(firstLeafRange(terminator));
                branchEnds.add(terminator.getTextRange().getEndOffset());
                previousEnd = terminator;
                open = false;
            }
        }
        highlights.add(endHighlight(s, close));

        List<ArcsBlock> out = new ArrayList<>();
        List<TextRange> outerTags = List.of(new TextRange(start(keyword), end(opener)), endTag);
        ArcsBlock outer = new ArcsBlock(union(s.getTextRange(), outerTags), Kind.OTHER, outerTags,
                new int[]{keyword.getTextRange().getStartOffset(), anchorOf(s, endTag)}, null, null, null, null, highlights)
                .asNonConditional().withCases(ArcsBlock.Cases.SWITCH)
                .withHead(0, ArcsHeads.find(s, keyword.getTextRange().getEndOffset(), opener.getTextRange().getStartOffset()));
        // exit points like a loop's (user, 2026-12-14): on the switch keyword, its { / : and its end tag
        out.add(outer.withExits(exits(outer, start(keyword), keyword, opener, null, breakingExits(s))));
        if (!tags.isEmpty()) {
            PhpCase lastCase = cases.get(cases.size() - 1);
            PsiElement lastStatement = open ? lastStatement(lastCase) : previousEnd;
            TextRange groupEnd = lastStatement != null ? lastStatement.getTextRange()
                    : new TextRange(caseHeaderEnd(lastCase), caseHeaderEnd(lastCase));
            tags.add(groupEnd);
            anchors.add(groupEnd.getStartOffset());
            endAnchors.add(groupEnd.getStartOffset());
            if (open) {
                branchEnds.add(groupEnd.getEndOffset());
            }
            TextRange range = union(tags.get(0), tags);
            out.add(new ArcsBlock(range, Kind.OTHER, tags, anchors.stream().mapToInt(Integer::intValue).toArray(),
                    null, null, null, null, highlights, endAnchors.stream().mapToInt(Integer::intValue).toArray(),
                    labels, true).withBranchEnds(branchEnds.stream().mapToInt(Integer::intValue).toArray()));
        }
        return out;
    }

    private static @Nullable PsiElement caseKeyword(PhpCase c) {
        return firstChild(c, TokenSet.create(PhpTokenTypes.kwCASE, PhpTokenTypes.kwDEFAULT));
    }

    /**
     * Match: an outer block ({@code match (...) {} to {@code }}) and an inner one with a branch per arm. Arm tags: the
     * first from the first arm's start through its {@code =>}, later ones from the comma ending the previous arm
     * through the arm's {@code =>}; the end tag is the comma after the last arm, or an empty range at its end.
     */
    private static List<ArcsBlock> matchBlocks(PhpMatchExpression m) {
        PsiElement keyword = firstChild(m, TokenSet.create(PhpTokenTypes.kwMATCH));
        PsiElement open = firstChild(m, TokenSet.create(PhpTokenTypes.chLBRACE));
        PsiElement close = lastChild(m, PhpTokenTypes.chRBRACE);
        if (keyword == null || open == null || close == null) {
            return List.of();
        }
        Set<PhpMatchArm> armSet = new LinkedHashSet<>(m.getMatchArms());
        if (m.getDefaultMatchArm() != null) {
            armSet.add(m.getDefaultMatchArm());
        }
        List<PhpMatchArm> arms = new ArrayList<>(armSet);
        arms.sort(Comparator.comparingInt(a -> a.getTextRange().getStartOffset()));

        List<TextRange> highlights = new ArrayList<>(List.of(keyword.getTextRange(), open.getTextRange()));
        List<TextRange> tags = new ArrayList<>();
        List<Integer> anchors = new ArrayList<>();
        List<Integer> endAnchors = new ArrayList<>();
        List<List<TextRange>> labels = new ArrayList<>(); // per arm: its conditions
        List<Integer> branchEnds = new ArrayList<>(); // per arm: the end of its comma (or of the arm)
        PsiElement previousComma = null;
        PhpMatchArm previousArm = null;
        for (PhpMatchArm arm : arms) {
            PsiElement arrow = firstChild(arm, TokenSet.create(PhpTokenTypes.opHASH_ARRAY));
            int armStart = arm.getTextRange().getStartOffset();
            int start = previousComma != null ? previousComma.getTextRange().getStartOffset()
                    : previousArm != null ? previousArm.getTextRange().getEndOffset() : armStart;
            tags.add(new TextRange(start, arrow != null ? arrow.getTextRange().getEndOffset() : armStart));
            anchors.add(armStart);
            endAnchors.add(previousArm == null ? armStart : Math.max(armStartOf(previousArm), start - (previousComma != null ? 0 : 1)));
            List<TextRange> conds = new ArrayList<>();
            for (PsiElement cond : arm.getConditions()) {
                conds.add(cond.getTextRange());
            }
            if (conds.isEmpty()) {
                conds.add(new TextRange(armStart, arrow != null ? arrow.getTextRange().getStartOffset() : armStart)); // default
            }
            labels.add(conds);
            if (arrow != null) {
                highlights.add(arrow.getTextRange());
            }
            previousComma = commaAfter(arm);
            branchEnds.add(previousComma != null ? previousComma.getTextRange().getEndOffset() : arm.getTextRange().getEndOffset());
            previousArm = arm;
        }
        highlights.add(close.getTextRange());

        List<ArcsBlock> out = new ArrayList<>();
        List<TextRange> outerTags = List.of(new TextRange(start(keyword), end(open)), close.getTextRange());
        out.add(new ArcsBlock(union(m.getTextRange(), outerTags), Kind.OTHER, outerTags,
                new int[]{keyword.getTextRange().getStartOffset(), close.getTextRange().getStartOffset()},
                null, null, null, null, highlights).asNonConditional().withCases(ArcsBlock.Cases.MATCH)
                .withHead(0, ArcsHeads.find(m, keyword.getTextRange().getEndOffset(), open.getTextRange().getStartOffset())));
        if (previousArm != null) {
            int lastEnd = previousArm.getTextRange().getEndOffset();
            TextRange end = previousComma != null ? previousComma.getTextRange() : new TextRange(lastEnd, lastEnd);
            tags.add(end);
            int endAnchor = previousComma != null ? end.getStartOffset() : Math.max(armStartOf(previousArm), lastEnd - 1);
            anchors.add(endAnchor);
            endAnchors.add(endAnchor);
            out.add(new ArcsBlock(union(tags.get(0), tags), Kind.OTHER, tags,
                    anchors.stream().mapToInt(Integer::intValue).toArray(), null, null, null, null, highlights,
                    endAnchors.stream().mapToInt(Integer::intValue).toArray(), labels, true)
                    .withBranchEnds(branchEnds.stream().mapToInt(Integer::intValue).toArray()));
        }
        return out;
    }

    private static int armStartOf(PhpMatchArm arm) {
        return arm.getTextRange().getStartOffset();
    }

    /** The comma directly after a match arm (skipping whitespace and comments), or null. */
    private static @Nullable PsiElement commaAfter(PhpMatchArm arm) {
        PsiElement next = nextCode(PsiTreeUtil.getDeepestLast(arm));
        return next != null && PsiUtilCore.getElementType(next) == PhpTokenTypes.opCOMMA ? next : null;
    }

    private static TextRange firstLeafRange(PsiElement e) {
        PsiElement leaf = PsiTreeUtil.getDeepestFirst(e);
        return leaf.getTextRange();
    }

    private static int caseHeaderEnd(PhpCase c) {
        PsiElement colon = firstChild(c, TokenSet.create(PhpTokenTypes.opCOLON, PhpTokenTypes.opSEMICOLON));
        if (colon == null) {
            PsiElement kw = firstChild(c, TokenSet.create(PhpTokenTypes.kwCASE, PhpTokenTypes.kwDEFAULT));
            return kw == null ? c.getTextRange().getStartOffset() : kw.getTextRange().getEndOffset();
        }
        return end(colon);
    }

    /**
     * The case's last statement if it leaves the switch (break / continue / return / throw / exit: no fall-through
     * into the next case), else null. Only direct statements of the case count, not ones inside an if.
     */
    private static @Nullable PsiElement terminator(PhpCase c) {
        PsiElement last = lastStatement(c);
        if (last == null) {
            return null;
        }
        if (last instanceof PhpBreak || last instanceof PhpContinue || last instanceof PhpReturn) {
            return last;
        }
        PsiElement first = last.getFirstChild();
        return first instanceof PhpThrowExpression || first instanceof PhpExit ? last : null;
    }

    /** The case's last direct statement, or null for an empty case. */
    private static @Nullable PsiElement lastStatement(PhpCase c) {
        PsiElement last = null;
        for (PsiElement child = c.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof GroupStatement g && !hasBraces(g)) {
                for (PsiElement s : g.getStatements()) {
                    last = s;
                }
            } else if (child instanceof PhpPsiElement && child != c.getCondition()) {
                last = child;
            }
        }
        return last;
    }

    // ---------------------------------------------------------------- generic construct

    /**
     * Tags for a chain of branches. Brace syntax: a branch's tag starts at the {@code }} of the previous branch and
     * ends at its own {@code {}; the end tag is the last {@code }}. Alternative syntax: from the keyword to the
     * {@code :}, the end tag from {@code endif} etc. to {@code ;}.
     */
    private static @Nullable ArcsBlock build(PsiElement construct, Kind kind, List<Part> parts, boolean @Nullable [] through,
                                             int @Nullable [] alsoActive, boolean @Nullable [] alwaysRuns) {
        List<TextRange> tags = new ArrayList<>();
        List<Integer> anchors = new ArrayList<>();
        List<Integer> endAnchors = new ArrayList<>(); // the } closing the previous branch, where its curve ends
        List<TextRange> highlights = new ArrayList<>();
        List<ArcsCondition> conditions = new ArrayList<>();
        // if / elseif / loops: a condition over several lines is a head (not catch: try is OTHER)
        boolean withHeads = kind == Kind.CONDITIONAL || kind == Kind.LOOP;
        List<ArcsBlock.Head> heads = new ArrayList<>();
        PsiElement previousClose = null;
        for (Part part : parts) {
            PsiElement opener = opener(part.owner(), part.body());
            if (opener == null) {
                return null;
            }
            PsiElement lastKeyword = part.keywords().get(part.keywords().size() - 1);
            heads.add(withHeads ? ArcsHeads.find(construct, lastKeyword.getTextRange().getEndOffset(),
                    opener.getTextRange().getStartOffset()) : null);
            int start = previousClose != null ? previousClose.getTextRange().getStartOffset() : start(part.keyword());
            tags.add(new TextRange(start, end(opener)));
            anchors.add(part.keyword().getTextRange().getStartOffset());
            endAnchors.add(previousClose != null ? previousClose.getTextRange().getStartOffset() : part.keyword().getTextRange().getStartOffset());
            if (previousClose != null) {
                highlights.add(previousClose.getTextRange());
            }
            for (PsiElement keyword : part.keywords()) {
                highlights.add(keyword.getTextRange());
            }
            highlights.add(opener.getTextRange());
            conditions.add(part.condition() == null ? null : condition(part.condition()));
            previousClose = part.body() instanceof GroupStatement g && hasBraces(g) ? g.getLastChild() : null;
        }
        TextRange endTag = endTag(construct, previousClose);
        boolean openEnd = false;
        if (endTag == null) {
            if (!unclosed(construct, parts.get(parts.size() - 1))) {
                return null;
            }
            int end = contentEnd(construct); // missing } / endif: placeholder at the end of the content
            endTag = new TextRange(end, end);
            openEnd = true;
            anchors.add(end);
            endAnchors.add(end);
        } else {
            anchors.add(anchorOf(construct, endTag));
            endAnchors.add(anchorOf(construct, endTag));
            highlights.add(endHighlight(construct, previousClose));
        }
        tags.add(endTag);

        if (kind == Kind.CONDITIONAL) {
            // Every branch but a final else needs a condition; otherwise (broken code) no inference for this block.
            for (int i = 0; i < parts.size(); i++) {
                boolean isElse = i == parts.size() - 1 && parts.get(i).owner() instanceof Else;
                if (conditions.get(i) == null && !isElse) {
                    kind = Kind.OTHER;
                    break;
                }
            }
        }
        return new ArcsBlock(union(construct.getTextRange(), tags), kind, tags,
                anchors.stream().mapToInt(Integer::intValue).toArray(), through, alsoActive, alwaysRuns,
                kind == Kind.CONDITIONAL ? conditions : null, highlights,
                endAnchors.stream().mapToInt(Integer::intValue).toArray(), null, false, false, openEnd, false)
                .withHeads(heads).withNonConditional(kind == Kind.LOOP ? new boolean[]{true} : null);
    }

    /**
     * Whether the last branch lacks its end: a body {@code {} without {@code }}, or alternative syntax without its end
     * keyword ({@code endif}).
     */
    private static boolean unclosed(PsiElement construct, Part last) {
        if (last.body() instanceof GroupStatement g && hasOpenBrace(g)) {
            return !hasBraces(g);
        }
        return firstChild(last.owner(), TokenSet.create(PhpTokenTypes.opCOLON)) != null && firstChild(construct, ALT_END) == null;
    }

    /** End of the last non-whitespace character of {@code e}. */
    private static int contentEnd(PsiElement e) {
        CharSequence text = e.getContainingFile().getViewProvider().getContents();
        int end = Math.min(e.getTextRange().getEndOffset(), text.length());
        while (end > e.getTextRange().getStartOffset() && Character.isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        return end;
    }

    /**
     * A stray end tag: a {@code }} or alternative syntax end keyword ({@code endif;}) directly in a group statement
     * that it doesn't close. The block reaches up to the first code of the group statement, or to the previous stray
     * end tag in it.
     */
    private static @Nullable ArcsBlock strayBlock(PsiElement e) {
        IElementType type = PsiUtilCore.getElementType(e);
        if (type != PhpTokenTypes.chRBRACE && !ALT_END.contains(type)) {
            return null;
        }
        PsiElement group = e.getParent();
        if (!(group instanceof GroupStatement g)) {
            return null;
        }
        if (type == PhpTokenTypes.chRBRACE && hasOpenBrace(g) && g.getLastChild() == e) {
            return null; // closes its group
        }
        int start = -1;
        for (PsiElement c = group.getFirstChild(); c != null && c != e; c = c.getNextSibling()) {
            IElementType t = PsiUtilCore.getElementType(c);
            if (t == PhpTokenTypes.chRBRACE || ALT_END.contains(t)) {
                start = -1; // a previous stray end tag: start after it
            } else if (start < 0 && !(c instanceof PsiWhiteSpace) && !(c instanceof com.intellij.psi.PsiErrorElement)
                    && !PhpTokenTypes.tsPHP_OPENING_TAGS.contains(t) && t != PhpTokenTypes.PHP_CLOSING_TAG
                    && t != PhpTokenTypes.opSEMICOLON && !c.getText().isBlank()
                    && !(c == group.getFirstChild() && t == PhpTokenTypes.chLBRACE)) {
                start = c.getTextRange().getStartOffset();
            }
        }
        if (start < 0) {
            return null;
        }
        int tagStart = start(e);
        TextRange tag = endTag(e);
        List<TextRange> tags = List.of(new TextRange(start, start), new TextRange(tagStart, tag.getEndOffset()));
        return new ArcsBlock(new TextRange(start, tag.getEndOffset()), Kind.OTHER, tags,
                new int[]{start, e.getTextRange().getStartOffset()}, null, null, null, null, List.of(e.getTextRange()))
                .withOpen(true, false);
    }

    /** A stray {@code }}, or an end keyword with its {@code ;} and a following {@code ?>} on the same line. */
    private static TextRange endTag(PsiElement keyword) {
        if (PsiUtilCore.getElementType(keyword) == PhpTokenTypes.chRBRACE) {
            return keyword.getTextRange();
        }
        PsiElement next = nextCode(keyword);
        if (next != null && PsiUtilCore.getElementType(next) == PhpTokenTypes.opSEMICOLON) {
            return new TextRange(keyword.getTextRange().getStartOffset(), end(next));
        }
        return new TextRange(keyword.getTextRange().getStartOffset(), end(keyword));
    }

    /** What to highlight of the end tag: the closing brace, or the alternative syntax end keyword. */
    private static TextRange endHighlight(PsiElement construct, @Nullable PsiElement close) {
        if (close != null) {
            return close.getTextRange();
        }
        PsiElement keyword = firstChild(construct, ALT_END);
        return keyword == null ? TextRange.EMPTY_RANGE : keyword.getTextRange();
    }

    // ---------------------------------------------------------------- conditions

    /**
     * Condition for inference: outer parentheses and whole-condition {@code !} removed (the PSI already encodes
     * precedence: {@code !$a && $b} is a binary expression, so it stays opaque). Key: the tokens joined by spaces.
     */
    private static @Nullable ArcsCondition condition(PsiElement condition) {
        PsiElement e = condition;
        boolean negated = false;
        while (true) {
            if (e instanceof ParenthesizedExpression p && p.getArgument() != null) {
                e = p.getArgument();
            } else if (e instanceof UnaryExpression u && u.getValue() != null
                    && PsiUtilCore.getElementType(u.getOperation()) == PhpTokenTypes.opNOT) {
                negated = !negated;
                e = u.getValue();
            } else {
                break;
            }
        }
        StringBuilder key = new StringBuilder();
        for (PsiElement leaf = PsiTreeUtil.firstChild(e); leaf != null; leaf = PsiTreeUtil.nextLeaf(leaf)) {
            if (leaf.getTextRange().getStartOffset() >= e.getTextRange().getEndOffset()) {
                break;
            }
            if (!(leaf instanceof PsiWhiteSpace) && !(leaf instanceof PsiComment) && leaf.getTextLength() > 0) {
                key.append(key.isEmpty() ? "" : " ").append(leaf.getText());
            }
        }
        if (key.isEmpty()) {
            return null;
        }
        Set<String> variables = new LinkedHashSet<>();
        for (Variable v : PsiTreeUtil.findChildrenOfType(condition, Variable.class)) {
            if (v.getName() != null) {
                variables.add(v.getName());
            }
        }
        if (condition instanceof Variable v && v.getName() != null) {
            variables.add(v.getName());
        }
        return new ArcsCondition(key.toString(), negated, condition.getTextRange(), variables);
    }

    /** End tag: the given closing brace, or the alternative syntax end keyword ({@code endif;}) of the construct. */
    private static @Nullable TextRange endTag(PsiElement construct, @Nullable PsiElement close) {
        if (close != null) {
            return close.getTextRange();
        }
        PsiElement keyword = firstChild(construct, ALT_END);
        if (keyword == null) {
            return null;
        }
        PsiElement next = nextCode(keyword);
        PsiElement last = next != null && PsiUtilCore.getElementType(next) == PhpTokenTypes.opSEMICOLON ? next : keyword;
        return new TextRange(start(keyword), end(last));
    }

    private static int anchorOf(PsiElement construct, TextRange endTag) {
        PsiElement keyword = firstChild(construct, ALT_END);
        return keyword != null && endTag.contains(keyword.getTextRange()) ? keyword.getTextRange().getStartOffset() : endTag.getStartOffset();
    }

    /** The {@code {} of a braced body, or the {@code :} of alternative syntax (a direct child of the owner). */
    private static @Nullable PsiElement opener(PsiElement owner, @Nullable PsiElement body) {
        if (body instanceof GroupStatement g && hasOpenBrace(g)) {
            return g.getFirstChild(); // also without its } (incomplete code: missing end)
        }
        return firstChild(owner, TokenSet.create(PhpTokenTypes.opCOLON));
    }

    private static boolean hasOpener(PsiElement owner, @Nullable PsiElement body) {
        return opener(owner, body) != null;
    }

    /** A body starting with {@code {} (with or without its {@code }}). */
    private static boolean hasOpenBrace(GroupStatement g) {
        return PsiUtilCore.getElementType(g.getFirstChild()) == PhpTokenTypes.chLBRACE;
    }

    /** {@code { ... }} with both braces (incomplete code has no closing one). */
    private static boolean hasBraces(GroupStatement g) {
        return PsiUtilCore.getElementType(g.getFirstChild()) == PhpTokenTypes.chLBRACE
                && PsiUtilCore.getElementType(g.getLastChild()) == PhpTokenTypes.chRBRACE;
    }

    private static @Nullable PsiElement body(PsiElement owner) {
        if (owner instanceof com.jetbrains.php.lang.psi.elements.ControlStatement c && c.getStatement() != null) {
            return c.getStatement();
        }
        if (owner instanceof Else e) {
            return e.getStatement();
        }
        return PsiTreeUtil.getChildOfType(owner, GroupStatement.class);
    }

    // ---------------------------------------------------------------- PSI helpers

    private static @Nullable PsiElement firstChild(PsiElement parent, TokenSet types) {
        for (PsiElement c = parent.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (types.contains(PsiUtilCore.getElementType(c))) {
                return c;
            }
        }
        return null;
    }

    private static @Nullable PsiElement lastChild(PsiElement parent, IElementType type) {
        for (PsiElement c = parent.getLastChild(); c != null; c = c.getPrevSibling()) {
            if (PsiUtilCore.getElementType(c) == type) {
                return c;
            }
        }
        return null;
    }

    /** Start of a tag beginning with {@code leaf}: includes a preceding {@code <?php} on the same line. */
    private static int start(PsiElement leaf) {
        PsiElement prev = PsiTreeUtil.prevLeaf(leaf);
        // (an empty error element sits between <?php and a stray endif)
        while (prev != null && (prev instanceof PsiWhiteSpace && !prev.textContains('\n') || prev.getTextLength() == 0)) {
            prev = PsiTreeUtil.prevLeaf(prev);
        }
        if (prev != null && PhpTokenTypes.tsPHP_OPENING_TAGS.contains(PsiUtilCore.getElementType(prev))) {
            return prev.getTextRange().getStartOffset();
        }
        return leaf.getTextRange().getStartOffset();
    }

    /** End of a tag ending with {@code leaf}: includes a following {@code ?>} on the same line. */
    private static int end(PsiElement leaf) {
        PsiElement next = PsiTreeUtil.nextLeaf(leaf);
        while (next instanceof PsiWhiteSpace && !next.textContains('\n')) {
            next = PsiTreeUtil.nextLeaf(next);
        }
        if (next != null && PsiUtilCore.getElementType(next) == PhpTokenTypes.PHP_CLOSING_TAG) {
            return next.getTextRange().getEndOffset();
        }
        return leaf.getTextRange().getEndOffset();
    }

    /** Next leaf that is not whitespace or a comment. */
    private static @Nullable PsiElement nextCode(PsiElement leaf) {
        PsiElement next = PsiTreeUtil.nextLeaf(leaf);
        while (next instanceof PsiWhiteSpace || next instanceof PsiComment) {
            next = PsiTreeUtil.nextLeaf(next);
        }
        return next;
    }

    private static TextRange union(TextRange range, List<TextRange> tags) {
        TextRange r = range;
        for (TextRange t : tags) {
            r = r.union(t);
        }
        return r;
    }
}
