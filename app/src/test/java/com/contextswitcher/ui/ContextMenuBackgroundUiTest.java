package com.contextswitcher.ui;

import java.util.List;
import java.util.Optional;

import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.layout.Background;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.stage.Window;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static org.assertj.core.api.Assertions.assertThat;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;

/// A menu popup in the shell paints a background. Field report 2026-09-14: the
/// add menu of the time showed its items over the window behind, and on Windows clicks fell
/// through it — ShellFX's `.window-box .context-menu` fill needs a colour only
/// its per-theme sheet defines, which it did not add for the app's theme.
// [utest->dsn~theme-select~10]
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class ContextMenuBackgroundUiTest {

    @Test
    void menuPopupHasBackground() {
        MenuButton more = awaitPresent(() -> FX_ROBOT.selectNodes(MenuButton.class).fromAll()
                .filter(button -> button.getTooltip() != null
                        && "More list actions".equals(button.getTooltip().getText()))
                .findFirst(), "the ⋮ menu button");
        Platform.runLater(more::show);

        awaitPresent(() -> Window.getWindows().stream()
                .filter(window -> window.getScene() != null)
                .flatMap(window -> window.getScene().getRoot().lookupAll(".context-menu").stream())
                .map(Region.class::cast)
                .filter(menu -> {
                    Background background = menu.getBackground();
                    return background != null && !background.getFills().isEmpty();
                })
                .findFirst(), "a context menu popup with a background fill");
        Platform.runLater(more::hide);
    }

    /// Text is drawn in the theme's foreground, not in the softened Nord grey
    /// ShellFX's per-theme sheet sets on the root since its build of 2026-12-11.
    @Test
    void textKeepsTheThemesForeground() {
        Label label = awaitPresent(() -> FX_ROBOT.selectNodes(Label.class).fromAll()
                .filter(candidate -> candidate.getStyleClass().equals(List.of("label"))
                        && candidate.getScene() != null
                        && candidate.getScene().getRoot().getStyleClass().contains("window"))
                .findFirst(), "a plain label in the shell window");
        assertThat(label.getTextFill()).isNotIn(Color.web("#3a404b"), Color.web("#e1e4e9"));
    }

    /// A live light/dark switch reaches ShellFX: its per-theme sheets are those
    /// of the new lightness, and `main.css` still comes after them.
    @Test
    void shellFollowsALiveLightnessSwitch() {
        Label label = awaitPresent(() -> FX_ROBOT.selectNodes(Label.class).fromAll()
                .filter(candidate -> candidate.getScene() != null
                        && candidate.getScene().getRoot().getStyleClass().contains("window"))
                .findFirst(), "a label in the shell window");
        boolean toDark = !Themes.isDark();
        Platform.runLater(() -> Themes.apply(toDark ? "dark" : "light"));

        String now = toDark ? "-nord-dark.css" : "-nord-light.css";
        String before = toDark ? "-nord-light.css" : "-nord-dark.css";
        awaitPresent(() -> Optional.of(List.copyOf(label.getScene().getStylesheets()))
                .filter(sheets -> sheets.stream().anyMatch(sheet -> sheet.endsWith("material" + now))
                        && sheets.stream().noneMatch(sheet -> sheet.endsWith(before))
                        && sheets.getLast().endsWith("/main.css")),
                "ShellFX's sheets of the new lightness, main.css last");
    }

    /// A dialog of the main window takes its stylesheets — ShellFX's among them
    /// — from its owner, and still draws text in the theme's foreground
    /// (Oliver's *Add task* screenshot, 2026-12-11).
    @Test
    void dialogTextKeepsTheThemesForeground() {
        Window owner = awaitPresent(() -> FX_ROBOT.selectNodes(Label.class).fromAll()
                .filter(candidate -> candidate.getScene() != null
                        && candidate.getScene().getRoot().getStyleClass().contains("window"))
                .findFirst(), "a label in the shell window").getScene().getWindow();
        Label content = new Label("Text in a dialog");
        Platform.runLater(() -> Alerts.withContent(owner, Alert.AlertType.INFORMATION, content).show());
        awaitPresent(() -> Optional.ofNullable(content.getScene())
                .filter(scene -> scene.getWindow() != null && scene.getWindow().isShowing()
                        && scene.getStylesheets().stream().anyMatch(sheet -> sheet.endsWith("/material.css"))),
                "the dialog on screen with its owner's sheets");
        Platform.runLater(content::applyCss);
        awaitPresent(() -> Optional.of(content.getTextFill())
                .filter(fill -> !fill.equals(Color.web("#3a404b")) && !fill.equals(Color.web("#e1e4e9"))
                        && content.getScene().getRoot().getStyleClass().stream()
                                .anyMatch(style -> style.startsWith("theme-"))),
                "the dialog's text in the theme's foreground");
        Platform.runLater(() -> content.getScene().getWindow().hide());
    }
}
