package com.contextswitcher.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

import atlantafx.base.theme.Styles;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.util.Duration;
import org.jspecify.annotations.Nullable;

/// Asks before the app is left while it still hosts Claude sessions
/// (`dsn~owned-session-close-confirm~2`): on Windows the app owns a local
/// session's process (`dsn~terminal-owned-session~7`), so leaving ends it —
/// a Claude in the middle of a turn is cut off. The dialog lists the tasks
/// whose session is running, grouped by category, each behind the status dot of
/// its list row, so it shows which turns would be cut off; clicking one cancels
/// the leaving and brings that task (and its terminal) into view.
// [impl->dsn~owned-session-close-confirm~2]
public final class CloseConfirmation {

    /// One task whose app-owned session is running.
    public record Row(String taskId, String title) {
    }

    /// The button that leaves anyway.
    static final ButtonType END = new ButtonType("Close and end them", ButtonBar.ButtonData.OK_DONE);

    private CloseConfirmation() {
    }

    /// Makes a close request on `stage` ask `mayLeave` first and drop the
    /// request when it answers false. An event *filter*, not a handler: the
    /// ShellFX shell (MADR 0032) sets the stage's `onCloseRequest` to a handler
    /// that consumes the event and closes the window itself, so a handler's
    /// `consume()` beside it stopped nothing — Cancel closed the app anyway.
    /// A filter that consumes ends dispatch before any handler runs.
    public static void guard(Stage stage, BooleanSupplier mayLeave) {
        stage.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, event -> {
            if (!mayLeave.getAsBoolean()) {
                event.consume();
            }
        });
    }

    /// `rows` by category — the task id's folder part, "" for the root —
    /// categories alphabetically with the root last, tasks by title.
    static Map<String, List<Row>> byCategory(List<Row> rows) {
        Map<String, List<Row>> grouped = new TreeMap<>(Comparator
                .comparing((String category) -> category.isEmpty())
                .thenComparing(String.CASE_INSENSITIVE_ORDER));
        for (Row row : rows) {
            int slash = row.taskId().lastIndexOf('/');
            grouped.computeIfAbsent(slash < 0 ? "" : row.taskId().substring(0, slash),
                    key -> new ArrayList<>()).add(row);
        }
        Map<String, List<Row>> sorted = new LinkedHashMap<>();
        grouped.forEach((category, tasks) -> sorted.put(category, tasks.stream()
                .sorted(Comparator.comparing(Row::title, String.CASE_INSENSITIVE_ORDER)).toList()));
        return sorted;
    }

    /// The title for the session of `taskId`: the task's title, or — for a
    /// task no longer in the list — its id, marked so it does not read as a
    /// task the user can still find there.
    // [impl->dsn~owned-session-follows-task~1]
    static String titleOf(String taskId, @Nullable String title) {
        return title != null ? title : taskId + " (task no longer in the list)";
    }

    /// Shows the dialog over `owner` and answers whether to leave: true only
    /// for "Close and end them". A click on a listed task closes the dialog,
    /// answers false and hands the task id to `onPick`. `action` names what
    /// leaving is ("Closing ContextSwitcher", "Restarting"). `status` gives a
    /// task id's current dot status; it is asked again while the dialog is
    /// open, as a turn may start or end meanwhile.
    public static boolean confirm(@Nullable Window owner, String action, List<Row> rows,
            Function<String, @Nullable String> status, Consumer<String> onPick) {
        if (rows.isEmpty()) {
            return true;
        }
        Alert alert = Alerts.withContent(owner, Alert.AlertType.CONFIRMATION, new VBox(),
                END, ButtonType.CANCEL);
        alert.setTitle("Claude sessions are running");
        alert.setHeaderText(null);
        String[] picked = {null};
        List<Runnable> dotUpdates = new ArrayList<>();
        VBox content = new VBox(4);
        Label intro = new Label(("%s ends the Claude session%s it runs for %s. Each can be resumed "
                + "later, but a turn in progress is cut off. Click a task to look at it first.")
                .formatted(action, rows.size() == 1 ? "" : "s",
                        rows.size() == 1 ? "this task" : "these " + rows.size() + " tasks"));
        intro.setWrapText(true);
        intro.setMinHeight(Region.USE_PREF_SIZE);
        content.getChildren().add(intro);
        byCategory(rows).forEach((category, tasks) -> {
            Label heading = new Label(category.isEmpty() ? "(no category)" : category);
            heading.getStyleClass().add(Styles.TEXT_BOLD);
            heading.setId("close-confirm-category");
            content.getChildren().add(heading);
            for (Row task : tasks) {
                Hyperlink link = new Hyperlink(task.title());
                link.setId("close-confirm-task");
                link.setUserData(task.taskId());
                link.setOnAction(event -> {
                    picked[0] = task.taskId();
                    alert.setResult(ButtonType.CANCEL);
                    alert.close();
                });
                HBox line = new HBox(8, link);
                line.setAlignment(Pos.CENTER_LEFT);
                dotUpdates.add(showDot(line, task.taskId(), status));
                content.getChildren().add(line);
            }
        });
        alert.getDialogPane().setContent(content);
        alert.getDialogPane().setPrefWidth(520);
        Timeline refresh = new Timeline(new KeyFrame(Duration.seconds(1),
                event -> dotUpdates.forEach(Runnable::run)));
        refresh.setCycleCount(Animation.INDEFINITE);
        refresh.play();
        boolean leave = alert.showAndWait().filter(END::equals).isPresent();
        refresh.stop();
        if (picked[0] != null) {
            onPick.accept(picked[0]);
        }
        return leave;
    }

    /// Puts the task's dot first in `line`; the returned action replaces it
    /// once the status differs from the one shown.
    private static Runnable showDot(HBox line, String taskId, Function<String, @Nullable String> status) {
        @Nullable String[] shown = {status.apply(taskId)};
        line.getChildren().addFirst(TaskListCell.runningDot(shown[0]));
        return () -> {
            String now = status.apply(taskId);
            if (!Objects.equals(now, shown[0])) {
                shown[0] = now;
                line.getChildren().set(0, TaskListCell.runningDot(now));
            }
        };
    }
}
