package com.contextswitcher.ui;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import com.contextswitcher.ssh.SshCommandRunner;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static com.contextswitcher.ui.UiTestSupport.clickButton;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;
import static org.assertj.core.api.Assertions.assertThat;

/// The first-start wizard's page logic (`dsn~setup-wizard~13`): Next on the
/// remote page runs the connection check and only a success moves on, the
/// checked remote's home becomes the proposed workspaces root, and the
/// local choice skips the remote page and proposes a root under the local
/// home — after this machine's own check passed; the tools page probes and
/// installs through its own runner. Driven against fake runners and a fake
/// local check — no host is contacted, no tool run.
///
/// Needs a display: `gradlew :app:uiTest` on a desktop, `just uitest` headless.
// [utest->dsn~setup-wizard~13]
// [utest->dsn~full-labels~1]
@Tag("ui")
@TestFxApplication(SetupWizardUiTest.TestApp.class)
class SetupWizardUiTest {

    public static class TestApp extends Application {

        @Override
        public void start(Stage stage) {
            UiTestSupport.emulateWindowFocusChanges();
            stage.setScene(new Scene(new Pane(), 800, 600));
            stage.show();
        }
    }

    /// Answers the probe for `devbox` only.
    private static final SshCommandRunner FAKE_SSH = new SshCommandRunner() {
        @Override
        public SshResult run(String host, List<String> remoteCommand) {
            return "devbox".equals(host)
                    ? new SshResult(0, "/home/dev\ntmux 3.4\n2.0.5 (Claude Code)\n", "")
                    : new SshResult(255, "", "ssh: Could not resolve hostname " + host);
        }

        @Override
        public SshResult runWithInput(String host, List<String> remoteCommand, byte[] input) {
            return run(host, remoteCommand);
        }
    };

    /// The tools runner: nothing installed until its Install ran; codegraph's
    /// install must have received the skill on stdin.
    private static final java.util.Set<String> INSTALLED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final SshCommandRunner FAKE_TOOLS = new SshCommandRunner() {
        @Override
        public SshResult run(String host, List<String> command) {
            return runWithInput(host, command, new byte[0]);
        }

        @Override
        public SshResult runWithInput(String host, List<String> command, byte[] input) {
            String script = String.join(" ", command);
            boolean hooksInstall = script.equals("sh -s")
                    && new String(input, java.nio.charset.StandardCharsets.UTF_8).contains("@cs_workspace");
            String tool = hooksInstall || script.contains("settings.json") ? "claude-hooks"
                    : script.contains("RefactoringMiner") ? "refactoringminer"
                    : script.contains("ast-grep") ? "ast-grep" : "codegraph";
            if (hooksInstall || script.contains("install.sh") || script.contains("unzip")) {
                if (tool.equals("codegraph") && input.length == 0) {
                    return new SshResult(1, "", "no skill on stdin");
                }
                INSTALLED.add(host + "/" + tool);
            }
            return INSTALLED.contains(host + "/" + tool)
                    ? new SshResult(0, "1.0 (" + tool + ")\n", "")
                    : new SshResult(1, "", "not found");
        }
    };

    private static final java.util.List<String> OPENED = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final SetupWizard.Extension EXTENSION = new SetupWizard.Extension(17872, "t0k3n",
            com.contextswitcher.config.Browser.FIREFOX, OPENED::add, () -> null, () -> null);

    private static final java.util.function.Supplier<SetupWizard.Verdict> LOCAL_OK =
            () -> SetupWizard.toolsVerdict("/home/local", "tmux 3.4", "2.0.5 (Claude Code)", true,
                    "on this machine");

