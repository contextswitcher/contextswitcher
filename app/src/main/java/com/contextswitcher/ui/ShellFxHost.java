package com.contextswitcher.ui;

import com.contextswitcher.ui.DockLanes.Lane;
import com.dlsc.gemsfx.infocenter.InfoCenterPane;
import com.dlsc.gemsfx.infocenter.InfoCenterView;
import com.techsenger.shellfx.core.DefaultShellContext;
import com.techsenger.shellfx.core.DefaultShellParams;
import com.techsenger.shellfx.core.DefaultShellView;
import com.techsenger.shellfx.core.DefaultShellViewModel;
import com.techsenger.shellfx.core.ShellConfig;
import com.techsenger.shellfx.core.ShellContext;
import com.techsenger.shellfx.core.ShellView;
import com.techsenger.shellfx.core.config.ConfigData;
import com.techsenger.shellfx.core.config.DefaultConfigManager;
import com.techsenger.shellfx.core.settings.AbstractShellSettings;
import com.techsenger.shellfx.core.settings.AppearanceSettings;
import com.techsenger.shellfx.core.settings.DefaultAppearanceSettings;
import com.techsenger.shellfx.core.settings.ShellSettings;
import com.techsenger.shellfx.core.window.AbstractWindowView;
import com.techsenger.shellfx.icons.Fonts;
import com.techsenger.shellfx.icons.IconStylesheetFactory;
import com.techsenger.shellfx.layout.LayoutComponentFactory;
import com.techsenger.shellfx.layout.dockhost.DockHostConfig;
import com.techsenger.shellfx.layout.dockhost.DockHostParams;
import com.techsenger.shellfx.layout.dockhost.DockHostView;
import com.techsenger.shellfx.layout.dockhost.ModelNodeBuilder;
import com.techsenger.shellfx.layout.dockhost.TabDockView;
import com.techsenger.shellfx.material.icon.FontIconView;
import com.techsenger.shellfx.material.slot.MenuBarSlot;
import com.techsenger.shellfx.material.style.Density;
import com.techsenger.shellfx.material.style.Stylesheet;
import com.techsenger.shellfx.material.theme.AtlantaFxTheme;
import com.techsenger.shellfx.material.theme.Theme;
import com.techsenger.shellfx.material.theme.ThemePalette;
import com.techsenger.shellfx.material.theme.ThemePalette16;
import com.techsenger.shellfx.material.theme.ThemePalette32;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.input.MouseEvent;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.HeaderBar;
import javafx.scene.layout.HeaderDragType;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

/// Hosts the main window's panes in a ShellFX shell (MADR 0032) — task list,
/// terminal, notes, switch actions, configuration and queue as dockable tabs, a toolbar above the
/// dock host to show or hide them, the status bar below it. A thin adapter: the
/// panes stay the nodes `MainWindow` builds, with all their behavior; only the
/// container is ShellFX's. The lanes themselves are [DockLanes]; a [ConfigFormPane]
/// (Switch actions, Configuration) can additionally pop out of its tab into a window of its own ([PaneDetacher]).
// [impl->dsn~shell-layout~3]
public final class ShellFxHost {

    /// What [#host] built: the scene ShellFX created on the stage, and how to put
    /// a pane in front. `showConfiguration` answers an explicit request, so it
    /// reopens a closed configuration pane and raises its window when popped
    /// out. `infoCenter` slides notifications about background work in over the
    /// shell's right edge (MADR 0034). `switchPanes(from, to)` remembers which
    /// tabs are in front for the file `from` and brings back those of `to` — the
    /// start layout's for a file not shown before. `show` shows the stage the
    /// way ShellFX does: its first layout is at the stage's size, not at the
    /// content's preferred one — docks keep their pixel width when the window
    /// then shrinks to its size, which squeezed the rightmost one to nothing.
    public record Hosted(Scene scene, Runnable show, Runnable showConfiguration, Runnable showNotes,
            Runnable showQueue, InfoCenterView infoCenter, BiConsumer<String, String> switchPanes) {
    }

