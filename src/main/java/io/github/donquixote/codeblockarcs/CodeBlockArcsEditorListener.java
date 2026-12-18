package io.github.donquixote.codeblockarcs;

import com.intellij.ide.plugins.DynamicPluginListener;
import com.intellij.ide.plugins.IdeaPluginDescriptor;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.ex.EditorEx;
import com.intellij.openapi.editor.event.CaretEvent;
import com.intellij.openapi.editor.event.CaretListener;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.editor.event.EditorFactoryEvent;
import com.intellij.openapi.editor.event.EditorFactoryListener;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;

import java.awt.Rectangle;

/**
 * Attaches caret, document and scrolling listeners to every editor of a file that a language adapter handles (enabled or not:
 * the language can be switched on later; {@link CodeBlockArcsHighlighter} checks whether it is enabled).
 *
 * <p>The plugin can be unloaded and loaded while the IDE runs (an update installed without a restart). The IDE does not
 * tell an {@link EditorFactoryListener} about the editors that are open at that moment, so: each editor's listeners are
 * children of {@link PluginDisposable}, which the IDE disposes when it unloads the plugin, and disposing them removes
 * the painters too ({@link CodeBlockArcsHighlighter#uninstall}); and {@link PluginLoaded} attaches to the open editors
 * when the plugin is loaded. Otherwise the old version's listeners stay in the open editors and fail with a
 * {@link ClassCastException} on the new version's adapters.
 */
public final class CodeBlockArcsEditorListener implements EditorFactoryListener {

    private static final Key<Disposable> DISPOSABLE_KEY = Key.create("io.github.donquixote.codeblockarcs.disposable");

    /** The disposable of a handled editor's listeners, or null for other editors. */
    static @org.jetbrains.annotations.Nullable Disposable disposable(@NotNull Editor editor) {
        return editor.getUserData(DISPOSABLE_KEY);
    }

    @Override
    public void editorCreated(@NotNull EditorFactoryEvent event) {
        attach(event.getEditor());
    }

    @Override
    public void editorReleased(@NotNull EditorFactoryEvent event) {
        Disposable disposable = event.getEditor().getUserData(DISPOSABLE_KEY);
        if (disposable != null) {
            Disposer.dispose(disposable);
        }
    }

    /** Adds the listeners to {@code editor} if an adapter handles its file and it has none yet. UI thread. */
    static void attach(@NotNull Editor editor) {
        if (editor.getProject() == null || editor.isOneLineMode() || editor.isDisposed()
                || editor.getUserData(DISPOSABLE_KEY) != null) {
            return;
        }
        VirtualFile file = FileDocumentManager.getInstance().getFile(editor.getDocument());
        if (file == null || !ArcsLanguage.anyApplicable(file)) {
            return;
        }

        Disposable disposable = Disposer.newDisposable(PluginDisposable.getInstance(), "CodeBlockArcs editor listener");
        editor.putUserData(DISPOSABLE_KEY, disposable);
        Disposer.register(disposable, () -> {
            editor.putUserData(DISPOSABLE_KEY, null);
            CodeBlockArcsHighlighter.uninstall(editor);
        });

        editor.getCaretModel().addCaretListener(new CaretListener() {
            @Override
            public void caretPositionChanged(@NotNull CaretEvent e) {
                CodeBlockArcsHighlighter.schedule(editor, disposable);
            }
        }, disposable);

        editor.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void documentChanged(@NotNull DocumentEvent e) {
                CodeBlockArcsHighlighter.schedule(editor, disposable);
            }
        }, disposable);

        // Re-fitted arcs (setting) change with the horizontal scroll position: repaint the text area and the gutter
        // (otherwise the gutter doesn't repaint and the text area only paints the strip scrolled into view).
        editor.getScrollingModel().addVisibleAreaListener(e -> {
            Rectangle before = e.getOldRectangle();
            if (before != null && before.x != e.getNewRectangle().x
                    && CodeBlockArcsSettings.getInstance().isFitWhenScrolled()) {
                editor.getContentComponent().repaint();
                if (editor instanceof EditorEx ex) {
                    ex.getGutterComponentEx().repaint();
                }
            }
        }, disposable);

        CodeBlockArcsHighlighter.schedule(editor, disposable);
    }

    /** Parent of all editors' listeners. The IDE disposes it when it unloads the plugin. */
    @Service(Service.Level.APP)
    public static final class PluginDisposable implements Disposable {

        static PluginDisposable getInstance() {
            return ApplicationManager.getApplication().getService(PluginDisposable.class);
        }

        @Override
        public void dispose() {
        }
    }

    /** Attaches to the editors that are already open when the plugin is loaded while the IDE runs. */
    public static final class PluginLoaded implements DynamicPluginListener {

        @Override
        public void pluginLoaded(@NotNull IdeaPluginDescriptor descriptor) {
            if (!"io.github.donquixote.codeblockarcs".equals(descriptor.getPluginId().getIdString())) {
                return;
            }
            ApplicationManager.getApplication().invokeLater(() -> {
                for (Editor editor : EditorFactory.getInstance().getAllEditors()) {
                    attach(editor);
                }
            });
        }
    }
}
