package io.github.donquixote.codeblockarcs.javascript;

import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.psi.JSAssignmentExpression;
import com.intellij.lang.javascript.psi.JSBlockStatement;
import com.intellij.lang.javascript.psi.JSBreakStatement;
import com.intellij.lang.javascript.psi.JSCaseClause;
import com.intellij.lang.javascript.psi.JSCatchBlock;
import com.intellij.lang.javascript.psi.JSContinueStatement;
import com.intellij.lang.javascript.psi.JSDefinitionExpression;
import com.intellij.lang.javascript.psi.JSDoWhileStatement;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSExpressionStatement;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSFunctionExitPoint;
import com.intellij.lang.javascript.psi.JSLabeledStatement;
import com.intellij.lang.javascript.psi.JSYieldExpression;
import com.intellij.lang.javascript.psi.JSIfStatement;
import com.intellij.lang.javascript.psi.JSLoopStatement;
import com.intellij.lang.javascript.psi.JSParenthesizedExpression;
import com.intellij.lang.javascript.psi.JSPostfixExpression;
import com.intellij.lang.javascript.psi.JSPrefixExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSReturnStatement;
import com.intellij.lang.javascript.psi.JSStatement;
import com.intellij.lang.javascript.psi.JSSwitchStatement;
import com.intellij.lang.javascript.psi.JSThisExpression;
import com.intellij.lang.javascript.psi.JSThrowExpression;
import com.intellij.lang.javascript.psi.JSThrowStatement;
import com.intellij.lang.javascript.psi.JSTryStatement;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecma6.ES6Decorator;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.openapi.progress.ProcessCanceledException;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiErrorElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiRecursiveElementWalkingVisitor;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtilCore;
import io.github.donquixote.codeblockarcs.ArcsAssignment;
import io.github.donquixote.codeblockarcs.ArcsBlock;
import io.github.donquixote.codeblockarcs.ArcsBlock.Kind;
import io.github.donquixote.codeblockarcs.ArcsCondition;
import io.github.donquixote.codeblockarcs.ArcsHeads;
import io.github.donquixote.codeblockarcs.ArcsStructure;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds JavaScript / TypeScript blocks (also JSX / TSX): if / else if / else (one chain), try / catch / finally,
 * for / for-in / for-of / while / do-while, functions with a {@code { }} body (declarations, methods, function
 * expressions, arrow functions; not {@code x => x * 2}), classes (class / interface / enum declarations and class
 * expressions, only with more than one in the file: same rule as PHP), and switch (an outer block from the header to
 * {@code }} and an inner one per case group, like PHP).
 *
 * <p>Tags: as in PHP's brace syntax, from the {@code }} closing the previous branch (or the keyword) through the
 * {@code {}; end tag = the last {@code }}. Declarations start at their first modifier ({@code export async function},
 * {@code static m()}, {@code private m()}); decorators ({@code @Input()}) and anything before the function on its
 * line ({@code const f = }, {@code xs.map(}) are not part of the tag. An arrow function's tag starts at its
 * parameters.
 *
 * <p>Conditions: the {@code if} condition with outer parentheses and whole-condition {@code !} removed; key = tokens
 * joined by spaces; variables = the unqualified names read in it, and {@code this}. Assignments: {@code =} and
 * compound assignments, {@code ++} / {@code --}, variable declarations with an initializer; recorded as the base name
 * ({@code a.b = 1} → {@code a}, {@code this.x = 1} → {@code this}).
 *
 * <p>Skipped: unbraced bodies ({@code if (a) f();}), single-line blocks, a single class in the file, namespaces /
 * modules, object literals. Missing tags (while typing): a body {@code {} without {@code }} gives an open end at the
 * end of its content; a stray {@code }} gives an open start from the first code of the enclosing block or file (or
 * after the previous stray one).
 */
final class JsBlocks {

    /** A branch: its keywords (the first one is the anchor; {@code else if} has two) and its braced body. */
    private record Part(List<PsiElement> keywords, JSBlockStatement body, @Nullable JSExpression condition) {
        PsiElement keyword() {
            return keywords.get(0);
        }
    }

    private JsBlocks() {
    }