    /// What [#host] puts in the shell: the panes `MainWindow` builds, the status
    /// bar below the docks and the app-wide controls for the title bar.
    /// Named rather than positional — six nodes in a row are easy to swap.
    record Panes(Node tasks, Node terminal, Node conversation, Node notes, ConfigFormPane switchActions,
            ConfigFormPane configuration, Node queue, Node statusBar, List<Node> appControls,
            boolean contextsOnly) {

        Panes {
            appControls = List.copyOf(appControls);
        }
    }

    /// The shell wants a slot for its menu bar; nothing registers a menu in it,
    /// and the bar is never built.
    private static final MenuBarSlot<ShellView<?>> MAIN_MENU = new MenuBarSlot<>(ShellView.class, "Main");

    /// The style class every dock carries: `main.css` hides its tabs' × under
    /// it — one click beside a tab title closed a pane by accident, and the tab
    /// context menu still closes one.
    // [impl->dsn~shell-layout~3]
    private static final String DOCK_STYLE = "pane-dock";

    private ShellFxHost() {
    }

    /// ShellFX's Nord of the current lightness, except that its user-agent
    /// stylesheet is the one [Themes#apply] resolved — so ShellFX's own
    /// `setUserAgentStylesheet` installs the app's theme, not Nord over it.
    /// The stylesheet read is live; the lightness is the instance's, so that
    /// ShellFX sees another theme on a light/dark switch and swaps its
    /// per-theme sheets ([#of]).
    ///
    /// It poses as that Nord constant to ShellFX (`name`, `equals`, `hashCode`):
    /// ShellFX adds its per-theme sheets (`material-nord-dark.css`, …) only for a
    /// theme in its own set of constants, named by `name()`. As an enum of its own
    /// it matched none, and without those sheets `-color-bg-extra` was undefined —
    /// every context menu drew no background, and on Windows clicks fell through
    /// the popup to the window behind (field report 2026-09-14).
    // [impl->dsn~theme-select~9]
    private static final class AppTheme implements Theme {
        private static final AppTheme LIGHT = new AppTheme(AtlantaFxTheme.NORD_LIGHT);
        private static final AppTheme DARK = new AppTheme(AtlantaFxTheme.NORD_DARK);

        private final Theme base;

        private AppTheme(Theme base) {
            this.base = base;
        }

        /// The theme of the lightness [Themes#apply] last resolved.
        static AppTheme current() {
            return Themes.isDark() ? DARK : LIGHT;
        }

        private Theme base() {
            return base;
        }

        @Override
        public String name() {
            return base().name();
        }

        @Override
        public boolean equals(@Nullable Object other) {
            return other == this || base().equals(other);
        }

        @Override
        public int hashCode() {
            return base().hashCode();
        }

        @Override
        public String getUserAgentStylesheet() {
            @Nullable String own = Themes.stylesheet();
            return own != null ? own : base().getUserAgentStylesheet();
        }

        @Override
        public int getBorderRadius() {
            return base().getBorderRadius();
        }

        @Override
        public Map<String, Integer> getColorsByName() {
            return base().getColorsByName();
        }

        @Override
        public String getFileName() {
            return base().getFileName();
        }

        @Override
        public ThemePalette32 getHighContrastPalette32() {
            return base().getHighContrastPalette32();
        }

        @Override
        public ThemePalette32 getLowContrastPalette32() {
            return base().getLowContrastPalette32();
        }

        @Override
        public String getName() {
            return base().getName();
        }

        @Override
        public ThemePalette getPalette() {
            return base().getPalette();
        }

        @Override
        public ThemePalette16 getSimplePalette16() {
            return base().getSimplePalette16();
        }

        @Override
        public Map<String, String> getWebStyle(Font font) {
            return base().getWebStyle(font);
        }

        @Override
        public boolean isDark() {
            return base().isDark();
        }
    }

