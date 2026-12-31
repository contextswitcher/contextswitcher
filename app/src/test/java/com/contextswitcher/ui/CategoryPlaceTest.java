package com.contextswitcher.ui;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~category-place-warning~1]
class CategoryPlaceTest {

    @ParameterizedTest
    @CsvSource({
            "C:\\Users\\me, C:\\Users\\me, home directory:",
            "c:/users/ME/, C:\\Users\\me, home directory:",
            "D:\\Profiles\\me, D:\\Profiles\\me, home directory:",
            "D:\\Profiles, D:\\Profiles\\me, contains the home directories",
            "/mnt/c/Users/me, /home/me, home directory:",
            "~, , home directory:",
            "~/, /home/me, home directory:",
            "/home/other, , home directory:",
            "/root, , home directory:",
            "C:\\Users, C:\\Users\\me, contains the home directories",
            "/export, /export/home/me, contains the home directories",
            "/, /home/me, whole drive",
            "C:\\, C:\\Users\\me, whole drive",
            "/mnt/c, , whole drive",
            "C:\\Program Files (x86)\\App, C:\\Users\\me, operating system",
            "/etc/nginx, /home/me, operating system",
            "/tmp/x, /home/me, temporary",
            "C:\\Users\\me\\AppData\\Local\\Temp\\x, C:\\Users\\me, temporary",
            "C:\\Users\\me\\AppData\\Roaming, C:\\Users\\me, settings",
            "~/.ssh, , settings",
            "/home/me/.contextswitcher/tasks, /home/me, settings",
            "~/Downloads, /home/me, downloads"})
    void aBadPlaceIsNamed(String path, String home, String reason) {
        assertThat(CategoryPlace.warning(path, home)).contains(reason);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "C:\\Users\\me\\work", "C:\\Users\\me\\OneDrive - Company\\Project",
            "C:\\git-repositories\\app", "~/app-workspaces", "/home/me/Documents/thesis", "/home/me/Downloads/app",
            "/data/me/app-workspaces", "/srv/app", "/users-data/app", "C:\\Windows-tools"})
    void anOrdinaryDirectoryHasNoWarning(String path) {
        assertThat(CategoryPlace.warning(path, "/home/me")).isNull();
        assertThat(CategoryPlace.warning(path, "C:\\Users\\me")).isNull();
        assertThat(CategoryPlace.warning(path, null)).isNull();
    }
}