    static ArcsStructure collect(PsiFile root) {
        List<ArcsBlock> out = new ArrayList<>();
        List<ArcsAssignment> assignments = new ArrayList<>();
        List<TextRange> comments = new ArrayList<>();
        long classes = PsiTreeUtil.findChildrenOfType(root, JSClass.class).stream().filter(c -> braces(c) != null).count();
        CharSequence text = root.getViewProvider().getContents();
        root.accept(new PsiRecursiveElementWalkingVisitor() {
            @Override
            public void visitElement(@NotNull PsiElement e) {
                if (e instanceof PsiComment) {
                    comments.add(e.getTextRange());
                }
                List<ArcsBlock> blocks = List.of();
                try {
                    blocks = toBlocks(e, classes);
                    ArcsBlock stray = strayBlock(e);
                    if (stray != null) {
                        blocks = List.of(stray);
                    }
                    collectAssignment(e, assignments);
                } catch (RuntimeException ex) {
                    if (ex instanceof ProcessCanceledException pce) {
                        throw pce;
                    }
                    // Unexpected PSI shape: no arc for this construct rather than none for the file.
                }
                for (ArcsBlock block : blocks) {
                    if (!singleLine(text, block)) {
                        out.add(block);
                    }
                }
                super.visitElement(e);
            }
        });
        return new ArcsStructure(out, assignments, comments);
    }

    private static List<ArcsBlock> toBlocks(PsiElement e, long classes) {
        ArcsBlock block = null;
        if (e instanceof JSIfStatement s) {
            if (s.getParent() instanceof JSIfStatement parent && parent.getElseBranch() == s) {
                return List.of(); // "else if": part of the outer if's chain
            }
            block = ifBlock(s);
        } else if (e instanceof JSDoWhileStatement s) {
            block = single(s, JSTokenTypes.DO_KEYWORD, s.getBody(), Kind.LOOP);
            block = block == null ? null : block.withExits(breakingExits(block, s, firstChild(s, JSTokenTypes.DO_KEYWORD),
                    firstChild(s, JSTokenTypes.WHILE_KEYWORD)));
        } else if (e instanceof JSLoopStatement s) {
            block = single(s, firstLeaf(s), s.getBody(), Kind.LOOP);
            block = block == null ? null : block.withExits(breakingExits(block, s, firstLeaf(s), null));
        } else if (e instanceof JSTryStatement t) {
            block = tryBlock(t);
        } else if (e instanceof JSSwitchStatement s) {
            return switchBlocks(s);
        } else if (e instanceof JSFunction f) {
            block = f.getBlock() == null ? null : declaration(f, f.getBlock().getFirstChild(), closeOf(f.getBlock()));
            // a parameter list over several lines (also an arrow function's: its tag starts at the "(")
            block = block == null ? null : block.withHead(0, ArcsHeads.find(f, block.tags().get(0).getStartOffset(),
                    f.getBlock().getTextRange().getStartOffset())).withExits(functionExits(block, f));
        } else if (e instanceof JSClass c && classes > 1) {
            PsiElement[] braces = braces(c);
            block = braces == null ? null : declaration(c, braces[0], braces[1]);
            block = block == null ? null : block.asClass();
        }
        return block == null ? List.of() : List.of(block);
    }

    // ---------------------------------------------------------------- exit points

    /**
     * A function's exit points (see {@link ArcsBlock.Exits}): {@code return}, {@code throw}, {@code yield} (and the
     * {@code *} of {@code yield*}), not those of nested functions / classes. Caret areas: from the tag's start (first
     * modifier, {@code function}, the name) up to the parameter list, an arrow function's {@code =>}, the braces.
     */
    private static ArcsBlock.Exits functionExits(ArcsBlock b, JSFunction f) {
        PsiElement open = f.getBlock().getFirstChild();
        int start = b.tags().get(0).getStartOffset();
        int headEnd = f.getParameterList() != null ? f.getParameterList().getTextRange().getStartOffset()
                : open.getTextRange().getStartOffset();
        List<TextRange> areas = new ArrayList<>();
        if (headEnd > start) {
            areas.add(new TextRange(start, headEnd));
        }
        PsiElement arrow = firstChild(f, JSTokenTypes.EQGT);
        if (arrow != null) {
            areas.add(arrow.getTextRange());
        }
        areas.add(open.getTextRange());
        if (!b.openEnd()) {
            areas.add(b.tags().get(b.tags().size() - 1));
        }
        java.util.Set<TextRange> keywords = new java.util.TreeSet<>(java.util.Comparator.comparingInt(TextRange::getStartOffset));
        collect(f.getBlock(), e -> {
            if (e instanceof JSFunctionExitPoint) {
                PsiElement keyword = firstLeaf(e);
                if (keyword != null) {
                    keywords.add(keyword.getTextRange());
                    if (e instanceof JSYieldExpression y && y.isIterable()) {
                        PsiElement star = PsiTreeUtil.nextLeaf(keyword);
                        while (star instanceof PsiWhiteSpace || star instanceof PsiComment) {
                            star = PsiTreeUtil.nextLeaf(star);
                        }
                        if (star != null && "*".equals(star.getText())) {
                            keywords.add(star.getTextRange());
                        }
                    }
                }
            }
        });
        return new ArcsBlock.Exits(areas, new ArrayList<>(keywords));
    }

