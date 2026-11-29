package com.contextswitcher.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QueueFolderTarTest {

    // [utest->dsn~message-queue-ui~29]
    @Test
    void tarKeepsTheFolderAsTopEntry(@TempDir Path dir) throws Exception {
        Path folder = Files.createDirectories(dir.resolve("my docs"));
        Files.writeString(folder.resolve("a.txt"), "hello");

        Path tar = QueuePane.tar(folder, dir.resolve("out.tar"));

        Process list = new ProcessBuilder("tar", "-tf", tar.toString()).start();
        String entries = new String(list.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(list.waitFor()).isZero();
        assertThat(entries).contains("my docs/a.txt");
    }
}
