package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Application-wide settings (Settings | Editor | Code Block Arcs). Colors live in the color scheme instead.
 * Everything is global except an on/off switch per language.
 */
@Service(Service.Level.APP)
@State(name = "CodeBlockArcsSettings", storages = @Storage("codeblockarcs.xml"))
public final class CodeBlockArcsSettings implements PersistentStateComponent<CodeBlockArcsSettings.Data> {

    public static final class Data {
        /**
         * Per language ({@link ArcsLanguage#id()}): whether it is enabled. Missing = enabled. A map (not one field per
         * language), so new languages and later per-language options don't change the stored format.
         */
        public Map<String, Boolean> languages = new HashMap<>();

        /**
         * How switch / match is drawn: {@link #SWITCH_CASES} (default: one arc per case / arm, fanning out from the
         * switch / match line) or {@link #SWITCH_GROUPS} (one arc per case group / arm). One of them may be removed
         * after trying the first in the IDE (user, 2026-12-14).
         */
        public String switchArcs = SWITCH_CASES;

        /**
         * Greying out the content of excluded switch cases / match arms: {@link #CASE_GREY_EXCLUDED} (default: a case
         * label / match value greyed when it is excluded, the code under it unless reached by falling through; "=>"
         * only with the arm's result) or {@link #CASE_GREY_NEVER} (labels and values never, only the code between).
         */
        public String caseGrey = CASE_GREY_EXCLUDED;

        /**
         * With {@link #SWITCH_GROUPS}: join switch case groups / match arms with counter arcs (like } / else).
         * Default: separate arcs.
         */
        public boolean caseJoints = false;

        /**
         * Attributes on the lines above a declaration (function, class): {@link #ATTRIBUTES_SEPARATE} (default: their own
         * arc, joined to the declaration's by a counter arc), {@link #ATTRIBUTES_INCLUDE} (one arc from the first
         * attribute) or {@link #ATTRIBUTES_EXCLUDE} (not part of the arc).
         */
        public String attributes = ATTRIBUTES_SEPARATE;

        /** A faint background inside class arcs, around the methods (default on). */
        public boolean classBackground = true;

        /**
         * When the code is scrolled horizontally: re-fit the arcs to the visible code (they stay joined to it), instead
         * of the default, where the gutter part stays and the rest scrolls away with the code.
         */
        public boolean fitWhenScrolled = false;

        /**
         * A function's parameter list or an if / elseif / loop condition over several lines gets its own arc, meeting
         * the body's arc in a point (see {@link ArcsBlock.Head}). Default on (user decision).
         */
        public boolean headArcs = true;

        /**
         * A soft glow on the outside (left) of function arcs: {@link #GLOW_NONE}, {@link #GLOW_FUNCTIONS}
         * (functions and closures, not methods) or {@link #GLOW_METHODS} (functions and methods; default: on by
         * default for discovery, users can switch it off).
         */
        public String glow = GLOW_METHODS;

        /**
         * Triangular teeth (like a shark's) that replace the arc line: {@link #TEETH_NONE},
         * {@link #TEETH_FUNCTIONS} (functions, methods, closures: pointing outward, left) or {@link #TEETH_CLASSES}
         * (also class arcs, pointing inward, right; default: on by default for discovery, users can switch it off;
         * user decision 2026-12-14, it was {@link #TEETH_FUNCTIONS}).
         */
        public String teeth = TEETH_CLASSES;

        /**
         * How loop arcs are drawn: {@link #LOOPS_DOUBLE} (default, user decision 2026-12-14: two thin lines 1px apart)
         * or {@link #LOOPS_SINGLE} (one thin line, like the other non-conditional blocks: try, finally, the outer arc
         * of switch / match).
         */
        public String loopLines = LOOPS_DOUBLE;

        /**
         * With the caret in one branch of a ternary {@code a ? b : c}, grey out the other branch (default on, user
         * decision). Ternaries get no arcs.
         */
        public boolean ternaries = true;
    }