    /**
     * A loop's or switch's exit points: the {@code break} / {@code continue} keywords that leave or continue it or a statement
     * around it (with a label; that leaves this loop too, user 2026-12-14), and every {@code return} / {@code throw} in it, which leave it too (user, 2026-12-14; not
     * {@code yield}). Caret areas: its keyword up to the {@code (}, the braces, do-while's {@code while}.
     */
    private static ArcsBlock.Exits breakingExits(ArcsBlock b, JSStatement loop, @Nullable PsiElement keyword,
                                             @Nullable PsiElement extra) {
        List<TextRange> areas = new ArrayList<>();
        if (keyword != null) {
            int headEnd = keyword.getTextRange().getEndOffset();
            PsiElement paren = PsiTreeUtil.nextLeaf(keyword);
            while (paren instanceof PsiWhiteSpace || paren instanceof PsiComment) {
                paren = PsiTreeUtil.nextLeaf(paren);
            }
            if (paren != null && PsiUtilCore.getElementType(paren) == JSTokenTypes.LPAR) {
                headEnd = paren.getTextRange().getStartOffset();
            }
            areas.add(new TextRange(keyword.getTextRange().getStartOffset(), headEnd));
        }
        int open = b.tags().get(0).getEndOffset();
        areas.add(new TextRange(open - 1, open)); // the {
        if (extra != null) {
            areas.add(extra.getTextRange());
        }
        if (!b.openEnd()) {
            areas.add(b.tags().get(b.tags().size() - 1));
        }
        List<TextRange> keywords = new ArrayList<>();
        collect(loop, e -> {
            if (e instanceof com.intellij.lang.javascript.psi.JSReturnStatement
                    || e instanceof com.intellij.lang.javascript.psi.JSThrowStatement) {
                PsiElement leaf = firstLeaf(e);
                if (leaf != null) {
                    keywords.add(leaf.getTextRange());
                }
                return;
            }
            JSStatement target = e instanceof JSBreakStatement br ? br.getStatementToBreak()
                    : e instanceof JSContinueStatement co ? co.getStatementToContinue() : null;
            while (target instanceof JSLabeledStatement l && l.getStatement() != null) {
                target = l.getStatement();
            }
            if (target != null && PsiTreeUtil.isAncestor(target, loop, false)) {
                PsiElement leaf = firstLeaf(e);
                if (leaf != null) {
                    keywords.add(leaf.getTextRange());
                }
            }
        });
        return new ArcsBlock.Exits(areas, keywords);
    }

    /** Every element under {@code e} (pre-order), without the contents of nested functions / classes. */
    private static void collect(PsiElement e, java.util.function.Consumer<PsiElement> out) {
        for (PsiElement c = e.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (c instanceof JSFunction || c instanceof JSClass) {
                continue;
            }
            out.accept(c);
            collect(c, out);
        }
    }

    // ---------------------------------------------------------------- constructs

    private static @Nullable ArcsBlock ifBlock(JSIfStatement statement) {
        List<Part> parts = new ArrayList<>();
        JSIfStatement current = statement;
        PsiElement elseKeyword = null; // of "else if"
        while (true) {
            PsiElement keyword = firstChild(current, JSTokenTypes.IF_KEYWORD);
            if (!(current.getThenBranch() instanceof JSBlockStatement then) || keyword == null) {
                return null;
            }
            parts.add(new Part(elseKeyword == null ? List.of(keyword) : List.of(elseKeyword, keyword), then,
                    current.getCondition()));
            JSStatement elseBranch = current.getElseBranch();
            if (elseBranch == null) {
                break;
            }
            PsiElement kw = firstChild(current, JSTokenTypes.ELSE_KEYWORD);
            if (kw == null) {
                return null;
            }
            if (elseBranch instanceof JSIfStatement nested) {
                current = nested;
                elseKeyword = kw;
                continue;
            }
            if (!(elseBranch instanceof JSBlockStatement body)) {
                return null;
            }
            parts.add(new Part(List.of(kw), body, null));
            break;
        }
        return build(statement, Kind.CONDITIONAL, parts, null, null, null);
    }