    /// Builds the shell on `stage` (not yet shown). The caller keeps installing
    /// its scene filters and stylesheets on the returned scene, and shows the stage.
    static Hosted host(Application application, Stage stage, Panes panes) {
        var appearance = new DefaultAppearanceSettings(Font.getDefault(),
                Font.font("Monospace", Font.getDefault().getSize()));
        // ShellFX sets the user-agent stylesheet itself: every top-level window
        // hands its theme's URL to Application.setUserAgentStylesheet
        // while it initializes, which runs after the two refreshes below when the
        // FX thread is busy at start — the window then came up in ShellFX's Nord
        // (or JavaFX's Modena where that URL did not load) with Everforest gone
        // (field reports 2026-09-13/14). So the theme it gets *is* ours: Nord of
        // the same lightness for the chrome it styles itself, our stylesheet URL
        // for what it sets on JavaFX. [impl->dsn~theme-select~9]
        appearance.setTheme(AppTheme.current());
        appearance.setDensity(Density.S);
        ShellSettings settings = new AbstractShellSettings() {
            @Override
            public AppearanceSettings getAppearance() {
                return appearance;
            }
        };

        // The configs (window and dock state ShellFX would keep between runs)
        // stay in memory: the app saves its own geometry.
        var context = new DefaultShellContext(settings, new DefaultConfigManager(new ConfigData()),
                application.getHostServices());
        FontIconView.setDefaultIconFamily(Fonts.MATERIAL_DESIGN_ICONS.getFamily());
        var stylesheets = context.getStylesheetRegistry();
        stylesheets.register(IconStylesheetFactory.forDefaultFont(Fonts.MATERIAL_DESIGN_ICONS));
        stylesheets.register(IconStylesheetFactory.forAllModules());
        stylesheets.register(AbstractWindowView.createDefaultStylesheets());
        // The app's own sheet is ShellFX's to place too: on a theme switch it
        // takes its sheets out of the scene and appends them again — behind a
        // main.css the scene only held, whose rules of equal weight then lost.
        URL appSheet = ShellFxHost.class.getResource("main.css");
        if (appSheet != null) {
            stylesheets.register(new Stylesheet(appSheet.toExternalForm()));
        }
        var shellView = new AppShellView(
                new DefaultShellViewModel<>(new DefaultShellParams(new ShellConfig(), context)), context, stage);
        shellView.initialize();
        // The shell binds Stage.title to its own title property; MainWindow sets
        // the title itself (category + live counts), and the shell's header shows
        // the menu bar, not the title — so the stage title goes back to us.
        stage.titleProperty().unbind();
        // The side bars keep their default policy: they appear only while a dock
        // is minimized into them — which, with minimize off (see tidyDocks), is never.
        DockHostView<?> dockHost = LayoutComponentFactory.createDockHost(new DockHostParams(new DockHostConfig()));

        TabDockView<?> left = tabDock(dockHost);
        TabDockView<?> center = tabDock(dockHost);
        TabDockView<?> rightTop = tabDock(dockHost);
        TabDockView<?> rightBottom = tabDock(dockHost);
        var lanes = new DockLanes(shellView, dockHost);
        Lane tasks = lanes.add("Tasks", panes.tasks());
        Lane terminal = lanes.add("Terminal", panes.terminal());
        // [impl->dsn~conversation-pane~5]
        Lane conversation = lanes.add("Conversation", panes.conversation());
        Lane notesLane = lanes.add("Notes", panes.notes());
        Lane switchActions = lanes.add("Switch actions", panes.switchActions().getRoot());
        Lane configuration = lanes.add("Configuration", panes.configuration().getRoot());
        Lane queueLane = lanes.add("Queue", panes.queue());
        lanes.open(tasks, left);
        // Without Claude, terminal and queue start hidden (the panes button
        // still shows them) and the notes take the middle.
        // [impl->dsn~contexts-only~1]
        if (panes.contextsOnly()) {
            lanes.open(notesLane, center);
        } else {
            lanes.open(terminal, center);
            // Behind the terminal: opening a tab selects it.
            lanes.open(conversation, center);
            center.getViewModel().selectTab(0);
            lanes.open(notesLane, rightTop);
        }
        lanes.open(switchActions, rightTop);
        lanes.open(configuration, rightTop);
        if (!panes.contextsOnly()) {
            lanes.open(queueLane, rightBottom);
        }
        rightTop.getViewModel().selectTab(0);
        // Focusing the queue's tab — clicking its header — puts the caret in the
        // add box (QueuePane forwards its root's focus there), as if the user had
        // clicked into it. Only a focus the user gives the tab pane: a tab
        // selected by a drag or a reopen leaves the keyboard where it was.
        queueLane.focusContentOnTabFocus();
        stage.getScene().focusOwnerProperty().addListener((obs, old, owner) -> lanes.focusContent());
        // No main area. ShellFX keeps a main area's pane even when every tab has
        // been dragged out of it (an empty split stays behind), and dragging the
        // dock that sat there by its grip threw (a ClassCastException in
        // DropPositionResolver.validate, ShellFX of 2026-09-09). Without one,
        // every dock is an ordinary tab dock: one that loses its last tab closes
        // and its split collapses, so the tabs share whatever panes are left.
        // The proportions keep the three-lane layout the shell replaced (0.28 /
        // 0.64, notes 0.62 over the queue).
        dockHost.getComposer().applyModel(panes.contextsOnly()
                ? ModelNodeBuilder.root(Orientation.HORIZONTAL, s -> s
                        .area(left, 0.34)
                        .area(center, 0.36)
                        .area(rightTop, 0.30))
                : ModelNodeBuilder.root(Orientation.HORIZONTAL, s -> s
                        .area(left, 0.28)
                        .area(center, 0.36)
                        .group(Orientation.VERTICAL, 0.36, g -> g
                                .area(rightTop, 0.62)
                                .area(rightBottom, 0.38))));
        shellView.getComposer().addWorkspace(dockHost);
        // The info center overlays the workspace: its pane takes the dock host's
        // place in the shell, so a notification slides in over the docks from
        // the right. Not around the scene root — ShellFX casts the parent of its
        // window view to its own WindowPane when it opens a child window, and a
        // root wrapped in an InfoCenterPane threw a ClassCastException there
        // (field report 2026-09-14). [impl->dsn~refresh-progress~2]
        InfoCenterPane infoCenter = wrapInPlace(dockHost.getNode());
        // "transparent" drops GemsFX's grey backdrop behind the notification cards.
        infoCenter.getInfoCenterView().getStyleClass().add("transparent");
        // ShellFX closes a dock that loses its last tab only when the tab leaves
        // through the dock's own removeTab. A tab dragged onto another dock's
        // header is moved by TabPanePro directly in the TabPane, so the emptied
        // dock stays behind as an empty pane. After every drag in the dock host,
        // tidy the docks — on the next pulse, once ShellFX has finished its own
        // drop handling.
        dockHost.getNode().addEventFilter(MouseEvent.MOUSE_RELEASED,
                event -> Platform.runLater(() -> tidyDocks(dockHost)));
        DividerFit.install(dockHost.getNode());
        // The app-wide controls MainWindow hands over (energy saver, browser
        // status, sync groups, update, settings) and the panes button share the title bar
        // with the window buttons — a toolbar row of their own cost a line of
        // height for six icons.
        List<Node> titleBarControls = new ArrayList<>(panes.appControls());
        titleBarControls.add(lanes.panesButton());
        shellView.fillTitleBar(titleBarControls);
        shellView.addBelowWorkspace(panes.statusBar());

        detachable(stage, lanes, configuration, panes.configuration());
        detachable(stage, lanes, switchActions, panes.switchActions());

        // ShellFX set its own Nord stylesheet while initializing; ours (the
        // Everforest recolouring in particular) goes back on top — forced, since
        // JavaFX ignores a re-set of the same Nord URL. MainWindow.show forces it
        // once more when the window is up.
        Themes.markLightness(stage.getScene().getRoot());
        // A live switch in the settings: ShellFX learns of the new lightness
        // and swaps its per-theme sheets (material-nord-light/dark.css, …).
        // The same lightness is the same theme to it, and nothing happens.
        // [impl->dsn~theme-select~9]
        Themes.setOnApplied(() -> {
            appearance.setTheme(AppTheme.current());
            settings.notifyListeners();
        });
        Themes.refresh();
        stage.setWidth(1100);
        stage.setHeight(650);
        // [impl->dsn~richtext-markdown-editor~10]
        List<Lane> startFront = lanes.front();
        Map<String, List<Lane>> frontPerFile = new HashMap<>();
        return new Hosted(stage.getScene(), () -> shellView.getViewModel().setVisible(true),
                () -> lanes.bringToFront(configuration),
                () -> lanes.bringToFront(notesLane), () -> lanes.bringToFront(queueLane),
                infoCenter.getInfoCenterView(), (from, to) -> {
                    frontPerFile.put(from, lanes.front());
                    lanes.select(frontPerFile.getOrDefault(to, startFront));
                });
    }

