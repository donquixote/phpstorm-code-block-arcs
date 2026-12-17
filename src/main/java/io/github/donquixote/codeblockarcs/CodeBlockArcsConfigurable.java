package io.github.donquixote.codeblockarcs;

import com.intellij.ide.DataManager;
import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.options.ex.Settings;
import com.intellij.ui.TitledSeparator;
import com.intellij.ui.components.ActionLink;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBRadioButton;
import com.intellij.util.ui.FormBuilder;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.NotNull;

import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JPanel;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Settings | Editor | Code Block Arcs. Layout rules (user): choices are radio buttons, each with a line on what it does; a
 * checkbox only for a self-explanatory on/off (a language); options of one language under that language's heading.
 */
public final class CodeBlockArcsConfigurable implements Configurable {

    /** Id of a color settings sub-page: the Color Scheme page's id + "." + the page's display name. */
    private static final String COLOR_PAGE_ID = "reference.settingsdialog.IDE.editor.colors.Code Block Arcs";

    private JBRadioButton classBackground;
    private JBRadioButton classNoBackground;
    private JBRadioButton scrollStay;
    private JBRadioButton scrollFit;
    private JBCheckBox headArcs;
    private JBCheckBox ternaries;
    private JBRadioButton loopsDouble;
    private JBRadioButton loopsSingle;
    private JBRadioButton switchCases;
    private JBRadioButton switchGroups;
    private JBRadioButton caseGreyExcluded;
    private JBRadioButton caseGreyNever;
    private JBRadioButton casesSeparate;
    private JBRadioButton casesJoined;
    /** In the order of {@link #ATTRIBUTE_VALUES}. */
    private JBRadioButton[] attributes;
    private static final String[] ATTRIBUTE_VALUES = {
            CodeBlockArcsSettings.ATTRIBUTES_SEPARATE, CodeBlockArcsSettings.ATTRIBUTES_INCLUDE, CodeBlockArcsSettings.ATTRIBUTES_EXCLUDE};
    /** In the order of {@link #GLOW_VALUES}. */
    private JBRadioButton[] glow;
    private static final String[] GLOW_VALUES = {
            CodeBlockArcsSettings.GLOW_NONE, CodeBlockArcsSettings.GLOW_FUNCTIONS, CodeBlockArcsSettings.GLOW_METHODS};
    /** In the order of {@link #TEETH_VALUES}. */
    private JBRadioButton[] teeth;
    private static final String[] TEETH_VALUES = {
            CodeBlockArcsSettings.TEETH_NONE, CodeBlockArcsSettings.TEETH_FUNCTIONS, CodeBlockArcsSettings.TEETH_CLASSES};
    /** Language id -> checkbox. */
    private final Map<String, JBCheckBox> languages = new LinkedHashMap<>();

    @Override
    public @Nls String getDisplayName() {
        return "Code Block Arcs";
    }