    private static @Nullable ArcsBlock single(PsiElement construct, @Nullable IElementType keywordType,
                                              @Nullable JSStatement body, Kind kind) {
        PsiElement keyword = keywordType == null ? null : firstChild(construct, keywordType);
        return single(construct, keyword, body, kind);
    }

    private static @Nullable ArcsBlock single(PsiElement construct, @Nullable PsiElement keyword,
                                              @Nullable JSStatement body, Kind kind) {
        if (keyword == null || !(body instanceof JSBlockStatement b)) {
            return null;
        }
        return build(construct, kind, List.of(new Part(List.of(keyword), b, null)), null, null, null);
    }

    private static @Nullable ArcsBlock tryBlock(JSTryStatement t) {
        List<Part> parts = new ArrayList<>();
        PsiElement keyword = firstChild(t, JSTokenTypes.TRY_KEYWORD);
        if (keyword == null || !(t.getStatement() instanceof JSBlockStatement body)) {
            return null;
        }
        parts.add(new Part(List.of(keyword), body, null));
        for (JSCatchBlock c : t.getAllCatchBlocks()) {
            PsiElement kw = firstChild(c, JSTokenTypes.CATCH_KEYWORD);
            if (kw == null || !(c.getStatement() instanceof JSBlockStatement cb)) {
                return null;
            }
            parts.add(new Part(List.of(kw), cb, null));
        }
        JSStatement f = t.getFinallyStatement();
        if (f != null) {
            PsiElement kw = firstChild(t, JSTokenTypes.FINALLY_KEYWORD);
            if (kw == null || !(f instanceof JSBlockStatement fb)) {
                return null;
            }
            parts.add(new Part(List.of(kw), fb, null));
        }
        // As in PHP: nothing excluded; a catch or the finally means the try ran; try and finally always run.
        boolean[] through = new boolean[parts.size()];
        Arrays.fill(through, true);
        int[] also = new int[parts.size()];
        also[0] = -1;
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
     * A function or class: from its first modifier (decorators excluded) through {@code {}, then {@code }}; kind
     * SCOPE. Without {@code }}: open end at the end of the content.
     */
    private static @Nullable ArcsBlock declaration(PsiElement construct, PsiElement open, @Nullable PsiElement close) {
        if (PsiUtilCore.getElementType(open) != JSTokenTypes.LBRACE) {
            return null;
        }
        int start = declarationStart(construct);
        if (start < 0 || start > open.getTextRange().getStartOffset()) {
            return null;
        }
        List<TextRange> highlights = new ArrayList<>();
        PsiElement keyword = firstChild(construct, JSTokenTypes.FUNCTION_KEYWORD, JSTokenTypes.CLASS_KEYWORD,
                JSTokenTypes.INTERFACE_KEYWORD, JSTokenTypes.ENUM_KEYWORD);
        if (keyword == null) {
            keyword = firstChild(construct, JSTokenTypes.EQGT); // arrow function
        }
        if (keyword != null) {
            highlights.add(keyword.getTextRange());
        }
        highlights.add(open.getTextRange());
        TextRange head = new TextRange(start, open.getTextRange().getEndOffset());
        if (close == null) {
            int end = contentEnd(construct);
            List<TextRange> tags = List.of(head, new TextRange(end, end));
            return new ArcsBlock(union(construct.getTextRange(), tags), Kind.SCOPE, tags, new int[]{start, end},
                    null, null, null, null, highlights).withOpen(false, true);
        }
        highlights.add(close.getTextRange());
        List<TextRange> tags = List.of(head, close.getTextRange());
        return new ArcsBlock(union(construct.getTextRange(), tags), Kind.SCOPE, tags,
                new int[]{start, close.getTextRange().getStartOffset()}, null, null, null, null, highlights);
    }

    /** First code leaf of a declaration that is not inside a decorator ({@code @Input()}), or -1. */
    private static int declarationStart(PsiElement construct) {
        int end = construct.getTextRange().getEndOffset();
        for (PsiElement leaf = PsiTreeUtil.firstChild(construct); leaf != null && leaf.getTextRange().getStartOffset() < end;
             leaf = PsiTreeUtil.nextLeaf(leaf)) {
            if (leaf instanceof PsiWhiteSpace || leaf instanceof PsiComment || leaf.getTextLength() == 0
                    || PsiTreeUtil.getParentOfType(leaf, ES6Decorator.class, true, JSClass.class, JSFunction.class) != null) {
                continue;
            }
            return leaf.getTextRange().getStartOffset();
        }
        return -1;
    }