    /// Makes `scene`, a window of its own beside the shell on `owner`, look
    /// like the shell: ShellFX's stylesheets (core, the theme's variant,
    /// material, icon fonts, and `main.css` after them) as the shell's scene
    /// holds them — bound, so a light/dark switch swaps them here too —, its
    /// compact density, and the lightness mark that gives the text the theme's
    /// colour back ([Themes#markLightness]).
    // [impl->dsn~theme-select~9]
    static void styleLikeShell(Scene scene, Stage owner) {
        @Nullable Scene shell = owner.getScene();
        if (shell != null) {
            Bindings.bindContent(scene.getStylesheets(), shell.getStylesheets());
        }
        scene.getRoot().getStyleClass().add(Density.S.getStyleClass());
        Themes.markLightness(scene.getRoot());
    }

    /// Lets `pane` pop out of `lane`'s tab into a window of its own and back.
    private static void detachable(Stage stage, DockLanes lanes, Lane lane, ConfigFormPane pane) {
        var detacher = new PaneDetacher(stage, lanes, lane, pane.getRoot(), pane::setDetached);
        lane.setDetacher(detacher);
        pane.setOnDetachToggle(detacher::toggle);
    }

    /// Puts `node` into an [InfoCenterPane] that takes its place in its parent —
    /// the shell's workspace slot, whatever container ShellFX keeps it in.
    // [impl->dsn~refresh-progress~2]
    private static InfoCenterPane wrapInPlace(Node node) {
        Parent parent = node.getParent();
        InfoCenterPane wrapper = new InfoCenterPane();
        switch (parent) {
            case BorderPane border when border.getCenter() == node -> {
                border.setCenter(null);
                wrapper.setContent(node);
                border.setCenter(wrapper);
            }
            case Pane pane -> {
                // The grow constraint lives on the child: without it the shell's
                // VBox gives the wrapper its preferred height only, and a
                // maximized window showed the panes over a black bottom.
                VBox.setVgrow(wrapper, VBox.getVgrow(node));
                HBox.setHgrow(wrapper, HBox.getHgrow(node));
                int index = pane.getChildren().indexOf(node);
                pane.getChildren().remove(index);
                wrapper.setContent(node);
                pane.getChildren().add(index, wrapper);
            }
            default -> throw new IllegalStateException(
                    "Workspace parent is " + (parent == null ? "null" : parent.getClass().getName()));
        }
        return wrapper;
    }

