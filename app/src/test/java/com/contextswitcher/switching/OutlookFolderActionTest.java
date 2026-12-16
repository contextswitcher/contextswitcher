package com.contextswitcher.switching;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskStatus;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~outlook-folder-action~1]
class OutlookFolderActionTest {

    private static final String MAIL = "anchor://outlook/message/01?title=Hi&v=1";
    private static final String FOLDER = "anchor://outlook/folder/02?title=Q-ADR-Paper&v=1";

    private static Task task(String... urls) {
        return new Task("t", "T", TaskStatus.ACTIVE, null, null, null, null, Task.BrowserConfig.ofUrls(urls),
                null, null, "");
    }

    @Test
    void opensTheFirstFolderOnly() {
        List<String> opened = new ArrayList<>();
        ActionResult result = new OutlookFolderAction(opened::add)
                .run(task("https://a", MAIL, FOLDER, "anchor://outlook/folder/03?v=1"));

        assertThat(result).isEqualTo(ActionResult.success("opening Q-ADR-Paper"));
        assertThat(opened).containsExactly(FOLDER);
    }

    @Test
    void aMailOrAPageIsNoFolder() {
        OutlookFolderAction action = new OutlookFolderAction(url -> { });

        assertThat(action.isConfigured(task("https://a", MAIL))).isFalse();
        assertThat(action.isConfigured(task(FOLDER))).isTrue();
    }
}