    /** The braces of a class / interface / enum body (an interface's are in its object type), or null. */
    private static PsiElement @Nullable [] braces(JSClass c) {
        PsiElement holder = c;
        PsiElement open = firstChild(c, JSTokenTypes.LBRACE);
        if (open == null) {
            for (PsiElement child = c.getFirstChild(); child != null; child = child.getNextSibling()) {
                if (!(child instanceof JSAttributeList) && PsiUtilCore.getElementType(child.getFirstChild()) == JSTokenTypes.LBRACE
                        && child.getClass().getSimpleName().contains("ObjectType")) {
                    holder = child;
                    open = child.getFirstChild();
                    break;
                }
            }
        }
        if (open == null) {
            return null;
        }
        PsiElement close = holder.getLastChild();
        return new PsiElement[]{open, PsiUtilCore.getElementType(close) == JSTokenTypes.RBRACE && close != open ? close : null};
    }

    /**
     * Switch: an outer block ({@code switch (...) {} to {@code }}) and an inner one with a branch per case group, as in
     * PHP: a group starts at its first {@code case} and ends at the break / continue / return / throw that is a case's
     * last direct statement; a case that may fall through belongs to the next group.
     */
    private static List<ArcsBlock> switchBlocks(JSSwitchStatement s) {
        PsiElement keyword = firstChild(s, JSTokenTypes.SWITCH_KEYWORD);
        PsiElement open = firstChild(s, JSTokenTypes.LBRACE);
        PsiElement close = lastChild(s, JSTokenTypes.RBRACE);
        if (keyword == null || open == null || close == null) {
            return List.of();
        }
        List<TextRange> highlights = new ArrayList<>(List.of(keyword.getTextRange(), open.getTextRange()));
        List<TextRange> tags = new ArrayList<>();
        List<Integer> anchors = new ArrayList<>();
        List<Integer> endAnchors = new ArrayList<>();
        List<List<TextRange>> labels = new ArrayList<>();
        List<Integer> branchEnds = new ArrayList<>(); // per group: the end of its terminating statement
        PsiElement previousEnd = null;
        boolean inGroup = false;
        JSCaseClause lastCase = null;
        for (JSCaseClause c : s.getCaseClauses()) {
            PsiElement kw = firstChild(c, JSTokenTypes.CASE_KEYWORD, JSTokenTypes.DEFAULT_KEYWORD);
            if (kw == null) {
                continue;
            }
            lastCase = c;
            highlights.add(kw.getTextRange());
            int headerEnd = caseHeaderEnd(c, kw);
            if (!inGroup) {
                int start = previousEnd == null ? kw.getTextRange().getStartOffset() : previousEnd.getTextRange().getStartOffset();
                tags.add(new TextRange(start, headerEnd));
                anchors.add(kw.getTextRange().getStartOffset());
                endAnchors.add(previousEnd == null ? kw.getTextRange().getStartOffset() : previousEnd.getTextRange().getStartOffset());
                labels.add(new ArrayList<>());
                inGroup = true;
            }
            labels.get(labels.size() - 1).add(new TextRange(kw.getTextRange().getStartOffset(), headerEnd));
            PsiElement terminator = terminator(c);
            if (terminator != null) {
                highlights.add(PsiTreeUtil.getDeepestFirst(terminator).getTextRange());
                branchEnds.add(terminator.getTextRange().getEndOffset());
                previousEnd = terminator;
                inGroup = false;
            }
        }
        highlights.add(close.getTextRange());

        List<ArcsBlock> out = new ArrayList<>();
        List<TextRange> outerTags = List.of(new TextRange(keyword.getTextRange().getStartOffset(), open.getTextRange().getEndOffset()),
                close.getTextRange());
        ArcsBlock outer = new ArcsBlock(union(s.getTextRange(), outerTags), Kind.OTHER, outerTags,
                new int[]{keyword.getTextRange().getStartOffset(), close.getTextRange().getStartOffset()},
                null, null, null, null, highlights).asNonConditional().withCases(ArcsBlock.Cases.SWITCH)
                .withHead(0, ArcsHeads.find(s, keyword.getTextRange().getEndOffset(), open.getTextRange().getStartOffset()));
        // exit points like a loop's (user, 2026-12-14): a continue inside continues the loop around, so it leaves too
        out.add(outer.withExits(breakingExits(outer, s, keyword, null)));
        if (!tags.isEmpty()) {
            PsiElement lastStatement = inGroup ? lastStatement(lastCase) : previousEnd;
            int headerEnd = caseHeaderEnd(lastCase, null);
            TextRange groupEnd = lastStatement != null ? lastStatement.getTextRange() : new TextRange(headerEnd, headerEnd);
            tags.add(groupEnd);
            anchors.add(groupEnd.getStartOffset());
            endAnchors.add(groupEnd.getStartOffset());
            if (inGroup) {
                branchEnds.add(groupEnd.getEndOffset());
            }
            out.add(new ArcsBlock(union(tags.get(0), tags), Kind.OTHER, tags, toArray(anchors), null, null, null, null,
                    highlights, toArray(endAnchors), labels, true).withBranchEnds(toArray(branchEnds)));
        }
        return out;
    }