    @Test
    void remoteIsCheckedOnNextAndItsHomeSeedsTheWorkspacesRoot() {
        AtomicReference<Optional<SetupWizard.Result>> result = new AtomicReference<>();
        Platform.runLater(() -> result.set(SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, "/home/local", false, true, SetupWizard.Prefill.EMPTY, EXTENSION)));
        clickButton("Next");
        type(field("#setup-host"), "nowhere");
        clickButton("Next");
        Label verdict = awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-verdict")
                .fetchOptional().filter(label -> label.getText().startsWith("Failed")), "failed verdict");
        assertThat(verdict.getText()).contains("Could not resolve hostname");
        // The remote page was never left, so the local check played no part.
        type(field("#setup-host"), "devbox");
        clickButton("Next");
        // The failure kept the page; the success moved on to the tools page,
        // probed as not installed, and one Install makes codegraph OK.
        Label codegraph = awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-codegraph")
                .fetchOptional().filter(label -> label.getText().equals("Not installed")), "codegraph status");
        var installCodegraph = FX_ROBOT.selectNodes(javafx.scene.control.Button.class, "#setup-install-codegraph")
                .fetchOptional().orElseThrow();
        clickButtonById("setup-install-codegraph");
        awaitPresent(() -> Optional.of(codegraph).filter(label -> label.getText().startsWith("OK: 1.0")),
                "installed codegraph");
        // Installed, there is nothing left to install.
        assertThat(installCodegraph.isVisible()).isFalse();
        assertThat(INSTALLED).contains("devbox/codegraph").doesNotContain("devbox/ast-grep");
        // The reporting hooks are a row of their own; Install feeds the
        // installer script on stdin. [utest->dsn~claude-report-hooks~1]
        Label hooks = FX_ROBOT.selectNodes(Label.class, "#setup-tool-claude-hooks").fetchOptional().orElseThrow();
        assertThat(hooks.getText()).isEqualTo("Not installed");
        clickButtonById("setup-install-claude-hooks");
        awaitPresent(() -> Optional.of(hooks).filter(label -> label.getText().startsWith("OK: 1.0")),
                "installed hooks");
        assertThat(INSTALLED).contains("devbox/claude-hooks");
        // ast-grep installed by other means: Recheck probes again and finds it.
        Label astGrep = FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional().orElseThrow();
        assertThat(astGrep.getText()).isEqualTo("Not installed");
        INSTALLED.add("devbox/ast-grep");
        clickButtonById("setup-recheck-ast-grep");
        awaitPresent(() -> Optional.of(astGrep).filter(label -> label.getText().startsWith("OK: 1.0")),
                "rechecked ast-grep");
        clickButton("Next");
        // The extension page: the token to paste, and the install notes for
        // the configured browser open through the app.
        assertThat(field("#setup-ws-token").getText()).isEqualTo("t0k3n");
        clickButtonById("setup-extension-notes");
        assertThat(OPENED).containsExactly(SetupWizard.installNotes(com.contextswitcher.config.Browser.FIREFOX));
        clickButton("Next");
        field("#setup-clone-url");
        clickButton("Next");
        type(field("#setup-repo-url"), "https://github.com/org/proj");
        // New roots go under the host's workspaces directory, proposed as
        // <home>/workspaces on the remote page (dsn~host-table~1).
        assertThat(field("#setup-root").getText()).isEqualTo("/home/dev/workspaces/proj-workspaces");
        clickButton("Finish");
        awaitPresent(() -> Optional.ofNullable(result.get()), "wizard result");
        assertThat(result.get()).hasValueSatisfying(r -> {
            assertThat(r.remote()).isEqualTo("devbox");
            assertThat(r.taskRepoUrl()).isNull();
            assertThat(r.repoUrl()).isEqualTo("https://github.com/org/proj");
            assertThat(r.workspacesRoot()).isEqualTo("/home/dev/workspaces/proj-workspaces");
            assertThat(r.workspaces()).isEqualTo("/home/dev/workspaces");
            assertThat(r.firstMessage()).isNull();
        });
    }

    @Test
    void localChoiceSkipsTheRemotePage() {
        AtomicReference<Optional<SetupWizard.Result>> result = new AtomicReference<>();
        Platform.runLater(() -> result.set(SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, "/home/local", false, true, SetupWizard.Prefill.EMPTY, EXTENSION)));
        RadioButton local = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
        FX_ROBOT.mouse().moveTo(local).click();
        clickButton("Next");
        // The tools page, for this machine: no RefactoringMiner row.
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional(),
                "ast-grep status");
        assertThat(FX_ROBOT.selectNodes(Label.class, "#setup-tool-refactoringminer").fetchOptional())
                .as("RefactoringMiner is ssh-only").isEmpty();
        clickButton("Next");
        field("#setup-ws-token");
        clickButton("Next");
        field("#setup-clone-url");
        clickButton("Next");
        type(field("#setup-repo-url"), "https://github.com/org/proj");
        assertThat(field("#setup-root").getText()).isEqualTo("/home/local/proj-workspaces");
        // The last page's four buttons, "Finish and check up" among them,
        // show their full labels (field report 2026-10-12: "Finish and che…").
        assertThat(UiTestSupport.truncatedTexts(field("#setup-root"))).isEmpty();
        // The second way out: Finish, plus the checkup question for the setup session.
        clickButtonById("setup-checkup");
        awaitPresent(() -> Optional.ofNullable(result.get()), "wizard result");
        assertThat(result.get()).hasValueSatisfying(r -> {
            assertThat(r.local()).isTrue();
            assertThat(r.workspacesRoot()).isEqualTo("/home/local/proj-workspaces");
            assertThat(r.firstMessage()).isEqualTo(SetupWizard.CHECKUP_PROMPT);
        });
    }

    @Test
    void aMissingLocalToolKeepsTheFirstPage() {
        boolean[] installed = {false};
        java.util.function.Supplier<SetupWizard.Verdict> local = () -> SetupWizard.toolsVerdict(
                "/home/local", "tmux 3.4", installed[0] ? "2.0.5 (Claude Code)" : null, true,
                "on this machine");
        Platform.runLater(() -> SetupWizard.show(FAKE_SSH, local, FAKE_TOOLS, "/home/local", false, true, SetupWizard.Prefill.EMPTY, EXTENSION));
        RadioButton localChoice = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
        FX_ROBOT.mouse().moveTo(localChoice).click();
        clickButton("Next");
        Label verdict = awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-local-verdict")
                .fetchOptional().filter(label -> label.getText().startsWith("Missing")), "missing verdict");
        assertThat(verdict.getText()).contains("Claude Code");
        assertThat(FX_ROBOT.selectNodes(TextField.class, "#setup-clone-url").fetchOptional())
                .as("still on the first page").isEmpty();
        installed[0] = true;
        clickButton("Next");
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional(),
                "tools page");
        clickButton("Cancel");
    }

    /// With a task repository to clone, "Start right away" finishes on the
    /// clone page, without a first project.
    @Test
    void startRightAwayFinishesOnTheClonePage() {
        AtomicReference<Optional<SetupWizard.Result>> result = new AtomicReference<>();
        Platform.runLater(() -> result.set(SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, "/home/local", false, true, SetupWizard.Prefill.EMPTY, EXTENSION)));
        RadioButton local = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
        FX_ROBOT.mouse().moveTo(local).click();
        clickButton("Next");
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional(),
                "tools page");
        clickButton("Next");
        field("#setup-ws-token");
        clickButton("Next");
        type(field("#setup-clone-url"), "git@github.com:me/tasks.git");
        clickButtonById("setup-start-now");
        awaitPresent(() -> Optional.ofNullable(result.get()), "wizard result");
        assertThat(result.get()).hasValueSatisfying(r -> {
            assertThat(r.taskRepoUrl()).isEqualTo("git@github.com:me/tasks.git");
            assertThat(r.repoUrl()).isNull();
        });
    }

    /// The menu re-run: no clone page between the tools and the project.
    @Test
    void aRerunSkipsTheClonePage() {
        AtomicReference<Optional<SetupWizard.Result>> result = new AtomicReference<>();
        Platform.runLater(() -> result.set(
                SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, "/home/local", false, false, SetupWizard.Prefill.EMPTY, EXTENSION)));
        RadioButton local = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
        FX_ROBOT.mouse().moveTo(local).click();
        clickButton("Next");
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional(),
                "tools page");
        clickButton("Next");
        field("#setup-ws-token");
        clickButton("Next");
        field("#setup-repo-url");
        assertThat(FX_ROBOT.selectNodes(TextField.class, "#setup-clone-url").fetchOptional())
                .as("clone page skipped").isEmpty();
        clickButton("Finish");
        awaitPresent(() -> Optional.ofNullable(result.get()), "wizard result");
        assertThat(result.get()).hasValueSatisfying(r -> assertThat(r.taskRepoUrl()).isNull());
    }

    /// A re-run starts from the configuration: the host is filled in and
    /// the root is proposed under the existing roots' parent, not the home.
    @Test
    void aRerunStartsFromTheConfiguredRemoteAndRoots() {
        AtomicReference<Optional<SetupWizard.Result>> result = new AtomicReference<>();
        Platform.runLater(() -> result.set(SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS,
                "/home/local", false, false, new SetupWizard.Prefill("devbox", sessionHost -> "/data/me", null, true,
                java.util.List.of("other", "devbox"), "Work", java.util.List.of("Work", "Writing")), EXTENSION)));
        clickButton("Next");
        // The configured hosts are choices; the prefilled one is picked, and
        // its workspaces directory is there before any check.
        assertThat(field("#setup-host").getText()).isEqualTo("devbox");
        assertThat(awaitPresent(() -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-known-host-1")
                .fetchOptional(), "known host choice").isSelected()).isTrue();
        assertThat(field("#setup-workspaces").getText()).isEqualTo("/data/me");
        clickButton("Next");
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional(),
                "tools page");
        clickButton("Next");
        field("#setup-ws-token");
        clickButton("Next");
        type(field("#setup-repo-url"), "https://github.com/org/proj");
        assertThat(field("#setup-root").getText()).isEqualTo("/data/me/proj-workspaces");
        // The new category is proposed for the current desktop. [utest->dsn~setup-wizard~13]
        assertThat(field("#setup-desktop").getText()).isEqualTo("Work");
        // It suggests the known desktops as the configuration form does.
        // Cleared off the robot: an emptied field already lists every desktop,
        // and the open popup then trips `type`'s focus lookup.
        TextField desktop = field("#setup-desktop");
        Platform.runLater(() -> desktop.setText(""));
        FX_ROBOT.mouse().moveTo(desktop).click();
        FX_ROBOT.keyboard().type(javafx.scene.input.KeyCode.W, javafx.scene.input.KeyCode.R,
                javafx.scene.input.KeyCode.I, javafx.scene.input.KeyCode.DOWN, javafx.scene.input.KeyCode.ENTER);
        awaitPresent(() -> Optional.of(field("#setup-desktop").getText()).filter("Writing"::equals),
                "picked suggestion");
        clickButton("Cancel");
    }

    /// The host page shows its button and texts in full next to the
    /// configured hosts, also when narrower than it opens — "Test conne…"
    /// used to be all of the button with Windows' wider font (CLAUDE.md, "No
    /// truncated text"). Narrowing the window stands in for that font: under
    /// Xvfb the page fits at its opening width either way.
    @Test
    void theHostPageShowsAllLabelsInFull() {
        Platform.runLater(() -> SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS,
                "/home/local", false, false, new SetupWizard.Prefill("koppor@nixos", sessionHost -> "/home/koppor/workspaces",
                null, true, java.util.List.of("koppor@swkgpu1", "koppor@nixos"), null, java.util.List.of()), EXTENSION));
        clickButton("Next");
        TextField host = field("#setup-host");
        Platform.runLater(() -> host.getScene().getWindow().setWidth(480));
        assertThat(UiTestSupport.truncatedTexts(host)).isEmpty();
        // At 480px the button bar may reach past the window's edge.
        Platform.runLater(() -> host.getScene().getWindow().sizeToScene());
        clickButton("Cancel");
    }

    /// A re-run where the extension already talks to the app skips its page,
    /// and with categories in place the last page adds one.
    @Test
    void aRerunWithAConnectedExtensionSkipsItsPage() {
        SetupWizard.Extension connected = new SetupWizard.Extension(17872, "t0k3n",
                com.contextswitcher.config.Browser.FIREFOX, OPENED::add,
                () -> com.contextswitcher.config.Browser.FIREFOX, () -> null);
        Platform.runLater(() -> SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, "/home/local", false, false,
                new SetupWizard.Prefill(null, sessionHost -> "/data/me", null, true, java.util.List.of(), null, java.util.List.of()), connected));
        RadioButton local = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
        FX_ROBOT.mouse().moveTo(local).click();
        clickButton("Next");
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional(),
                "tools page");
        clickButton("Next");
        field("#setup-repo-url");
        assertThat(FX_ROBOT.selectNodes(TextField.class, "#setup-ws-token").fetchOptional())
                .as("extension page skipped").isEmpty();
        assertThat(FX_ROBOT.selectNodes(Label.class, ".title-4").fetchOptional())
                .hasValueSatisfying(title -> assertThat(title.getText()).isEqualTo("Add a category"));
        clickButton("Cancel");
    }

    /// The extension listed in a browser profile skips its page even with no
    /// browser connected — the first start, or a browser that is closed.
    @Test
    void anInstalledButUnconnectedExtensionSkipsItsPage() {
        SetupWizard.Extension installed = new SetupWizard.Extension(17872, "t0k3n",
                com.contextswitcher.config.Browser.FIREFOX, OPENED::add,
                () -> null, () -> com.contextswitcher.config.Browser.FIREFOX);
        Platform.runLater(() -> SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, "/home/local", false, false,
                new SetupWizard.Prefill(null, sessionHost -> "/data/me", null, true, java.util.List.of(), null, java.util.List.of()), installed));
        RadioButton local = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
        FX_ROBOT.mouse().moveTo(local).click();
        clickButton("Next");
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional(),
                "tools page");
        clickButton("Next");
        field("#setup-repo-url");
        assertThat(FX_ROBOT.selectNodes(TextField.class, "#setup-ws-token").fetchOptional())
                .as("extension page skipped").isEmpty();
        clickButton("Cancel");
    }

    /// No configured remote on a re-run preselects local sessions.
    @Test
    void aRerunWithoutARemotePreselectsThisMachine() {
        Platform.runLater(() -> SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS,
                "/home/local", false, false, SetupWizard.Prefill.EMPTY, EXTENSION));
        RadioButton local = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
        assertThat(local.isSelected()).isTrue();
        clickButton("Cancel");
    }

    /// The last page's second source: a plain folder, named after its last
    /// segment, handed back as the root with no repository URL.
    // [utest->dsn~category-from-folder~3]
    @Test
    void aLocalFolderBecomesACategoryWithoutARepository(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir)
            throws java.io.IOException {
        String path = java.nio.file.Files.createDirectories(dir.resolve("My Paper")).toString();
        AtomicReference<Optional<SetupWizard.Result>> result = new AtomicReference<>();
        Platform.runLater(() -> result.set(SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, "/home/local", false, true, SetupWizard.Prefill.EMPTY, EXTENSION)));
        RadioButton local = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
        FX_ROBOT.mouse().moveTo(local).click();
        clickButton("Next");
        clickButton("Next");
        field("#setup-ws-token");
        clickButton("Next");
        field("#setup-clone-url");
        clickButton("Next");
        RadioButton fromFolder = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-from-folder").fetchOptional(), "folder choice");
        FX_ROBOT.mouse().moveTo(fromFolder).click();
        type(field("#setup-folder"), path + "-gone");
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-folder-missing").fetchOptional()
                .filter(Label::isVisible), "missing-folder hint");
        awaitPresent(() -> FX_ROBOT.selectNodes(javafx.scene.control.Button.class, "#setup-checkup")
                .fetchOptional().filter(javafx.scene.control.Button::isDisabled), "checkup disabled");
        // The hint's extra line grows the window instead of pushing the
        // buttons out of it.
        awaitPresent(() -> FX_ROBOT.selectNodes(javafx.scene.control.Button.class, "#setup-checkup")
                .fetchOptional().filter(button -> button.localToScene(button.getLayoutBounds()).getMaxY()
                        <= button.getScene().getHeight()), "buttons inside the window");
        type(field("#setup-folder"), path);
        assertThat(field("#setup-folder-name").getText()).isEqualTo("my-paper");
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-folder-missing").fetchOptional()
                .filter(label -> !label.isVisible()), "hint gone");
        assertThat(UiTestSupport.truncatedTexts(field("#setup-folder"))).isEmpty();
        clickButtonById("setup-checkup");
        awaitPresent(() -> Optional.ofNullable(result.get()), "wizard result");
        assertThat(result.get()).hasValueSatisfying(r -> {
            assertThat(r.repoUrl()).isNull();
            assertThat(r.folderCategory()).isEqualTo("my-paper");
            assertThat(r.workspacesRoot()).isEqualTo(path);
        });
    }

    /// The home directory is allowed, with a warning under either field.
    // [utest->dsn~category-place-warning~1]
    @Test
    void theHomeDirectoryAsCategoryIsWarnedAbout(@org.junit.jupiter.api.io.TempDir java.nio.file.Path home) {
        AtomicReference<Optional<SetupWizard.Result>> result = new AtomicReference<>();
        Platform.runLater(() -> result.set(SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, home.toString(), false, true, SetupWizard.Prefill.EMPTY, EXTENSION)));
        RadioButton local = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
        FX_ROBOT.mouse().moveTo(local).click();
        clickButton("Next");
        clickButton("Next");
        field("#setup-ws-token");
        clickButton("Next");
        field("#setup-clone-url");
        clickButton("Next");
        type(field("#setup-repo-url"), "https://github.com/org/proj");
        type(field("#setup-root"), home.toString());
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-root-place").fetchOptional()
                .filter(label -> label.isVisible() && label.getText().contains("home directory")), "root warning");
        RadioButton fromFolder = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-from-folder").fetchOptional(), "folder choice");
        FX_ROBOT.mouse().moveTo(fromFolder).click();
        type(field("#setup-folder"), home.toString());
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-folder-place").fetchOptional()
                .filter(label -> label.isVisible() && label.getText().contains("home directory")), "folder warning");
        awaitPresent(() -> FX_ROBOT.selectNodes(javafx.scene.control.Button.class, "#setup-checkup")
                .fetchOptional().filter(button -> button.localToScene(button.getLayoutBounds()).getMaxY()
                        <= button.getScene().getHeight()), "buttons inside the window");
        assertThat(UiTestSupport.truncatedTexts(field("#setup-folder"))).isEmpty();
        clickButtonById("setup-checkup");
        awaitPresent(() -> Optional.ofNullable(result.get()), "wizard result");
        assertThat(result.get()).hasValueSatisfying(r -> assertThat(r.workspacesRoot()).isEqualTo(home.toString()));
    }

    /// A folder of this machine on the clipboard preselects local sessions
    /// and opens the last page on that folder; unticking the session hands
    /// back a category without one, and the checkup goes with it.
    // [utest->dsn~category-from-folder~3]
    @Test
    void aClipboardFolderIsPrefilledAndNeedsNoSession(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) {
        String path = dir.resolve("paper").toAbsolutePath().toString();
        try {
            java.nio.file.Files.createDirectories(dir.resolve("paper"));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        setClipboard("\"" + path + "\"");
        try {
            AtomicReference<Optional<SetupWizard.Result>> result = new AtomicReference<>();
            Platform.runLater(() -> result.set(SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, "/home/local",
                    false, true, SetupWizard.Prefill.EMPTY, EXTENSION)));
            RadioButton local = awaitPresent(
                    () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
            assertThat(local.isSelected()).as("local preselected over the first start's remote").isTrue();
            clickButton("Next");
            awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional(),
                    "tools page");
            clickButton("Next");
            field("#setup-ws-token");
            clickButton("Next");
            field("#setup-clone-url");
            clickButton("Next");
            assertThat(field("#setup-folder").getText()).isEqualTo(path);
            assertThat(field("#setup-folder-name").getText()).isEqualTo("paper");
            javafx.scene.control.CheckBox session = awaitPresent(() -> FX_ROBOT.selectNodes(
                    javafx.scene.control.CheckBox.class, "#setup-folder-session").fetchOptional(), "session box");
            assertThat(session.isSelected()).isTrue();
            assertThat(UiTestSupport.truncatedTexts(field("#setup-folder"))).isEmpty();
            FX_ROBOT.mouse().moveTo(session).click();
            awaitPresent(() -> FX_ROBOT.selectNodes(javafx.scene.control.Button.class, "#setup-checkup")
                    .fetchOptional().filter(javafx.scene.control.Button::isDisabled), "checkup disabled");
            clickButton("Finish");
            awaitPresent(() -> Optional.ofNullable(result.get()), "wizard result");
            assertThat(result.get()).hasValueSatisfying(r -> {
                assertThat(r.local()).isTrue();
                assertThat(r.folderCategory()).isEqualTo("paper");
                assertThat(r.workspacesRoot()).isEqualTo(path);
                assertThat(r.setupSession()).isFalse();
            });
        } finally {
            setClipboard("");
        }
    }

    /// *Add category…* with a remote configured: a folder of this machine
    /// copied in Explorer (a file, no text) still preselects local and lands
    /// in the folder field.
    // [utest->dsn~category-from-folder~3]
    @Test
    void aClipboardFolderWinsOverTheConfiguredRemoteOnARerun(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir)
            throws java.io.IOException {
        java.nio.file.Path folder = java.nio.file.Files.createDirectories(dir.resolve("quotefixmacro"));
        String path = folder.toAbsolutePath().toString();
        // As Explorer's Ctrl+C on the folder leaves it: a file, no text.
        java.util.concurrent.CountDownLatch copied = new java.util.concurrent.CountDownLatch(1);
        Platform.runLater(() -> {
            javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
            content.putFiles(java.util.List.of(folder.toFile()));
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(content);
            copied.countDown();
        });
        try {
            copied.await();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
        try {
            Platform.runLater(() -> SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, "/home/local", false, false,
                    new SetupWizard.Prefill("devbox", sessionHost -> "/data/me", null, true,
                            java.util.List.of("devbox"), null, java.util.List.of()), EXTENSION));
            RadioButton local = awaitPresent(
                    () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
            assertThat(local.isSelected()).as("local preselected over the configured remote").isTrue();
            clickButton("Next");
            awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional(),
                    "tools page");
            clickButton("Next");
            field("#setup-ws-token");
            clickButton("Next");
            assertThat(field("#setup-folder").getText()).isEqualTo(path);
            clickButton("Cancel");
        } finally {
            setClipboard("");
        }
    }

    /// Claude missing here stops Next once; Next again goes on without it,
    /// and the last page then starts without a session.
    // [utest->dsn~category-from-folder~3]
    @Test
    void nextAgainGoesOnWithoutClaude() {
        java.util.function.Supplier<SetupWizard.Verdict> noClaude = () -> SetupWizard.toolsVerdict(
                "/home/local", "tmux 3.4", null, true, "on this machine");
        Platform.runLater(() -> SetupWizard.show(FAKE_SSH, noClaude, FAKE_TOOLS, "/home/local", false, false,
                SetupWizard.Prefill.EMPTY, EXTENSION));
        RadioButton localChoice = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-local").fetchOptional(), "local choice");
        FX_ROBOT.mouse().moveTo(localChoice).click();
        clickButton("Next");
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-local-verdict")
                .fetchOptional().filter(label -> label.getText().contains("without Claude")), "go-on hint");
        clickButton("Next");
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class, "#setup-tool-ast-grep").fetchOptional(),
                "tools page");
        clickButton("Next");
        field("#setup-ws-token");
        clickButton("Next");
        RadioButton fromFolder = awaitPresent(
                () -> FX_ROBOT.selectNodes(RadioButton.class, "#setup-from-folder").fetchOptional(), "folder choice");
        FX_ROBOT.mouse().moveTo(fromFolder).click();
        javafx.scene.control.CheckBox session = awaitPresent(() -> FX_ROBOT.selectNodes(
                javafx.scene.control.CheckBox.class, "#setup-folder-session").fetchOptional(), "session box");
        assertThat(session.isSelected()).isFalse();
        clickButton("Cancel");
    }

    /// *Without Claude* skips the remote and tools pages and ends on a plain
    /// folder without a session or a checkup.
    // [utest->dsn~contexts-only~1]
    @Test
    void withoutClaudeEndsOnAPlainFolder(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) {
        String path = dir.toString();
        AtomicReference<Optional<SetupWizard.Result>> result = new AtomicReference<>();
        Platform.runLater(() -> result.set(SetupWizard.show(FAKE_SSH, LOCAL_OK, FAKE_TOOLS, "/home/local",
                false, true, SetupWizard.Prefill.EMPTY, EXTENSION)));
        RadioButton contexts = awaitPresent(() -> FX_ROBOT.selectNodes(RadioButton.class,
                "#setup-contexts-only").fetchOptional(), "contexts-only choice");
        FX_ROBOT.mouse().moveTo(contexts).click();
        clickButton("Next");
        field("#setup-ws-token");
        clickButton("Next");
        field("#setup-clone-url");
        clickButton("Next");
        RadioButton fromFolder = awaitPresent(() -> FX_ROBOT.selectNodes(RadioButton.class,
                "#setup-from-folder").fetchOptional().filter(RadioButton::isSelected), "folder preselected");
        assertThat(FX_ROBOT.selectNodes(RadioButton.class, "#setup-from-repo").fetchOptional())
                .hasValueSatisfying(repo -> assertThat(repo.isDisabled()).isTrue());
        assertThat(FX_ROBOT.selectNodes(javafx.scene.control.CheckBox.class, "#setup-folder-session")
                .fetchOptional()).hasValueSatisfying(box -> assertThat(box.isVisible()).isFalse());
        assertThat(FX_ROBOT.selectNodes(javafx.scene.control.Button.class, "#setup-checkup")
                .fetchOptional()).hasValueSatisfying(button -> assertThat(button.isVisible()).isFalse());
        assertThat(fromFolder.isSelected()).isTrue();
        type(field("#setup-folder"), path);
        clickButton("Finish");
        awaitPresent(() -> Optional.ofNullable(result.get()), "wizard result");
        assertThat(result.get()).hasValueSatisfying(r -> {
            assertThat(r.contextsOnly()).isTrue();
            assertThat(r.remote()).isNull();
            assertThat(r.setupSession()).isFalse();
            assertThat(r.workspacesRoot()).isEqualTo(path);
        });
    }

    private static void setClipboard(String text) {
        java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
        Platform.runLater(() -> {
            javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
            content.putString(text);
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(content);
            done.countDown();
        });
        try {
            done.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void clickButtonById(String id) {
        var button = awaitPresent(() -> FX_ROBOT.selectNodes(javafx.scene.control.Button.class, "#" + id)
                .fetchOptional().filter(b -> !b.isDisabled()), "button #" + id);
        FX_ROBOT.mouse().moveTo(button).click();
    }

    private static TextField field(String selector) {
        return awaitPresent(() -> FX_ROBOT.selectNodes(TextField.class, selector).fetchOptional(),
                "field " + selector);
    }

    private static void type(TextField field, String text) {
        FX_ROBOT.mouse().moveTo(field).click();
        FX_ROBOT.keyboard().pressAndThenRelease(javafx.scene.input.KeyCode.CONTROL,
                javafx.scene.input.KeyCode.A).type(javafx.scene.input.KeyCode.DELETE).print(text);
    }
}
