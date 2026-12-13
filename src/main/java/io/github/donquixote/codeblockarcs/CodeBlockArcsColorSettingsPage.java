package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.fileTypes.PlainSyntaxHighlighter;
import com.intellij.openapi.fileTypes.SyntaxHighlighter;
import com.intellij.openapi.options.colors.AttributesDescriptor;
import com.intellij.openapi.options.colors.ColorDescriptor;
import com.intellij.openapi.options.colors.ColorSettingsPage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import java.util.Map;

/** Settings | Editor | Color Scheme | Code Block Arcs. The preview is plain text: curves are not painted there. */
public final class CodeBlockArcsColorSettingsPage implements ColorSettingsPage {

    @Override
    public @Nullable Icon getIcon() {
        return null;
    }

    @Override
    public @NotNull SyntaxHighlighter getHighlighter() {
        return new PlainSyntaxHighlighter();
    }

    @Override
    public @NotNull String getDemoText() {
        return """
                <match>if</match> ($user) <match>{</match>
                  echo 'Hello ' . $user->name;
                <match>}</match>
                <match>else</match> <match>{</match>
                <excluded>  echo 'Please log in';</excluded>
                <match>}</match>
                if (<cond>$user</cond>) {
                  echo 'Logged in';
                }
                else {
                <excluded>  echo 'Logged out';</excluded>
                }
                """;
    }

    @Override
    public @Nullable Map<String, TextAttributesKey> getAdditionalHighlightingTagToDescriptorMap() {
        return Map.of(
                "match", CodeBlockArcsColors.MATCHED_TAG,
                "excluded", CodeBlockArcsColors.EXCLUDED_TEXT,
                "cond", CodeBlockArcsColors.MATCHED_CONDITION);
    }

    @Override
    public AttributesDescriptor @NotNull [] getAttributeDescriptors() {
        return new AttributesDescriptor[]{
                new AttributesDescriptor("Matching keywords and braces of the block under the caret", CodeBlockArcsColors.MATCHED_TAG),
                new AttributesDescriptor("Condition that decided another block", CodeBlockArcsColors.MATCHED_CONDITION),
                new AttributesDescriptor("Text in branches excluded by the caret's line", CodeBlockArcsColors.EXCLUDED_TEXT),
        };
    }

    @Override
    public ColorDescriptor @NotNull [] getColorDescriptors() {
        return new ColorDescriptor[]{
                new ColorDescriptor("Curves//Block without the caret", CodeBlockArcsColors.DEFAULT, ColorDescriptor.Kind.FOREGROUND),
                new ColorDescriptor("Curves//Branch with the caret", CodeBlockArcsColors.ACTIVE, ColorDescriptor.Kind.FOREGROUND),
                new ColorDescriptor("Curves//Excluded branches", CodeBlockArcsColors.OPPOSITE, ColorDescriptor.Kind.FOREGROUND),
                new ColorDescriptor("Curves//Branch taken if reached (same condition elsewhere)", CodeBlockArcsColors.INFERRED, ColorDescriptor.Kind.FOREGROUND),
                new ColorDescriptor("Curves//Blocks inside excluded branches (unreachable)", CodeBlockArcsColors.UNREACHABLE, ColorDescriptor.Kind.FOREGROUND),
                new ColorDescriptor("Class background (inside class arcs)", CodeBlockArcsColors.CLASS_BACKGROUND, ColorDescriptor.Kind.BACKGROUND),
        };
    }

    @Override
    public @NotNull String getDisplayName() {
        return "Code Block Arcs";
    }
}
