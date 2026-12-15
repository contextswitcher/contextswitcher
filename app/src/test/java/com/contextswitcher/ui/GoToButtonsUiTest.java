package com.contextswitcher.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import com.contextswitcher.tasks.FrontmatterCatalog;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;
import static org.assertj.core.api.Assertions.assertThat;

/// The go-to buttons of *OneNote*, *Local folders* and *Claude directory*
/// open what a switch would (a directory in the file manager), and their
/// go-to and copy buttons stand in the same columns.
// [utest->dsn~task-field-form~10]
@Tag("ui")
@TestFxApplication(GoToButtonsUiTest.TestApp.class)
class GoToButtonsUiTest {

    private static final String NOTE = "onenote:https://example.org/n.one#p";
    private static final String FILE = "---\nnote: https://onedrive.live.com/view.aspx?resid=1&end " + NOTE + "\nfolders:\n  - /data/p\nclaude:\n  cwd: /data/c\n---\n";
    private static final List<String> LINKS = new ArrayList<>();
    private static final List<String> FOLDERS = new ArrayList<>();

    public static class TestApp extends Application {

        @Override
        public void start(Stage stage) {
            ConfigForm form = new ConfigForm(FrontmatterCatalog.TASK.stream()
                    .filter(field -> List.of("note", "directories", "claude.cwd").contains(field.key())).toList(),
                    FILE, List.of(), List.of(), () -> CompletableFuture.completedFuture(List.of()),
                    new BrowserUrlActions() {
                        @Override
                        public void open(String line) {
                        }

                        @Override
                        public void pageTitle(String url, Consumer<String> answer) {
                        }

                        @Override
                        public boolean hasTabGroup() {
                            return true;
                        }

                        @Override
                        public void openWindow(List<String> lines, Runnable done) {
                            done.run();
                        }

                        @Override
                        public void inTabOrder(List<String> lines, Consumer<List<String>> answer) {
                        }

                        @Override
                        public void openLink(String url) {
                            LINKS.add(url);
                        }

                        @Override
                        public void openFolder(String path, Runnable done) {
                            FOLDERS.add(path);
                            done.run();
                        }
                    }, () -> { });
            stage.setScene(new Scene(new javafx.scene.layout.VBox(form.render()), 600, 500));
            stage.show();
        }
    }

    @Test
    void goToOpensAsASwitchAndTheColumnsLineUp() {
        Button noteGo = lookup("#field-note-go");
        Button noteCopy = lookup("#field-note-copy");
        HBox folderRow = (HBox) lookup("#field-directories-0").getParent();
        Button folderGo = (Button) folderRow.getChildren().get(1);
        Button folderCopy = (Button) folderRow.getChildren().get(2);

        FX_ROBOT.mouse().moveTo(noteGo).click();
        FX_ROBOT.mouse().moveTo(folderGo).click();
        Button cwdGo = lookup("#field-claude-cwd-go");
        FX_ROBOT.mouse().moveTo(cwdGo).click();
        waitForFx();
        assertThat(LINKS).containsExactly(NOTE);
        assertThat(FOLDERS).containsExactly("/data/p", "/data/c");
        assertThat(sceneX(cwdGo)).isEqualTo(sceneX(noteGo));

        assertThat(sceneX(folderGo)).isEqualTo(sceneX(noteGo));
        assertThat(sceneX(folderCopy)).isEqualTo(sceneX(noteCopy));
    }

    private static <T extends Node> T lookup(String selector) {
        @SuppressWarnings("unchecked")
        T node = (T) FX_ROBOT.selectNodes(Node.class).fromAll()
                .filter(n -> selector.substring(1).equals(n.getId())).findFirst().orElseThrow();
        return node;
    }

    private static double sceneX(Node node) {
        Bounds bounds = node.localToScene(node.getBoundsInLocal());
        return bounds.getMinX();
    }

    private static void waitForFx() {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Platform.runLater(() -> done.complete(null));
        done.join();
    }
}
