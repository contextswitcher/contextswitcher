package com.contextswitcher.ui;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static com.contextswitcher.ui.UiTestSupport.onFxThread;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;
import static org.assertj.core.api.Assertions.assertThat;

/// The bar for hosts without the status hooks shows one host at a time,
/// *Set up…* asks for that host, *×* moves on (`dsn~missing-hooks-bar~1`).
// [utest->dsn~missing-hooks-bar~1]
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class MissingHooksBarUiTest {

    @Test
    void theBarNamesOneHostAtATimeUntilAllAreDone() throws Exception {
        Node bar = awaitPresent(() -> FX_ROBOT.selectNodes(Node.class).fromAll()
                .filter(node -> "hooks-bar".equals(node.getId())).findFirst(), "the hooks bar");
        var field = com.contextswitcher.Main.class.getDeclaredField("window");
        field.setAccessible(true);
        MainWindow window = (MainWindow) field.get(UiTestSupport.app);
        assertThat(bar.isVisible()).isFalse();

        AtomicReference<String> asked = new AtomicReference<>();
        onFxThread(() -> {
            window.setOnSetUpHooks(asked::set);
            window.setHooksMissing("devbox", true);
            window.setHooksMissing("(local)", true);
            return null;
        });
        assertThat(bar.isVisible()).isTrue();
        assertThat(text(bar)).isEqualTo("Claude reports no status on devbox.");
        assertThat(UiTestSupport.truncatedTexts(bar))
                .doesNotContain("Set up…", "Claude reports no status on devbox.");

        List<Button> buttons = bar.lookupAll(".button").stream().map(Button.class::cast).toList();
        fire(buttons.stream().filter(button -> "Set up…".equals(button.getText())).findFirst());
        assertThat(asked).hasValue("devbox");

        fire(buttons.stream().filter(button -> button.getText() == null).findFirst());
        assertThat(text(bar)).isEqualTo("Claude reports no status on this machine.");
        onFxThread(() -> {
            window.setHooksMissing("(local)", false);
            return null;
        });
        assertThat(bar.isVisible()).isFalse();
    }

    private static String text(Node bar) {
        return onFxThread(() -> bar.lookupAll(".label").stream().map(Label.class::cast)
                .findFirst().orElseThrow().getText());
    }

    private static void fire(Optional<Button> button) {
        onFxThread(() -> {
            button.orElseThrow().fire();
            return null;
        });
    }
}
