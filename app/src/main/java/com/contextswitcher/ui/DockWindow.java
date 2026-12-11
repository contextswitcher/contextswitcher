package com.contextswitcher.ui;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

import atlantafx.base.theme.Styles;

import com.contextswitcher.extension.ExtensionProtocol.TabWindow;
import com.contextswitcher.local.LocalCommandRunner;
import com.contextswitcher.local.OpenWindows;
import com.contextswitcher.tasks.FrontmatterCatalog;
import com.contextswitcher.tasks.FrontmatterCatalog.Type;
import com.contextswitcher.tasks.Task;
import com.contextswitcher.ui.DockThings.Group;
import com.contextswitcher.ui.DockThings.Thing;

import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;

import org.jspecify.annotations.Nullable;

import tools.maran.svg.materialdesign.MDIInterface;

/// The **docked window**: a narrow, always-on-top window at the right edge
/// of the screen, for working with the main window out of sight — like
/// OneNote's *Dock to Desktop*.
///
/// Top: the category in view (a click opens the go-to-category popup), the
/// task in view (a click offers the category's tasks, the play button
/// switches to it), and what the task opens, grouped by application
/// ([DockThings#groups]). A thing is clicked to open it alone, dragged to
/// reorder it, removed with the trash can its row shows on hover; whatever is
/// dropped on a group — a link, a file, a folder, a row of the list below —
/// is added to that application.
///
/// Bottom, under a divider: the browser tabs and open windows no task lists,
/// by application, to be dragged up.
///
/// The pin beside the category makes the window keep its strip of the screen
/// to itself ([Host#reserve]); unpinned it lies on top of what is there.
///
/// The window owns no state but the pin: every row is rebuilt from the [Host].
// [impl->dsn~docked-window~1]
// [impl->dsn~docked-window-pin~1]
// [impl->dsn~docked-window-unassigned~1]
final class DockWindow {

    /// Wide enough for the go-to-category popup, narrow enough to sit beside
    /// the work.
    static final double WIDTH = 320;

    /// The stage's title, by which the strip is reserved for it.
    static final String TITLE = "ContextSwitcher dock";

    /// Whether the window keeps its strip of the screen to itself.
    private static final String PINNED = "dockWindowPinned";

    /// The mouse entering the window refreshes the lower list, this often at most.
    private static final long REFRESH_MILLIS = 10_000;

    /// What [MainWindow] does for the docked window.
    interface Host {

        /// The category in view; empty for none.
        String category();

        /// The task in view; null on a category header or nothing.
        @Nullable Task task();

        /// The task's file, or the category's config while no task is in
        /// view; null when there is none.
        @Nullable String content();

        /// Whether [#content] is a category's config.
        boolean categoryFile();

        /// Replaces [#content] and saves it.
        void save(String updated);

        /// Opens the go-to-category popup over `anchor`.
        void goToCategory(Node anchor);

        /// The tasks of `category` that are not done.
        List<Task> tasksOf(String category);

        void selectTask(String id);

        /// The play of the task in view, or of the category.
        void switchTo();

        /// Opens `thing` alone.
        void open(Group group, Thing thing);

        /// Asks for the tabs and windows no task lists; answers on the FX thread.
        void unassigned(Consumer<Unassigned> answer);

        /// Brings up the browser tab showing `url`.
        void focusTab(String url);

        /// Brings up the open window whose title contains `titlePart`, on its
        /// own virtual desktop.
        void focusWindow(String titlePart);

        void message(String text);

        /// Reserves the window's strip of the screen, so that other windows
        /// end beside it, or gives the strip back.
        void reserve(boolean on);
    }

    /// The lower list's content: the browser windows with their unlisted
    /// tabs, and the other open windows.
    record Unassigned(List<TabWindow> tabs, List<OpenWindows.Entry> windows) {
    }

    /// A row of the lower list on its way up: a `url — title` line, or a
    /// window's title.
    private record Loose(String value, boolean window) {
    }

