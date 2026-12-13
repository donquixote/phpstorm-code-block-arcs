package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.editor.colors.CodeInsightColors;
import com.intellij.openapi.editor.colors.ColorKey;
import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.ui.JBColor;

import java.awt.Color;

/**
 * Color keys, editable in Settings | Editor | Color Scheme | Code Block Arcs. Shared by all languages.
 * Defaults are the same as in Twig Arcs, so both plugins look alike. Background defaults for the Default and Darcula
 * schemes are in {@code colorSchemes/*.xml}.
 */
public final class CodeBlockArcsColors {

    /** Curves of blocks that do not contain the caret. */
    public static final ColorKey DEFAULT = ColorKey.createColorKey("CODE_BLOCK_ARCS_DEFAULT_BLOCK",
            new JBColor(new Color(0x7B8FE6), new Color(0x6878C8)));

    /** Curve of the branch holding the caret, in every block that contains the caret; also branches certainly taken. */
    public static final ColorKey ACTIVE = ColorKey.createColorKey("CODE_BLOCK_ARCS_ACTIVE_BRANCH",
            new JBColor(new Color(0x2DA44E), new Color(0x4EBE6A)));

    /** Curve of a branch taken if reached, decided by another block with the same condition (alternates with the "without caret" dots). */
    public static final ColorKey INFERRED = ColorKey.createColorKey("CODE_BLOCK_ARCS_INFERRED_BRANCH",
            new JBColor(new Color(0x2DA44E), new Color(0x4EBE6A)));

    /** Curves of the branches that cannot run together with the caret's line (else, other cases, ...). */
    public static final ColorKey OPPOSITE = ColorKey.createColorKey("CODE_BLOCK_ARCS_EXCLUDED_BRANCH",
            new JBColor(new Color(0xE5484D), new Color(0xF06A6A)));

    /**
     * Curves of blocks inside an excluded branch (they can't run at all; no alternative to the caret's branch, so not
     * red). Defaults to the grey of the "unused symbol" style that greys their text (and the debugger's
     * predicted-unreachable code); a color key can't inherit from a text style, so these are fixed defaults.
     */
    public static final ColorKey UNREACHABLE = ColorKey.createColorKey("CODE_BLOCK_ARCS_UNREACHABLE_BLOCK",
            new JBColor(new Color(0x808080), new Color(0x6F737A)));

    /** Text in excluded branches. Defaults to the "unused code" style (greyed out). */
    public static final TextAttributesKey EXCLUDED_TEXT =
            TextAttributesKey.createTextAttributesKey("CODE_BLOCK_ARCS_EXCLUDED_TEXT", CodeInsightColors.NOT_USED_ELEMENT_ATTRIBUTES);

    /** Keywords and braces of the block when the caret is on one of its tags (if / elseif / else / { / }). */
    public static final TextAttributesKey MATCHED_TAG =
            TextAttributesKey.createTextAttributesKey("CODE_BLOCK_ARCS_MATCHED_TAG", CodeInsightColors.MATCHED_BRACE_ATTRIBUTES);

    /** Condition text that decided another block, and the decided condition. Pale yellow background by default. */
    public static final TextAttributesKey MATCHED_CONDITION =
            TextAttributesKey.createTextAttributesKey("CODE_BLOCK_ARCS_MATCHED_CONDITION");

    /**
     * Background inside class arcs (methods and doc comments keep the regular background). Opaque (user decision):
     * #a8eeff at 11% on the default light / Darcula background.
     */
    public static final ColorKey CLASS_BACKGROUND = ColorKey.createColorKey("CODE_BLOCK_ARCS_CLASS_BACKGROUND",
            new JBColor(new Color(0xF5FDFF), new Color(0x2D363A)));

    private CodeBlockArcsColors() {
    }
}