    public static final String LOOPS_DOUBLE = "double";
    public static final String LOOPS_SINGLE = "single";

    public static final String SWITCH_CASES = "cases";
    public static final String SWITCH_GROUPS = "groups";

    public static final String CASE_GREY_EXCLUDED = "excluded";
    public static final String CASE_GREY_NEVER = "never";

    public static final String ATTRIBUTES_SEPARATE = "separate";
    public static final String ATTRIBUTES_INCLUDE = "include";
    public static final String ATTRIBUTES_EXCLUDE = "exclude";

    public static final String GLOW_NONE = "none";
    public static final String GLOW_FUNCTIONS = "functions";
    public static final String GLOW_METHODS = "methods";

    public static final String TEETH_NONE = "none";
    public static final String TEETH_FUNCTIONS = "functions";
    public static final String TEETH_CLASSES = "classes";

    private Data data = new Data();

    public static CodeBlockArcsSettings getInstance() {
        return ApplicationManager.getApplication().getService(CodeBlockArcsSettings.class);
    }

    public @NotNull String getAttributes() {
        String a = data.attributes;
        return ATTRIBUTES_INCLUDE.equals(a) || ATTRIBUTES_EXCLUDE.equals(a) ? a : ATTRIBUTES_SEPARATE;
    }

    public void setAttributes(@NotNull String value) {
        data.attributes = value;
    }

    public @NotNull String getGlow() {
        String g = data.glow;
        return GLOW_NONE.equals(g) || GLOW_FUNCTIONS.equals(g) ? g : GLOW_METHODS;
    }

    public void setGlow(@NotNull String value) {
        data.glow = value;
    }

    public @NotNull String getTeeth() {
        String t = data.teeth;
        return TEETH_NONE.equals(t) || TEETH_FUNCTIONS.equals(t) ? t : TEETH_CLASSES;
    }

    public void setTeeth(@NotNull String value) {
        data.teeth = value;
    }

    public boolean isClassBackground() {
        return data.classBackground;
    }

    public void setClassBackground(boolean value) {
        data.classBackground = value;
    }

    public boolean isFitWhenScrolled() {
        return data.fitWhenScrolled;
    }

    public void setFitWhenScrolled(boolean value) {
        data.fitWhenScrolled = value;
    }

    public boolean isHeadArcs() {
        return data.headArcs;
    }

    public void setHeadArcs(boolean value) {
        data.headArcs = value;
    }

    public boolean isTernaries() {
        return data.ternaries;
    }

    public void setTernaries(boolean value) {
        data.ternaries = value;
    }

    public @NotNull String getLoopLines() {
        return LOOPS_SINGLE.equals(data.loopLines) ? LOOPS_SINGLE : LOOPS_DOUBLE;
    }

    public void setLoopLines(@NotNull String value) {
        data.loopLines = value;
    }

    public @NotNull String getSwitchArcs() {
        return SWITCH_GROUPS.equals(data.switchArcs) ? SWITCH_GROUPS : SWITCH_CASES;
    }

    public void setSwitchArcs(@NotNull String value) {
        data.switchArcs = value;
    }

    public @NotNull String getCaseGrey() {
        return CASE_GREY_NEVER.equals(data.caseGrey) ? CASE_GREY_NEVER : CASE_GREY_EXCLUDED;
    }

    public void setCaseGrey(@NotNull String value) {
        data.caseGrey = value;
    }

    public boolean isCaseJoints() {
        return data.caseJoints;
    }

    public void setCaseJoints(boolean value) {
        data.caseJoints = value;
    }

    public boolean isEnabled(@NotNull String languageId) {
        return data.languages.getOrDefault(languageId, true);
    }

    public void setEnabled(@NotNull String languageId, boolean enabled) {
        data.languages.put(languageId, enabled);
    }

    @Override
    public @NotNull Data getState() {
        return data;
    }

    @Override
    public void loadState(@NotNull Data state) {
        data = state;
    }
}