    private final Host host;
    private final Stage stage = new Stage();
    private final Button category = new Button();
    private final ToggleButton pin = MainWindow.iconToggle(MDIInterface.PIN,
            "Keep this strip of the screen free: other windows end beside the docked window");
    private final MenuButton task = new MenuButton();
    private final VBox groups = new VBox(2);
    private final VBox loose = new VBox(2);
    private final Button refresh = MainWindow.iconButton(MDIInterface.RELOAD, "Read the open tabs and windows again");
    private final TextField looseFilter = new TextField();
    /// The last answer of [Host#unassigned], filtered anew on every keystroke.
    private Unassigned found = new Unassigned(List.of(), List.of());
    /// The row being dragged, a [Thing] or a [Loose]; null for a drag from
    /// outside the app.
    private @Nullable Object dragged;
    private long refreshedAt;

    /// `onClosed` runs when the user closes the window by its own button.
    DockWindow(Stage owner, Host host, Runnable onClosed) {
        this.host = host;
        category.setId("dock-category");
        category.getStyleClass().addAll(Styles.SMALL, Styles.FLAT, Styles.TEXT_BOLD);
        category.setTooltip(new Tooltip("Go to category… (recent first)"));
        category.setOnAction(event -> host.goToCategory(category));
        task.setId("dock-task");
        task.getStyleClass().addAll(Styles.SMALL, Styles.FLAT);
        task.setTooltip(new Tooltip("Another task of this category"));
        task.setOnShowing(event -> fillTasks());
        Button play = MainWindow.iconButton(MDIInterface.PLAY, "Switch — run every switch action");
        play.setId("dock-play");
        play.setOnAction(event -> host.switchTo());
        for (Region wide : List.of(category, task)) {
            wide.setMaxWidth(Double.MAX_VALUE);
            wide.setMinWidth(0);
            ((javafx.scene.control.Labeled) wide).setAlignment(Pos.BASELINE_LEFT);
        }
        HBox.setHgrow(task, Priority.ALWAYS);
        HBox taskRow = new HBox(task, play);
        taskRow.setAlignment(Pos.CENTER_LEFT);
        Preferences preferences = Preferences.userNodeForPackage(DockWindow.class);
        pin.setId("dock-pin");
        // Only Windows has a strip to reserve.
        pin.setVisible(LocalCommandRunner.onWindows());
        pin.setManaged(pin.isVisible());
        pin.setSelected(preferences.getBoolean(PINNED, false));
        pin.selectedProperty().addListener((obs, was, pinned) -> {
            preferences.putBoolean(PINNED, pinned);
            if (stage.isShowing()) {
                host.reserve(pinned);
            }
        });
        HBox.setHgrow(category, Priority.ALWAYS);
        HBox categoryRow = new HBox(category, pin);
        categoryRow.setAlignment(Pos.CENTER_LEFT);

        groups.setId("dock-groups");
        groups.setPadding(new Insets(4));
        // A drop beside every group goes where its shape says.
        acceptDrops(groups, null);
        VBox top = new VBox(categoryRow, taskRow, scroll(groups));

        Label looseTitle = new Label("In no task");
        looseTitle.getStyleClass().add(Styles.TEXT_CAPTION);
        looseTitle.setTooltip(new Tooltip("Browser tabs and windows no task lists — drag one onto an application above"));
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        refresh.setId("dock-refresh");
        refresh.setOnAction(event -> refreshUnassigned());
        HBox looseBar = new HBox(looseTitle, gap, refresh);
        looseBar.setAlignment(Pos.CENTER_LEFT);
        looseBar.setPadding(new Insets(0, 0, 0, 8));
        // [impl->dsn~docked-window-unassigned~1]
        looseFilter.setId("dock-loose-filter");
        looseFilter.setPromptText("Filter");
        looseFilter.getStyleClass().add(Styles.SMALL);
        looseFilter.textProperty().addListener((obs, old, now) -> showUnassigned(found));
        looseFilter.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE && !looseFilter.getText().isEmpty()) {
                looseFilter.clear();
                event.consume();
            }
        });
        VBox.setMargin(looseFilter, new Insets(2, 4, 0, 8));
        loose.setId("dock-loose");
        loose.setPadding(new Insets(4));
        VBox bottom = new VBox(looseBar, looseFilter, scroll(loose));

        SplitPane split = new SplitPane(top, bottom);
        split.setOrientation(Orientation.VERTICAL);
        split.setDividerPositions(0.6);
        split.getStyleClass().add("dock-window");
        split.setOnMouseEntered(event -> {
            if (System.currentTimeMillis() - refreshedAt > REFRESH_MILLIS) {
                refreshUnassigned();
            }
        });

        stage.setTitle(TITLE);
        stage.getIcons().setAll(owner.getIcons());
        stage.setAlwaysOnTop(true);
        Scene scene = new Scene(split);
        // The main window's compact density, not AtlantaFX's roomier default.
        ShellFxHost.styleLikeShell(scene, owner);
        stage.setScene(scene);
        // ponytail: always the right edge of the main window's screen; a
        // remembered edge once somebody wants the left one.
        Rectangle2D area = Screen.getScreensForRectangle(owner.getX(), owner.getY(), owner.getWidth(),
                owner.getHeight()).stream().findFirst().orElse(Screen.getPrimary()).getVisualBounds();
        stage.setWidth(WIDTH);
        stage.setHeight(area.getHeight());
        stage.setX(area.getMaxX() - WIDTH);
        stage.setY(area.getMinY());
        stage.setOnShown(event -> {
            refresh();
            refreshUnassigned();
            if (pin.isSelected()) {
                host.reserve(true);
            }
        });
        // The native window is gone by now; the strip goes by its handle.
        stage.setOnHidden(event -> {
            if (pin.isSelected()) {
                host.reserve(false);
            }
        });
        stage.setOnCloseRequest(event -> onClosed.run());
    }

    private static ScrollPane scroll(Node content) {
        ScrollPane pane = new ScrollPane(content);
        pane.setFitToWidth(true);
        pane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(pane, Priority.ALWAYS);
        return pane;
    }

    boolean isShowing() {
        return stage.isShowing();
    }

    void show() {
        stage.show();
        stage.toFront();
    }

    void hide() {
        stage.hide();
    }

    /// Rebuilds the upper half from the [Host]; a no-op while hidden.
    void refresh() {
        if (!stage.isShowing()) {
            return;
        }
        String name = host.category();
        category.setText(name.isEmpty() ? "(no category)" : name);
        Task current = host.task();
        task.setText(current != null ? current.title() : name.isEmpty() ? "(no task)" : "(the category itself)");
        String content = host.content();
        groups.getChildren().clear();
        if (content == null) {
            groups.getChildren().add(hint(current == null && name.isEmpty()
                    ? "Select a task." : "This category has no configuration file yet."));
            return;
        }
        List<Group> all = DockThings.groups(content, host.categoryFile());
        for (Group group : all) {
            groups.getChildren().add(groupBox(group));
        }
    }

    private void fillTasks() {
        Task current = host.task();
        List<MenuItem> items = host.tasksOf(host.category()).stream().map(other -> {
            MenuItem item = new MenuItem(other.title());
            item.setMnemonicParsing(false);
            item.setDisable(current != null && current.id().equals(other.id()));
            item.setOnAction(event -> host.selectTask(other.id()));
            return item;
        }).toList();
        if (items.isEmpty()) {
            MenuItem none = new MenuItem("No tasks in this category");
            none.setDisable(true);
            items = List.of(none);
        }
        task.getItems().setAll(items);
    }

    /// An application's header and the rows of its things; the whole box
    /// takes drops.
    private Node groupBox(Group group) {
        Label title = new Label(group.title());
        title.getStyleClass().add(Styles.TEXT_CAPTION);
        if (group.things().isEmpty()) {
            title.getStyleClass().add(Styles.TEXT_MUTED);
        }
        VBox box = new VBox(title);
        box.setId("dock-group-" + group.title().replace(' ', '-'));
        box.getStyleClass().add("dock-group");
        for (Thing thing : group.things()) {
            box.getChildren().add(thingRow(group, thing));
        }
        acceptDrops(box, group);
        return box;
    }

    private Node thingRow(Group group, Thing thing) {
        Label label = new Label(thing.label());
        label.setTooltip(new Tooltip(thing.line()));
        label.setMaxWidth(Double.MAX_VALUE);
        label.setMinWidth(0);
        HBox.setHgrow(label, Priority.ALWAYS);
        Button delete = MainWindow.iconButton(MDIInterface.TRASH_CAN_OUTLINE, "Remove from " + group.title());
        HBox row = new HBox(label, delete);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().addAll("dock-thing", "dock-thing-" + thing.field().controlId());
        row.setCursor(Cursor.HAND);
        // Stays managed, so the label does not jump on hover.
        delete.visibleProperty().bind(row.hoverProperty());
        delete.setOnAction(event -> save(DockThings.remove(content(), group, thing)));
        row.setOnMouseClicked(event -> {
            if (event.isStillSincePress()) {
                host.open(group, thing);
            }
        });
        row.setOnDragDetected(event -> {
            Dragboard board = row.startDragAndDrop(TransferMode.COPY_OR_MOVE);
            ClipboardContent content = new ClipboardContent();
            // What another application takes: the address, the path, the text.
            content.putString(thing.field().key().equals("browser.urls")
                    ? ConfigForm.urlEntry(thing.line()).url() : thing.line());
            board.setContent(content);
            dragged = thing;
            event.consume();
        });
        row.setOnDragDone(event -> dragged = null);
        // A line dragged over another line of its list lands in front of it.
        row.setOnDragOver(event -> {
            if (reorders(thing)) {
                event.acceptTransferModes(TransferMode.MOVE);
                event.consume();
            }
        });
        row.setOnDragDropped(event -> {
            if (reorders(thing) && dragged instanceof Thing moved) {
                save(DockThings.move(content(), group, moved, thing));
                event.setDropCompleted(true);
                event.consume();
            }
        });
        return row;
    }

    private boolean reorders(Thing target) {
        return dragged instanceof Thing moved && !moved.equals(target) && moved.field().equals(target.field())
                && moved.field().type() == Type.LIST;
    }

    /// `target` (null: the space beside the groups) takes whatever is
    /// dropped: a row of its own list moves to the end, a window from below
    /// goes to *Other windows*, anything else to the group itself when it
    /// fits and else to the group its shape names.
    private void acceptDrops(Region region, @Nullable Group target) {
        region.setOnDragOver(event -> {
            if (dragged != null || !dropped(event.getDragboard()).isEmpty()) {
                event.acceptTransferModes(TransferMode.COPY_OR_MOVE);
                region.getStyleClass().remove("dock-drop");
                region.getStyleClass().add("dock-drop");
                event.consume();
            }
        });
        region.setOnDragExited(event -> region.getStyleClass().remove("dock-drop"));
        region.setOnDragDropped(event -> {
            event.setDropCompleted(drop(target, dropped(event.getDragboard())));
            event.consume();
        });
    }

    /// Adds `values` — what the dragboard carries; the row being dragged wins
    /// over them — to `target`, or where their shape says.
    boolean drop(@Nullable Group target, List<String> fromOutside) {
        String before = host.content();
        if (before == null) {
            host.message("Nothing to add to: select a task first.");
            return false;
        }
        List<Group> all = DockThings.groups(before, host.categoryFile());
        if (dragged instanceof Thing moved && target != null && target.things().contains(moved)) {
            save(DockThings.move(before, target, moved, null));
            return true;
        }
        List<String> values = dragged instanceof Loose row ? List.of(row.value())
                : dragged instanceof Thing thing ? List.of(thing.line())
                : fromOutside;
        String content = before;
        for (String value : values) {
            Group group = dragged instanceof Loose row && row.window()
                    ? all.stream().filter(other -> other.title().equals(DockThings.OTHER_WINDOWS)).findFirst().orElse(null)
                    : target != null && DockThings.accepts(target, value) ? target : DockThings.route(all, value);
            if (group != null) {
                // Each add reads the groups afresh: two values may go into one list.
                Group now = DockThings.groups(content, host.categoryFile()).stream()
                        .filter(other -> other.title().equals(group.title())).findFirst().orElse(group);
                content = DockThings.add(content, now, value);
            }
        }
        if (content.equals(before)) {
            host.message(values.isEmpty() ? "Nothing to add." : "Not added: already listed, or nothing takes it.");
            return false;
        }
        save(content);
        // A tab or window that now belongs to the task leaves the lower list.
        refreshUnassigned();
        return true;
    }

    /// What a drag from another application carries: files as their paths, a
    /// link as its address, text line by line.
    private static List<String> dropped(Dragboard board) {
        if (board.hasFiles()) {
            return board.getFiles().stream().map(File::getAbsolutePath).toList();
        }
        if (board.hasUrl()) {
            return List.of(board.getUrl());
        }
        if (board.hasString()) {
            return board.getString().lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
        }
        return List.of();
    }

    private String content() {
        String content = host.content();
        return content == null ? "" : content;
    }

    private void save(String updated) {
        if (!updated.equals(host.content())) {
            host.save(updated);
        }
        refresh();
    }

    /// Reads the tabs and windows no task lists; the button is disabled for
    /// the round-trip.
    void refreshUnassigned() {
        if (!stage.isShowing() || refresh.isDisabled()) {
            return;
        }
        refreshedAt = System.currentTimeMillis();
        refresh.setDisable(true);
        host.unassigned(found -> {
            refresh.setDisable(false);
            showUnassigned(found);
        });
    }

    /// Tabs under their browser window, windows under their application;
    /// with text in the filter only the rows it matches ([DockThings#matches]),
    /// and only the captions left with a row.
    void showUnassigned(Unassigned found) {
        this.found = found;
        String query = looseFilter.getText();
        loose.getChildren().clear();
        boolean browserShown = false;
        for (TabWindow window : found.tabs()) {
            String windowTitle = window.title().isBlank() ? "Window" : window.title();
            boolean windowShown = false;
            for (int i = 0; i < window.urls().size(); i++) {
                String url = window.urls().get(i);
                String title = window.titles().get(i);
                if (!DockThings.matches(query, title, url, windowTitle)) {
                    continue;
                }
                if (!browserShown) {
                    loose.getChildren().add(caption("Browser", Styles.TEXT_BOLD));
                    browserShown = true;
                }
                if (!windowShown) {
                    loose.getChildren().add(caption(windowTitle, Styles.TEXT_MUTED));
                    windowShown = true;
                }
                Node row = looseRow(title.isBlank() ? url : title, url,
                        new Loose(title.isBlank() ? url : url + FrontmatterCatalog.URL_TITLE_SEPARATOR + title, false));
                row.setCursor(Cursor.HAND);
                row.setOnMouseClicked(event -> {
                    if (event.isStillSincePress()) {
                        host.focusTab(url);
                    }
                });
                loose.getChildren().add(row);
            }
        }
        Map<String, List<OpenWindows.Entry>> byApp = new LinkedHashMap<>();
        found.windows().forEach(window ->
                byApp.computeIfAbsent(window.app(), app -> new java.util.ArrayList<>()).add(window));
        byApp.forEach((app, all) -> {
            List<OpenWindows.Entry> windows = all.stream()
                    .filter(window -> DockThings.matches(query, window.title(), app)).toList();
            if (windows.isEmpty()) {
                return;
            }
            loose.getChildren().add(caption(app, Styles.TEXT_BOLD));
            windows.forEach(window -> {
                Node row = looseRow(window.title(), window.title(), new Loose(window.title(), true));
                row.setCursor(Cursor.HAND);
                row.setOnMouseClicked(event -> {
                    if (event.isStillSincePress()) {
                        host.focusWindow(window.title());
                    }
                });
                loose.getChildren().add(row);
            });
        });
        if (loose.getChildren().isEmpty()) {
            loose.getChildren().add(hint(query.isBlank() ? "Every open tab and window belongs to a task."
                    : "Nothing open of no task matches \"" + query.strip() + "\"."));
        }
    }

    /// A line of explanation; wraps instead of being cut off.
    private static Label hint(String text) {
        Label label = new Label(text);
        label.getStyleClass().add(Styles.TEXT_MUTED);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private static Label caption(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().addAll(Styles.TEXT_CAPTION, style);
        label.setMinWidth(0);
        return label;
    }

    private Node looseRow(String text, String tooltip, Loose payload) {
        Label label = new Label(text);
        label.setTooltip(new Tooltip(tooltip));
        label.setMaxWidth(Double.MAX_VALUE);
        label.setMinWidth(0);
        HBox row = new HBox(label);
        row.getStyleClass().addAll("dock-thing", "dock-loose-row");
        row.setOnDragDetected(event -> {
            Dragboard board = row.startDragAndDrop(TransferMode.COPY);
            ClipboardContent content = new ClipboardContent();
            content.putString(tooltip);
            board.setContent(content);
            dragged = payload;
            event.consume();
        });
        row.setOnDragDone(event -> dragged = null);
        return row;
    }
}
