package io.github.donquixote.codeblockarcs;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.InspectionProfileEntry;
import com.intellij.codeInspection.LocalInspectionEP;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.application.PathManager;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.roots.LibraryOrderEntry;
import com.intellij.openapi.roots.ModuleRootModificationUtil;
import com.intellij.openapi.roots.OrderEntry;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.jetbrains.php.config.PhpLanguageLevel;
import com.jetbrains.php.config.PhpProjectConfigurationFacade;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Not a check: prints the inspection problems of the exported prototype samples, only with
 * {@code -Dcodeblockarcs.inspectExamples=<directory>} (e.g. {@code ./gradlew test --tests '*ExamplesInspectionTest'
 * -Dcodeblockarcs.inspectExamples=$PWD/examples}). Runs every local inspection that is enabled by default for PHP,
 * JavaScript / TypeScript and Twig, like a fresh IDE profile, and prints each warning and error. See
 * {@code spec/examples.md}.
 */
public class ExamplesInspectionTest extends BasePlatformTestCase {

    private static final Set<String> LANGUAGES = Set.of("PHP", "JavaScript", "ECMAScript 6", "TypeScript", "Twig");

    public void testInspectExamples() throws IOException {
        String dir = System.getProperty("codeblockarcs.inspectExamples");
        if (dir == null || dir.isEmpty()) {
            return;
        }
        List<InspectionProfileEntry> tools = new ArrayList<>();
        for (LocalInspectionEP ep : LocalInspectionEP.LOCAL_INSPECTION.getExtensionList()) {
            if (ep.enabledByDefault && (ep.language == null || LANGUAGES.contains(ep.language))
                    && (ep.language != null || ep.groupDisplayName == null || !ep.groupDisplayName.equals("Spelling"))) {
                try {
                    tools.add(ep.instantiateTool());
                } catch (Throwable ignored) {
                    // Some tools need services that the test IDE doesn't have.
                }
            }
        }
        myFixture.enableInspections(tools.toArray(new InspectionProfileEntry[0]));
        // The light test project has neither PHP's built-in functions and classes nor a recent language level.
        PhpProjectConfigurationFacade.getInstance(getProject()).setLanguageLevel(PhpLanguageLevel.PHP840);
        String stubs = "jar://" + PathManager.getJarPathForClass(PhpProjectConfigurationFacade.class) + "!/stubs";
        Module module = myFixture.getModule();
        ModuleRootModificationUtil.addModuleLibrary(module, stubs);
        try {
            inspect(dir);
        } finally {
            ModuleRootModificationUtil.updateModel(module, model -> {
                for (OrderEntry e : model.getOrderEntries()) {
                    if (e instanceof LibraryOrderEntry) {
                        model.removeOrderEntry(e);
                    }
                }
            });
        }
    }

    private void inspect(String dir) throws IOException {
        List<Path> files;
        try (Stream<Path> s = Files.walk(Path.of(dir))) {
            files = s.filter(p -> p.toString().matches(".*\\.(php|js|ts|twig)$")).sorted().toList();
        }
        StringBuilder out = new StringBuilder("\n=== Inspection problems in examples ===\n");
        for (Path p : files) {
            myFixture.configureByText(p.getFileName().toString(), Files.readString(p));
            Document doc = myFixture.getEditor().getDocument();
            out.append("--- ").append(Path.of(dir).relativize(p)).append('\n');
            for (HighlightInfo info : myFixture.doHighlighting()) {
                if (info.getSeverity().compareTo(HighlightSeverity.WEAK_WARNING) < 0 || info.getDescription() == null) {
                    continue;
                }
                int line = doc.getLineNumber(info.getStartOffset()) + 1;
                out.append(String.format("  %4d %-12s %s  [%s] %s%n", line, info.getSeverity().getName(),
                        doc.getText().substring(info.getStartOffset(), Math.min(info.getEndOffset(), info.getStartOffset() + 40)).replace('\n', ' '),
                        info.getInspectionToolId(), info.getDescription()));
            }
        }
        String report = System.getProperty("codeblockarcs.inspectReport");
        if (report != null && !report.isEmpty()) {
            Files.writeString(Path.of(report), out);
        }
        System.out.println(out);
    }
}
