package com.contextswitcher.ui;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~owned-session-close-confirm~2]
class CloseConfirmationTest {

    @Test
    void groupsByCategoryAlphabeticallyWithTheRootLastAndTasksByTitle() {
        var grouped = CloseConfirmation.byCategory(List.of(
                new CloseConfirmation.Row("2026-sofen/b", "Tomorrow's plate"),
                new CloseConfirmation.Row("loose", "A root task"),
                new CloseConfirmation.Row("2026-prog1/x", "WIF Karel"),
                new CloseConfirmation.Row("2026-sofen/a", "SWEN slides"),
                new CloseConfirmation.Row("2026-prog1/y", "fable investigation")));

        assertThat(grouped.keySet()).containsExactly("2026-prog1", "2026-sofen", "");
        assertThat(grouped.get("2026-prog1")).extracting(CloseConfirmation.Row::title)
                .containsExactly("fable investigation", "WIF Karel");
        assertThat(grouped.get("2026-sofen")).extracting(CloseConfirmation.Row::taskId)
                .containsExactly("2026-sofen/a", "2026-sofen/b");
    }

    @Test
    void nothingRunningMeansNoGroups() {
        assertThat(CloseConfirmation.byCategory(List.of())).isEmpty();
    }

    // [utest->dsn~owned-session-follows-task~1]
    @Test
    void aTaskInTheListGoesByItsTitle() {
        assertThat(CloseConfirmation.titleOf("koppter-local/kopp-todos", "Kopp todos"))
                .isEqualTo("Kopp todos");
    }

    // [utest->dsn~owned-session-follows-task~1]
    @Test
    void aTaskNoLongerInTheListIsMarkedAsSuch() {
        assertThat(CloseConfirmation.titleOf("koppter-local/kopp-todos", null))
                .isEqualTo("koppter-local/kopp-todos (task no longer in the list)");
    }
}
