package com.contextswitcher.switching;

import java.util.List;
import java.util.function.Consumer;

import com.contextswitcher.tasks.AnchorLink;
import com.contextswitcher.tasks.Task;

/// Shows the task's Outlook folder on switch: the first AnchorHub folder link
/// among its `browser.urls`. Only the first, as each folder would replace the
/// one before in the same Outlook window; a linked mail opens on a click only.
/// The link goes to the injected opener (`Main::openUrl`), and from there
/// through the operating system to AnchorHub.
// [impl->dsn~outlook-folder-action~1]
public class OutlookFolderAction implements SwitchAction {

    private final Consumer<String> opener;

    public OutlookFolderAction(Consumer<String> opener) {
        this.opener = opener;
    }

    @Override
    public String name() {
        return "outlook";
    }

    @Override
    public boolean isConfigured(Task task) {
        return !folders(task).isEmpty();
    }

    @Override
    public ActionResult run(Task task) {
        List<Task.UrlEntry> folders = folders(task);
        if (folders.isEmpty()) {
            return ActionResult.failure("no Outlook folder configured");
        }
        Task.UrlEntry folder = folders.getFirst();
        try {
            opener.accept(folder.url());
        } catch (RuntimeException e) {
            return ActionResult.failure("cannot open Outlook folder: " + e.getMessage());
        }
        String label = folder.label();
        return ActionResult.success("opening " + (label == null ? "Outlook folder" : label));
    }

    /// The task's Outlook folders in the order it lists them.
    public static List<Task.UrlEntry> folders(Task task) {
        return task.browser() == null ? List.of()
                : task.browser().entries().stream().filter(entry -> AnchorLink.isFolder(entry.url())).toList();
    }
}