    private static int caseHeaderEnd(JSCaseClause c, @Nullable PsiElement keyword) {
        PsiElement colon = firstChild(c, JSTokenTypes.COLON);
        if (colon != null) {
            return colon.getTextRange().getEndOffset();
        }
        PsiElement kw = keyword != null ? keyword : firstChild(c, JSTokenTypes.CASE_KEYWORD, JSTokenTypes.DEFAULT_KEYWORD);
        return kw == null ? c.getTextRange().getStartOffset() : kw.getTextRange().getEndOffset();
    }

    /** The case's last direct statement if it leaves the switch (break / continue / return / throw), else null. */
    private static @Nullable PsiElement terminator(JSCaseClause c) {
        PsiElement last = lastStatement(c);
        if (last instanceof JSBreakStatement || last instanceof JSContinueStatement || last instanceof JSReturnStatement
                || last instanceof JSThrowStatement) {
            return last;
        }
        return last instanceof JSExpressionStatement es && es.getExpression() instanceof JSThrowExpression ? last : null;
    }

    private static @Nullable PsiElement lastStatement(JSCaseClause c) {
        PsiElement last = null;
        for (PsiElement child = c.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof JSStatement) {
                last = child;
            }
        }
        return last;
    }

    // ---------------------------------------------------------------- generic chain

    /**
     * Tags for a chain of braced branches: a branch's tag from the {@code }} of the previous branch (or its keyword)
     * through its {@code {}; the end tag is the last {@code }}, or an empty placeholder (open end) without it.
     */
    private static @Nullable ArcsBlock build(PsiElement construct, Kind kind, List<Part> parts, boolean @Nullable [] through,
                                             int @Nullable [] alsoActive, boolean @Nullable [] alwaysRuns) {
        List<TextRange> tags = new ArrayList<>();
        List<Integer> anchors = new ArrayList<>();
        List<Integer> endAnchors = new ArrayList<>();
        List<TextRange> highlights = new ArrayList<>();
        List<ArcsCondition> conditions = new ArrayList<>();
        // if / else if / loops: a condition over several lines is a head (not catch: try is OTHER)
        boolean withHeads = kind == Kind.CONDITIONAL || kind == Kind.LOOP;
        List<ArcsBlock.Head> heads = new ArrayList<>();
        PsiElement previousClose = null;
        for (int i = 0; i < parts.size(); i++) {
            Part part = parts.get(i);
            PsiElement open = part.body().getFirstChild();
            if (PsiUtilCore.getElementType(open) != JSTokenTypes.LBRACE) {
                return null;
            }
            PsiElement lastKeyword = part.keywords().get(part.keywords().size() - 1);
            heads.add(withHeads ? ArcsHeads.find(construct, lastKeyword.getTextRange().getEndOffset(),
                    open.getTextRange().getStartOffset()) : null);
            if (i > 0 && previousClose == null) {
                return null; // an unclosed branch followed by another one: broken beyond repair
            }
            int keywordStart = part.keyword().getTextRange().getStartOffset();
            int start = previousClose != null ? previousClose.getTextRange().getStartOffset() : keywordStart;
            tags.add(new TextRange(start, open.getTextRange().getEndOffset()));
            anchors.add(keywordStart);
            endAnchors.add(previousClose != null ? previousClose.getTextRange().getStartOffset() : keywordStart);
            if (previousClose != null) {
                highlights.add(previousClose.getTextRange());
            }
            for (PsiElement keyword : part.keywords()) {
                highlights.add(keyword.getTextRange());
            }
            highlights.add(open.getTextRange());
            conditions.add(part.condition() == null ? null : condition(part.condition()));
            previousClose = closeOf(part.body());
        }
        boolean openEnd = previousClose == null;
        TextRange endTag;
        if (openEnd) {
            int end = contentEnd(construct);
            endTag = new TextRange(end, end);
        } else {
            endTag = previousClose.getTextRange();
            highlights.add(endTag);
        }
        tags.add(endTag);
        anchors.add(endTag.getStartOffset());
        endAnchors.add(endTag.getStartOffset());
        if (kind == Kind.CONDITIONAL) {
            for (int i = 0; i < parts.size(); i++) {
                boolean isElse = i == parts.size() - 1 && parts.get(i).condition() == null && i > 0;
                if (conditions.get(i) == null && !isElse) {
                    kind = Kind.OTHER; // broken code: no inference for this block
                    break;
                }
            }
        }
        return new ArcsBlock(union(construct.getTextRange(), tags), kind, tags, toArray(anchors), through, alsoActive,
                alwaysRuns, kind == Kind.CONDITIONAL ? conditions : null, highlights, toArray(endAnchors), null, false,
                false, openEnd, false).withHeads(heads).withNonConditional(kind == Kind.LOOP ? new boolean[]{true} : null);
    }

    /** The {@code }} closing a braced block, or null (incomplete code). */
    private static @Nullable PsiElement closeOf(JSBlockStatement block) {
        PsiElement last = block.getLastChild();
        return PsiUtilCore.getElementType(last) == JSTokenTypes.RBRACE && last != block.getFirstChild() ? last : null;
    }

    /**
     * A stray {@code }}: a direct child of the file, or of a block that it doesn't close. The block reaches up to the
     * first code of its parent, or to the previous stray {@code }} in it.
     */
    private static @Nullable ArcsBlock strayBlock(PsiElement e) {
        if (PsiUtilCore.getElementType(e) != JSTokenTypes.RBRACE) {
            return null;
        }
        PsiElement parent = e.getParent();
        if (!(parent instanceof PsiFile) && !(parent instanceof JSBlockStatement b && closeOf(b) != e)) {
            return null;
        }
        int start = -1;
        for (PsiElement c = parent.getFirstChild(); c != null && c != e; c = c.getNextSibling()) {
            IElementType t = PsiUtilCore.getElementType(c);
            if (t == JSTokenTypes.RBRACE && !(c == parent.getLastChild())) {
                start = -1;
            } else if (start < 0 && !(c instanceof PsiWhiteSpace) && !(c instanceof PsiErrorElement)
                    && !(c instanceof PsiComment) && !c.getText().isBlank()
                    && !(c == parent.getFirstChild() && t == JSTokenTypes.LBRACE)) {
                start = c.getTextRange().getStartOffset();
            }
        }
        if (start < 0) {
            return null;
        }
        TextRange tag = e.getTextRange();
        List<TextRange> tags = List.of(new TextRange(start, start), tag);
        return new ArcsBlock(new TextRange(start, tag.getEndOffset()), Kind.OTHER, tags,
                new int[]{start, tag.getStartOffset()}, null, null, null, null, List.of(tag)).withOpen(true, false);
    }

    // ---------------------------------------------------------------- conditions and assignments

    /** Outer parentheses and whole-condition {@code !} removed; key = the tokens joined by spaces. */
    private static @Nullable ArcsCondition condition(JSExpression condition) {
        PsiElement e = condition;
        boolean negated = false;
        while (true) {
            if (e instanceof JSParenthesizedExpression p && p.getInnerExpression() != null) {
                e = p.getInnerExpression();
            } else if (e instanceof JSPrefixExpression p && p.getExpression() != null
                    && p.getOperationSign() == JSTokenTypes.EXCL) {
                negated = !negated;
                e = p.getExpression();
            } else {
                break;
            }
        }
        StringBuilder key = new StringBuilder();
        int end = e.getTextRange().getEndOffset();
        for (PsiElement leaf = PsiTreeUtil.firstChild(e); leaf != null && leaf.getTextRange().getStartOffset() < end;
             leaf = PsiTreeUtil.nextLeaf(leaf)) {
            if (!(leaf instanceof PsiWhiteSpace) && !(leaf instanceof PsiComment) && leaf.getTextLength() > 0) {
                key.append(key.isEmpty() ? "" : " ").append(leaf.getText());
            }
        }
        if (key.isEmpty()) {
            return null;
        }
        Set<String> variables = new LinkedHashSet<>();
        for (JSReferenceExpression r : PsiTreeUtil.findChildrenOfType(condition, JSReferenceExpression.class)) {
            if (r.getQualifier() == null && r.getReferenceName() != null) {
                variables.add(r.getReferenceName());
            }
        }
        if (condition instanceof JSReferenceExpression r && r.getQualifier() == null && r.getReferenceName() != null) {
            variables.add(r.getReferenceName());
        }
        if (PsiTreeUtil.findChildOfType(condition, JSThisExpression.class) != null) {
            variables.add("this");
        }
        return new ArcsCondition(key.toString(), negated, condition.getTextRange(), variables);
    }

    private static void collectAssignment(PsiElement e, List<ArcsAssignment> out) {
        if (e instanceof JSAssignmentExpression a && a.getLOperand() != null) {
            PsiElement target = a.getLOperand() instanceof JSDefinitionExpression d && d.getExpression() != null
                    ? d.getExpression() : a.getLOperand();
            if (target instanceof JSReferenceExpression) {
                addWrite(target, out);
            } else {
                // destructuring: [a, b] = ..., ({a, b} = ...): every outermost reference in it
                for (JSReferenceExpression r : PsiTreeUtil.findChildrenOfType(target, JSReferenceExpression.class)) {
                    if (!(r.getParent() instanceof JSReferenceExpression)) {
                        addWrite(r, out);
                    }
                }
            }
        } else if (e instanceof JSVariable v && v.getName() != null && (v.getInitializer() != null || inForOf(v))) {
            out.add(new ArcsAssignment(v.getTextRange().getStartOffset(), v.getName()));
        } else if ((e instanceof JSPostfixExpression || e instanceof JSPrefixExpression)) {
            IElementType sign = ((com.intellij.lang.javascript.psi.JSExpressionWithOperationNode) e).getOperationSign();
            JSExpression operand = e instanceof JSPostfixExpression p ? p.getExpression() : ((JSPrefixExpression) e).getExpression();
            if ((sign == JSTokenTypes.PLUSPLUS || sign == JSTokenTypes.MINUSMINUS) && operand != null) {
                addWrite(operand, out);
            }
        }
    }

    private static boolean inForOf(JSVariable v) {
        return PsiTreeUtil.getParentOfType(v, JSLoopStatement.class, true, JSBlockStatement.class) != null;
    }

    /** A write to {@code target}: its base name ({@code a.b.c} → {@code a}, {@code this.x} → {@code this}). */
    private static void addWrite(PsiElement target, List<ArcsAssignment> out) {
        PsiElement base = target;
        while (base instanceof JSReferenceExpression r && r.getQualifier() != null) {
            base = r.getQualifier();
        }
        while (base instanceof com.intellij.lang.javascript.psi.JSIndexedPropertyAccessExpression i && i.getQualifier() != null) {
            base = i.getQualifier();
            while (base instanceof JSReferenceExpression r && r.getQualifier() != null) {
                base = r.getQualifier();
            }
        }
        String name = base instanceof JSThisExpression ? "this"
                : base instanceof JSReferenceExpression r ? r.getReferenceName() : null;
        if (name != null && !name.isEmpty()) {
            out.add(new ArcsAssignment(target.getTextRange().getStartOffset(), name));
        }
    }

    // ---------------------------------------------------------------- helpers

    private static boolean singleLine(CharSequence text, ArcsBlock block) {
        int from = block.anchors()[0];
        int to = block.anchors()[block.anchors().length - 1];
        for (int i = from; i < to && i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                return false;
            }
        }
        return true;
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

    private static @Nullable PsiElement firstLeaf(PsiElement e) {
        PsiElement first = e.getFirstChild();
        return first != null && first.getFirstChild() == null ? first : null;
    }

    private static @Nullable PsiElement firstChild(PsiElement parent, IElementType... types) {
        for (PsiElement c = parent.getFirstChild(); c != null; c = c.getNextSibling()) {
            IElementType t = PsiUtilCore.getElementType(c);
            for (IElementType type : types) {
                if (t == type) {
                    return c;
                }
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

    private static int[] toArray(List<Integer> list) {
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    private static TextRange union(TextRange range, List<TextRange> tags) {
        TextRange r = range;
        for (TextRange t : tags) {
            r = r.union(t);
        }
        return r;
    }
}
