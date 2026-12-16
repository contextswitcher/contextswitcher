package com.contextswitcher.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import atlantafx.base.theme.Styles;
import javafx.geometry.Insets;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.contextswitcher.config.OutlookAppointments.Appointment;
import com.contextswitcher.config.OutlookAppointments.Deletion;

/// The delete dialog's list of the Outlook appointments a task links to, each
/// with a tick of its own and one for all of them. Nothing is ticked at first:
/// the appointment finally agreed on may be linked next to its blockers.
// [impl->dsn~task-delete-appointments~1]
public final class AppointmentChoice extends VBox {

    /// What the dialog asks of Outlook; set on [MainWindow] by `Main`. Both
    /// answer on the FX thread, with either a result or an error.
    public interface Calendar {
        void read(List<String> links, Consumer<List<Appointment>> found, Consumer<String> failed);

        void delete(List<Appointment> appointments, Consumer<Deletion> done, Consumer<String> failed);
    }

    private record Row(CheckBox box, Appointment appointment) {
    }

    private final List<Row> rows = new ArrayList<>();

    AppointmentChoice() {
        super(6);
        setId("appointment-choice");
        message("Outlook appointments — checking…");
    }

    /// The ticked appointments.
    List<Appointment> selected() {
        return rows.stream().filter(row -> row.box().isSelected()).map(Row::appointment).toList();
    }

    void showError(String error) {
        message("Outlook appointments stay — " + error);
    }

    /// Lists the appointments among `items`; mails and what Outlook no longer
    /// has are left out, and without any appointment nothing is shown.
    void show(List<Appointment> items) {
        getChildren().clear();
        rows.clear();
        List<Appointment> kept = items.stream().filter(item -> item.state().equals("protected")).toList();
        items.stream().filter(Appointment::deletable).forEach(item -> rows.add(new Row(box(item.label()), item)));
        boolean any = !rows.isEmpty() || !kept.isEmpty();
        setVisible(any);
        setManaged(any);
        if (rows.size() > 1) {
            CheckBox all = box("Delete all " + rows.size() + " Outlook appointments");
            all.setOnAction(event -> {
                boolean on = all.isSelected();
                rows.forEach(row -> row.box().setSelected(on));
            });
            rows.forEach(row -> row.box().selectedProperty().addListener((obs, old, now) -> {
                long ticked = rows.stream().filter(one -> one.box().isSelected()).count();
                all.setSelected(ticked == rows.size());
                all.setIndeterminate(ticked > 0 && ticked < rows.size());
            }));
            getChildren().add(all);
        } else {
            getChildren().add(new Label(rows.isEmpty() ? "Outlook appointments" : "Delete the Outlook appointment"));
        }
        VBox list = new VBox(4);
        list.setPadding(new Insets(0, 0, 0, 20));
        rows.forEach(row -> list.getChildren().add(row.box()));
        kept.forEach(item -> {
            Label label = new Label(item.label() + " — stays: " + item.reason());
            label.getStyleClass().add(Styles.TEXT_MUTED);
            wrap(label);
            list.getChildren().add(label);
        });
        getChildren().add(list);
    }

    private void message(String text) {
        Label label = new Label(text);
        label.getStyleClass().add(Styles.TEXT_MUTED);
        wrap(label);
        getChildren().setAll(label);
    }

    private static CheckBox box(String text) {
        CheckBox box = new CheckBox(text);
        box.setMnemonicParsing(false);
        wrap(box);
        return box;
    }

    private static void wrap(Labeled labeled) {
        labeled.setWrapText(true);
        labeled.setMinHeight(Region.USE_PREF_SIZE);
    }
}
