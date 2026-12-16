package com.contextswitcher.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.contextswitcher.config.OutlookAppointments.Appointment;
import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/// The delete dialog's Outlook appointments (`dsn~task-delete-appointments~1`).
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class AppointmentChoiceUiTest {

    private static final Appointment FIRST = item("01", "deletable", "", "Blocker: Promotionskolloquium, Variante A");
    private static final Appointment SECOND = item("02", "deletable", "", "Blocker: Promotionskolloquium, Variante B");
    private static final Appointment MEETING = item("03", "protected", "a meeting with others", "Jour fixe");

    private static Appointment item(String id, String state, String reason, String subject) {
        return new Appointment("anchor://outlook/message/" + id, state, reason, subject,
                "2027-01-05T10:00", "2027-01-05T11:00", false);
    }

    // [utest->dsn~task-delete-appointments~1]
    @Test
    void nothingIsTickedUntilTheUserDoes() {
        UiTestSupport.onFxThread(() -> {
            AppointmentChoice choice = new AppointmentChoice();
            assertThat(choice.selected()).isEmpty();
            choice.show(List.of(FIRST, SECOND, MEETING, item("04", "other", "", "a mail"), item("05", "gone", "", "")));

            List<CheckBox> boxes = choice.lookupAll(".check-box").stream().map(CheckBox.class::cast).toList();
            assertThat(boxes).extracting(CheckBox::getText).containsExactly("Delete all 2 Outlook appointments",
                    FIRST.label(), SECOND.label());
            assertThat(choice.selected()).isEmpty();

            CheckBox all = boxes.getFirst();
            all.fire();
            assertThat(choice.selected()).containsExactly(FIRST, SECOND);
            boxes.get(2).fire();
            assertThat(choice.selected()).containsExactly(FIRST);
            assertThat(all.isIndeterminate()).isTrue();
            return null;
        });
    }

    @Test
    void withoutAnAppointmentNothingIsShown() {
        UiTestSupport.onFxThread(() -> {
            AppointmentChoice choice = new AppointmentChoice();
            choice.show(List.of(item("04", "other", "", "a mail")));
            assertThat(choice.isManaged()).isFalse();
            choice.showError("Outlook is not running.");
            assertThat(choice.selected()).isEmpty();
            return null;
        });
    }

    @Test
    void theListFitsTheDialogThatWasOpenBefore() {
        Alert alert = UiTestSupport.onFxThread(() -> {
            AppointmentChoice choice = new AppointmentChoice();
            Alert shown = Alerts.withContent(null, Alert.AlertType.CONFIRMATION,
                    new VBox(8, new Label("Delete task file x.md?\nThis cannot be undone."), choice),
                    ButtonType.OK, ButtonType.CANCEL);
            shown.setHeaderText("Delete \"Termin finden\"");
            shown.show();
            choice.show(List.of(FIRST, SECOND, MEETING));
            shown.getDialogPane().getScene().getWindow().sizeToScene();
            return shown;
        });
        UiTestSupport.sleep();
        // Marshals to the FX thread itself.
        List<String> truncated = UiTestSupport.truncatedTexts(alert.getDialogPane());
        UiTestSupport.onFxThread(() -> {
            alert.close();
            return null;
        });
        assertThat(truncated).isEmpty();
    }
}