    @Override
    public @NotNull JComponent createComponent() {
        FormBuilder form = FormBuilder.createFormBuilder();
        form.addComponent(new TitledSeparator("Show Arcs In"));
        languages.clear();
        for (ArcsLanguage language : ArcsLanguage.EP.getExtensionList()) {
            JBCheckBox box = new JBCheckBox(language.displayName());
            languages.put(language.id(), box);
            form.addComponent(box);
        }
        if (languages.isEmpty()) {
            form.addComponent(comment("No supported language plugin is installed."));
        }

        section(form, "Horizontal Scrolling");
        scrollStay = radio(form, "Arcs stay in place", "The part of the arcs next to the code scrolls away with it.");
        scrollFit = radio(form, "Arcs follow the code", "The arcs are redrawn to stay connected to the visible code.");
        group(scrollStay, scrollFit);

        section(form, "Function Arcs: Glow");
        glow = new JBRadioButton[]{
                radio(form, "No glow", "Only the arc."),
                radio(form, "Glow on functions",
                        "A soft glow in the arc's color on the outside (left) of the arcs of functions and closures, "
                                + "fading out over one line height. Not on methods."),
                radio(form, "Glow on functions and methods", "The same glow, also on methods."),
        };
        group(glow);

        section(form, "Function Arcs: Teeth");
        teeth = new JBRadioButton[]{
                radio(form, "No teeth", "Function arcs are a thin line."),
                radio(form, "Teeth on functions and methods",
                        "Small triangles like a shark's teeth along the outside (left) of the arcs of functions, "
                                + "methods and closures, instead of the line. In sharp curves they get shorter and "
                                + "narrower."),
                radio(form, "Teeth on functions, methods and classes",
                        "The same teeth, also on class arcs, pointing inward (towards the methods)."),
        };
        group(teeth);

        section(form, "Loops");
        loopsDouble = radio(form, "Double line",
                "Loop arcs are two thin lines, 1px apart, so loops stand out from the other blocks that always run "
                        + "(try, finally, the outer arc of switch / match).");
        loopsSingle = radio(form, "Single line", "Loop arcs are one thin line, like try and finally.");
        group(loopsDouble, loopsSingle);

        section(form, "Ternaries");
        ternaries = new JBCheckBox("Grey out the other branch of a ternary a ? b : c");
        form.addComponent(ternaries);
        form.addComponent(comment("With the caret in b, c is greyed out, and the other way round. The branch with the "
                + "caret keeps its colors. Ternaries get no arcs."), 0);

        // parameter lists, conditions and classes: PHP, JavaScript / TypeScript
        if (languages.containsKey("php") || languages.containsKey("javascript")) {
            section(form, "Parameter Lists and Conditions");
            headArcs = new JBCheckBox("Own arc for a parameter list or condition over several lines");
            form.addComponent(headArcs);
            form.addComponent(comment("Functions, if / elseif and loops: the part in ( ) and the body get one arc each. "
                    + "Where ) and { are on the same line, the two arcs meet in a point."), 0);

            section(form, "Classes");
            classBackground = radio(form, "Background inside class arcs",
                    "A faint background from the class arc to the right edge, around the methods. Methods and "
                            + "doc comments keep the regular background. Color: Color Scheme | Code Block Arcs.");
            classNoBackground = radio(form, "No background", "Only the class arc.");
            group(classBackground, classNoBackground);

            section(form, "Switch and Match");
            switchCases = radio(form, "One arc per case",
                    "An arc from the switch / match line to every case (match: every arm). Cases that fall "
                            + "through into each other share the code below them.");
            switchGroups = radio(form, "One arc per case group",
                    "An arc from the first case of each group of cases to its break / return (match: one per arm).");
            group(switchCases, switchGroups);
            form.addVerticalGap(JBUI.scale(8)).addComponent(new JBLabel("Greying out cases that are excluded:"));
            caseGreyExcluded = radio(form, "Grey out the case and the code under it",
                    "A case (match: a value) that can't have been matched is greyed out with the code under it. "
                            + "The code stays where an earlier case can fall through into it.");
            caseGreyNever = radio(form, "Grey out only the code",
                    "Cases and match values always stay readable; only the code between them is greyed out.");
            group(caseGreyExcluded, caseGreyNever);
            form.addVerticalGap(JBUI.scale(8)).addComponent(new JBLabel("With one arc per case group:"));
            casesSeparate = radio(form, "Each case group on its own",
                    "Every case group or match arm gets its own arc, not connected to the ones before and after it.");
            casesJoined = radio(form, "Connected, like if / else",
                    "Where one case group ends and the next starts on another line (break; / case), a small arc "
                            + "connects the two, like } and else on separate lines.");
            group(casesSeparate, casesJoined);
        }

        if (languages.containsKey("php")) {
            section(form, "PHP");
            form.addComponent(new JBLabel("Attributes #[...] on the lines above functions and classes:"));
            attributes = new JBRadioButton[]{
                    radio(form, "Own arc, connected to the declaration's arc",
                            "The attribute lines get an arc of their own, joined to the function's or class's arc "
                                    + "like } and else. Both are active with the caret in either."),
                    radio(form, "Part of the declaration's arc",
                            "One arc that starts at the first attribute line."),
                    radio(form, "Not part of the arc",
                            "The arc starts at the line with the function or class keyword. The caret on an attribute "
                                    + "line is not inside the declaration."),
            };
            group(attributes);
        }

        ActionLink colors = new ActionLink("Change the colors in Color Scheme | Code Block Arcs",
                (java.awt.event.ActionListener) e -> openColorPage((JComponent) e.getSource()));
        form.addVerticalGap(JBUI.scale(16))
                .addComponent(colors)
                .addComponentFillVertically(new JPanel(), 0);
        return form.getPanel();
    }

