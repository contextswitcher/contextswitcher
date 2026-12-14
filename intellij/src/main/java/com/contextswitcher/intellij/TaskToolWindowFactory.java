package com.contextswitcher.intellij;

import java.nio.file.Path;
import java.util.List;

import com.intellij.icons.AllIcons;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;
import org.jetbrains.annotations.NotNull;

/// The tool window *ContextSwitcher*: the terminal of the task in view.
// [impl->dsn~intellij-task-terminal~1]
public final class TaskToolWindowFactory implements ToolWindowFactory, DumbAware {

    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        TaskTerminal terminal = new TaskTerminal(project);
        Content content = ContentFactory.getInstance().createContent(terminal.component(), "", false);
        terminal.onTitle(content::setDisplayName);
        toolWindow.getContentManager().addContent(content);
        Disposer.register(content, terminal);
        toolWindow.setTitleActions(List.of(new OpenNotes(terminal)));
        terminal.connect();
    }

    /// Opens the task's file — its notes are the body — in an editor;
    /// ContextSwitcher watches the file and takes up what is saved there.
    // [impl->dsn~intellij-notes~1]
    private static final class OpenNotes extends DumbAwareAction {
        private final TaskTerminal terminal;

        OpenNotes(TaskTerminal terminal) {
            super("Open Notes", "Open the notes of the task in view in an editor", AllIcons.Actions.Edit);
            this.terminal = terminal;
        }

        @Override
        public @NotNull ActionUpdateThread getActionUpdateThread() {
            return ActionUpdateThread.BGT;
        }

        @Override
        public void update(@NotNull AnActionEvent event) {
            event.getPresentation().setEnabled(!terminal.notes().isEmpty());
        }

        @Override
        public void actionPerformed(@NotNull AnActionEvent event) {
            Project project = event.getProject();
            String notes = terminal.notes();
            if (project == null || notes.isEmpty()) {
                return;
            }
            VirtualFile file = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(Path.of(notes));
            if (file != null) {
                FileEditorManager.getInstance(project).openFile(file, true);
            }
        }
    }
}
