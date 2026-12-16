package com.contextswitcher.config;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.contextswitcher.config.OutlookAppointments.Appointment;
import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// [utest->dsn~task-delete-appointments~1]
class OutlookAppointmentsTest {

    private static final String LINK = "anchor://outlook/message/01?title=Blocker&v=1";
    private static final Appointment BLOCKER =
            new Appointment(LINK, "deletable", "", "Blocker", "2027-01-05T10:00", "2027-01-05T11:00", false);

    @Test
    void onlyItemLinksAreAskedFor() {
        Task task = new Task("t", "T", TaskStatus.ACTIVE, null, null, null, null,
                Task.BrowserConfig.ofUrls("https://nuudel.example/x", LINK, "anchor://outlook/folder/02?v=1"),
                null, null, "");

        assertThat(OutlookAppointments.links(task)).containsExactly(LINK);
        assertThat(OutlookAppointments.readRequest(List.of(LINK))).isEqualTo("{\"links\":[\"" + LINK + "\"]}");
    }

    @Test
    void theAnswerIsReadAndLabelled() {
        List<Appointment> read = OutlookAppointments.parseRead("noise\n[{\"link\":\"" + LINK
                + "\",\"state\":\"deletable\",\"reason\":\"\",\"subject\":\"Blocker\",\"start\":\"2027-01-05T10:00\","
                + "\"end\":\"2027-01-05T11:00\",\"allDay\":false}]\n");

        assertThat(read).containsExactly(BLOCKER);
        assertThat(BLOCKER.label()).isEqualTo("Tue 2027-01-05 10:00–11:00 — Blocker");
        assertThat(new Appointment(LINK, "deletable", "", "", "2027-01-05T00:00", "2027-01-06T00:00", true).label())
                .isEqualTo("Tue 2027-01-05 — (no subject)");
        assertThat(new Appointment(LINK, "deletable", "", "X", "2027-01-05T00:00", "2027-01-07T00:00", true).label())
                .isEqualTo("Tue 2027-01-05 – Wed 2027-01-06 — X");
    }

    @Test
    void aDeletionNamesWhatStayed() {
        assertThat(OutlookAppointments.deleteRequest(List.of(BLOCKER)))
                .isEqualTo("{\"appointments\":[{\"link\":\"" + LINK + "\",\"start\":\"2027-01-05T10:00\"}]}");
        OutlookAppointments.Deletion deletion = OutlookAppointments.parseDeletion(
                "{\"deleted\":2,\"failed\":[{\"link\":\"" + LINK + "\",\"error\":\"not found in Outlook\"}]}",
                List.of(BLOCKER));

        assertThat(deletion.deleted()).isEqualTo(2);
        assertThat(deletion.errors()).containsExactly(BLOCKER.label() + ": not found in Outlook");
    }

    @Test
    void anAnkdWithoutTheCommandIsTooOld() {
        assertThatThrownBy(() -> OutlookAppointments.parseRead("")).hasMessageContaining("too old");
    }
}
