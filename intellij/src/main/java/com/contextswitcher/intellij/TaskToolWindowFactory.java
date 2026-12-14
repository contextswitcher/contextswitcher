package com.contextswitcher.intellij;

import com.intellij.openapi.project.DumbAware;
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
        terminal.connect();
    }
}
