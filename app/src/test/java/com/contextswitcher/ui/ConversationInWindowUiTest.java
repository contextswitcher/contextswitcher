package com.contextswitcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Labeled;
import javafx.scene.layout.Region;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.jabref.chatpane.ChatMessage;
import org.jabref.chatpane.ChatPane;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;
import static org.assertj.core.api.Assertions.assertThat;

/// The Conversation lane inside the real main window: ShellFX's density
/// stylesheet fixes every list cell at 1.8em there, which left each bubble
/// one line tall with its text running over the neighbours (Oliver's
/// screenshots, 2026-11-28) — invisible to a test of the pane on its own.
// [utest->dsn~conversation-pane~5]
@Tag("ui")
@TestFxApplication(ConversationInWindowUiTest.App.class)
class ConversationInWindowUiTest {

    public static class App extends UiTestSupport.TestApp {
        @Override
        protected void seedTasks(Path tasksDir) throws Exception {
            Files.writeString(tasksDir.resolve("conv.md"), "---\ntitle: conv\nstatus: active\n---\nnotes\n");
        }
    }

    @Test
    void bubblesAreAsTallAsTheirText() throws Exception {
        Node header = UiTestSupport.awaitPresent(
                () -> FX_ROBOT.selectNodes(Labeled.class).fromAll()
                        .filter(label -> label.getStyleClass().contains("tab-label")
                                && "Conversation".equals(label.getText()))
                        .<Node>map(label -> label).findFirst(), "the Conversation tab header");
        FX_ROBOT.mouse().moveTo(header).click();
        ChatPane chat = UiTestSupport.awaitPresent(
                () -> FX_ROBOT.selectNodes(ChatPane.class).fromAll().findFirst(), "the chat pane");
        String longText = "A reply long enough to wrap over several lines in a lane this narrow, "
                + "so that a cell of one fixed line height cannot hold it.\n\n- one\n- two\n- three";
        onFx(() -> chat.getMessages().setAll(
                new ChatMessage(ConversationPane.YOU, longText, Instant.now(), ChatMessage.Direction.OUTGOING),
                new ChatMessage(ConversationPane.CLAUDE, longText, Instant.now(), ChatMessage.Direction.INCOMING)));
        Thread.sleep(500);

        List<String> cut = new ArrayList<>();
        onFx(() -> {
            for (Node body : chat.lookupAll(".message-body")) {
                Region region = (Region) body;
                if (region.getHeight() + 1 < region.prefHeight(region.getWidth())) {
                    cut.add(region.getHeight() + " of " + region.prefHeight(region.getWidth()));
                }
            }
        });
        assertThat(chat.lookupAll(".message-body")).hasSize(2);
        assertThat(cut).as("bubble bodies shorter than their text").isEmpty();
    }

    private static void onFx(Runnable action) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                action.run();
            } finally {
                done.countDown();
            }
        });
        assertThat(done.await(20, TimeUnit.SECONDS)).isTrue();
    }
}
