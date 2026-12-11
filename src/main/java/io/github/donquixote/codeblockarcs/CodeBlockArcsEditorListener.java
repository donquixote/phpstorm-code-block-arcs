package io.github.donquixote.codeblockarcs;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.editor.Editor;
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
 */
public final class CodeBlockArcsEditorListener implements EditorFactoryListener {

    private static final Key<Disposable> DISPOSABLE_KEY = Key.create("io.github.donquixote.codeblockarcs.disposable");

    /** The disposable of a handled editor's listeners, or null for other editors. */
    static @org.jetbrains.annotations.Nullable Disposable disposable(@NotNull Editor editor) {
        return editor.getUserData(DISPOSABLE_KEY);
    }

    @Override
    public void editorCreated(@NotNull EditorFactoryEvent event) {
        Editor editor = event.getEditor();
        if (editor.getProject() == null || editor.isOneLineMode()) {
            return;
        }
        VirtualFile file = FileDocumentManager.getInstance().getFile(editor.getDocument());
        if (file == null || !ArcsLanguage.anyApplicable(file)) {
            return;
        }

        Disposable disposable = Disposer.newDisposable("CodeBlockArcs editor listener");
        editor.putUserData(DISPOSABLE_KEY, disposable);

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

    @Override
    public void editorReleased(@NotNull EditorFactoryEvent event) {
        Editor editor = event.getEditor();
        Disposable disposable = editor.getUserData(DISPOSABLE_KEY);
        if (disposable != null) {
            editor.putUserData(DISPOSABLE_KEY, null);
            Disposer.dispose(disposable);
        }
    }
}