    /// Keeps every dock in the layout to the shared-pane model (see the filter in
    /// [#host]): no dock grip and no minimize button — also on the docks ShellFX
    /// creates itself when a tab is dropped, which come with both — and no dock
    /// that holds no tab. Minimized docks park their tabs (areTabsDetached) and
    /// would be left alone; ShellFX's drop placeholder is an empty dock too, but
    /// out of the scene by then.
    ///
    /// Minimize is dropped rather than fixed: ShellFX minimizes whole docks only
    /// (every tab in it goes to the side bar, which read as the wrong tab going
    /// along), and has no public per-tab minimize to build one on. Hiding a single
    /// lane is the toolbar's lanes menu instead.
    private static void tidyDocks(DockHostView<?> dockHost) {
        for (Object child : List.copyOf(dockHost.getComposer().getChildren())) {
            if (!(child instanceof TabDockView<?> dock)) {
                continue;
            }
            dock.getViewModel().setMinimizable(false);
            dock.getViewModel().setDraggable(false);
            // The docks ShellFX creates on a drop come without it.
            if (!dock.getNode().getStyleClass().contains(DOCK_STYLE)) {
                dock.getNode().getStyleClass().add(DOCK_STYLE);
            }
            if (dock.getNode().getTabs().isEmpty()
                    && !dock.getComposer().areTabsDetached()
                    && isAttached(dock)) {
                Logger.debug("Closing empty dock {}", dock);
                dockHost.getComposer().closeTabDock(dock);
            }
        }
    }