    private static void openColorPage(JComponent source) {
        Settings settings = Settings.KEY.getData(DataManager.getInstance().getDataContext(source));
        if (settings == null) {
            return;
        }
        Configurable page = settings.find(COLOR_PAGE_ID);
        if (page == null) {
            page = settings.find("reference.settingsdialog.IDE.editor.colors");
        }
        if (page != null) {
            settings.select(page);
        }
    }

    private static void section(FormBuilder form, String title) {
        form.addVerticalGap(JBUI.scale(12)).addComponent(new TitledSeparator(title));
    }

    /** A radio button with an explanation below it. */
    private static JBRadioButton radio(FormBuilder form, String label, String explanation) {
        JBRadioButton button = new JBRadioButton(label);
        form.addComponent(button, JBUI.scale(2)).addComponent(comment(explanation), 0);
        return button;
    }

    private static void group(JBRadioButton... buttons) {
        ButtonGroup group = new ButtonGroup();
        for (JBRadioButton b : buttons) {
            group.add(b);
        }
    }

    private static JBLabel comment(String text) {
        JBLabel label = new JBLabel("<html>" + text + "</html>");
        label.setComponentStyle(UIUtil.ComponentStyle.SMALL);
        label.setFontColor(UIUtil.FontColor.BRIGHTER);
        label.setBorder(JBUI.Borders.emptyLeft(24));
        label.setAllowAutoWrapping(true);
        return label;
    }

    private static String selected(JBRadioButton[] buttons, String[] values) {
        for (int i = 0; i < buttons.length; i++) {
            if (buttons[i].isSelected()) {
                return values[i];
            }
        }
        return values[0];
    }

    private String selectedAttributes() {
        for (int i = 0; i < attributes.length; i++) {
            if (attributes[i].isSelected()) {
                return ATTRIBUTE_VALUES[i];
            }
        }
        return CodeBlockArcsSettings.ATTRIBUTES_SEPARATE;
    }