    /// A new dock in the shared-pane model's shape (see [#tidyDocks]).
    static TabDockView<?> tabDock(DockHostView<?> dockHost) {
        var dock = dockHost.getComposer().createTabDock();
        // No minimize either: whole-dock only in ShellFX (see tidyDocks).
        dock.getViewModel().setMinimizable(false);
        // No dock grip: the docks ShellFX creates on a tab drop come without one,
        // so a grip on the initial docks only looked like a stray handle that
        // vanished as soon as a tab moved. Tabs stay draggable, which is all the
        // shared-pane layout needs.
        dock.getViewModel().setDraggable(false);
        dock.getNode().getStyleClass().add(DOCK_STYLE);
        return dock;
    }

    static boolean isAttached(TabDockView<?> dock) {
        return dock.getNode().getScene() != null;
    }

    /// The shell's window view: ShellFX's default, with a title bar that takes
    /// the app's controls and room below the workspace for the status bar.
    private static final class AppShellView extends DefaultShellView<DefaultShellViewModel<?>> {

        AppShellView(DefaultShellViewModel<?> viewModel, ShellContext context, Stage stage) {
            super(viewModel, context, stage, MAIN_MENU);
        }

        /// Fills ShellFX's title bar — a JavaFX `HeaderBar`, the window being an
        /// `EXTENDED` stage: the app icon and the stage's title at the left,
        /// where the OS frame showed them, and `controls` at the right, before
        /// the window buttons. The OS frame drew the icon; an extended stage
        /// has none, so it is ours to draw. [impl->dsn~app-icon~6]
        void fillTitleBar(List<Node> controls) {
            Stage stage = getWindow();
            var title = new Label();
            title.textProperty().bind(stage.titleProperty());
            title.setMinWidth(0);
            var icon = new ImageView(AppIcon.image(16));
            HBox.setMargin(icon, new Insets(0, 8, 0, 8));
            getLeftBox().getChildren().addAll(icon, title);
            // A header bar drags the window by its own area only, not by its
            // children: the title text has to be grabbable like the bar.
            HeaderBar.setDragType(getLeftBox(), HeaderDragType.DRAGGABLE_SUBTREE);
            List<Node> right = getRightBox().getChildren();
            right.add(0, new Separator(Orientation.VERTICAL));
            right.addAll(0, controls);
            // ShellFX's close button asks its view model directly; a close request
            // instead, as the OS frame's × sent one, so that CloseConfirmation's
            // filter is asked first. ShellFX's own onCloseRequest then closes.
            getCloseButton().setOnAction(event ->
                    stage.fireEvent(new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST)));
        }

        void addBelowWorkspace(Node node) {
            getContentBox().getChildren().add(node);
        }
    }
}