    @Override
    public boolean isModified() {
        CodeBlockArcsSettings settings = CodeBlockArcsSettings.getInstance();
        if (classBackground != null && classBackground.isSelected() != settings.isClassBackground()) {
            return true;
        }
        if (scrollFit != null && scrollFit.isSelected() != settings.isFitWhenScrolled()) {
            return true;
        }
        if (headArcs != null && headArcs.isSelected() != settings.isHeadArcs()) {
            return true;
        }
        if (ternaries != null && ternaries.isSelected() != settings.isTernaries()) {
            return true;
        }
        if (glow != null && !selected(glow, GLOW_VALUES).equals(settings.getGlow())) {
            return true;
        }
        if (teeth != null && !selected(teeth, TEETH_VALUES).equals(settings.getTeeth())) {
            return true;
        }
        if (loopsSingle != null && loopsSingle.isSelected() != CodeBlockArcsSettings.LOOPS_SINGLE.equals(settings.getLoopLines())) {
            return true;
        }
        if (switchCases != null && (switchGroups.isSelected() != CodeBlockArcsSettings.SWITCH_GROUPS.equals(settings.getSwitchArcs())
                || casesJoined.isSelected() != settings.isCaseJoints()
                || caseGreyNever.isSelected() != CodeBlockArcsSettings.CASE_GREY_NEVER.equals(settings.getCaseGrey()))) {
            return true;
        }
        if (attributes != null && !selectedAttributes().equals(settings.getAttributes())) {
            return true;
        }
        for (Map.Entry<String, JBCheckBox> e : languages.entrySet()) {
            if (e.getValue().isSelected() != settings.isEnabled(e.getKey())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void apply() {
        CodeBlockArcsSettings settings = CodeBlockArcsSettings.getInstance();
        if (classBackground != null) {
            settings.setClassBackground(classBackground.isSelected());
        }
        if (scrollFit != null) {
            settings.setFitWhenScrolled(scrollFit.isSelected());
        }
        if (headArcs != null) {
            settings.setHeadArcs(headArcs.isSelected());
        }
        if (ternaries != null) {
            settings.setTernaries(ternaries.isSelected());
        }
        if (glow != null) {
            settings.setGlow(selected(glow, GLOW_VALUES));
        }
        if (teeth != null) {
            settings.setTeeth(selected(teeth, TEETH_VALUES));
        }
        if (loopsSingle != null) {
            settings.setLoopLines(loopsSingle.isSelected() ? CodeBlockArcsSettings.LOOPS_SINGLE : CodeBlockArcsSettings.LOOPS_DOUBLE);
        }
        if (switchCases != null) {
            settings.setSwitchArcs(switchGroups.isSelected() ? CodeBlockArcsSettings.SWITCH_GROUPS : CodeBlockArcsSettings.SWITCH_CASES);
            settings.setCaseJoints(casesJoined.isSelected());
            settings.setCaseGrey(caseGreyNever.isSelected() ? CodeBlockArcsSettings.CASE_GREY_NEVER : CodeBlockArcsSettings.CASE_GREY_EXCLUDED);
        }
        if (attributes != null) {
            settings.setAttributes(selectedAttributes());
        }
        languages.forEach((id, box) -> settings.setEnabled(id, box.isSelected()));
        CodeBlockArcsHighlighter.refreshAll();
    }

    @Override
    public void reset() {
        CodeBlockArcsSettings settings = CodeBlockArcsSettings.getInstance();
        if (classBackground != null) {
            (settings.isClassBackground() ? classBackground : classNoBackground).setSelected(true);
        }
        if (scrollFit != null) {
            (settings.isFitWhenScrolled() ? scrollFit : scrollStay).setSelected(true);
        }
        if (headArcs != null) {
            headArcs.setSelected(settings.isHeadArcs());
        }
        if (ternaries != null) {
            ternaries.setSelected(settings.isTernaries());
        }
        if (glow != null) {
            glow[java.util.Arrays.asList(GLOW_VALUES).indexOf(settings.getGlow())].setSelected(true);
        }
        if (teeth != null) {
            teeth[java.util.Arrays.asList(TEETH_VALUES).indexOf(settings.getTeeth())].setSelected(true);
        }
        if (loopsSingle != null) {
            (CodeBlockArcsSettings.LOOPS_SINGLE.equals(settings.getLoopLines()) ? loopsSingle : loopsDouble).setSelected(true);
        }
        if (switchCases != null) {
            (CodeBlockArcsSettings.SWITCH_GROUPS.equals(settings.getSwitchArcs()) ? switchGroups : switchCases).setSelected(true);
            (settings.isCaseJoints() ? casesJoined : casesSeparate).setSelected(true);
            (CodeBlockArcsSettings.CASE_GREY_NEVER.equals(settings.getCaseGrey()) ? caseGreyNever : caseGreyExcluded).setSelected(true);
        }
        if (attributes != null) {
            attributes[java.util.Arrays.asList(ATTRIBUTE_VALUES).indexOf(settings.getAttributes())].setSelected(true);
        }
        languages.forEach((id, box) -> box.setSelected(settings.isEnabled(id)));
    }

    @Override
    public void disposeUIResources() {
        classBackground = null;
        classNoBackground = null;
        scrollStay = null;
        scrollFit = null;
        headArcs = null;
        ternaries = null;
        glow = null;
        teeth = null;
        loopsDouble = null;
        loopsSingle = null;
        caseGreyExcluded = null;
        caseGreyNever = null;
        switchCases = null;
        switchGroups = null;
        casesSeparate = null;
        casesJoined = null;
        attributes = null;
        languages.clear();
    }
}
