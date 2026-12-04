package com.contextswitcher.switching;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskFileParser;
import com.contextswitcher.tasks.TaskStatus;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~pdf-viewer-action~1]
class PdfViewerActionTest {

    @TempDir
    Path dir;

    private Task task(List<String> folders) {
        return new Task("t", "T", TaskStatus.ACTIVE, null, null, null, null, null, null, null,
                folders, List.of(), "");
    }

    private Path pdf(String name, long modifiedMillis) throws IOException {
        Path file = Files.writeString(dir.resolve(name), "%PDF");
        Files.setLastModifiedTime(file, FileTime.fromMillis(modifiedMillis));
        return file;
    }

    @Test
    void relativeEntryStartsAtTheFirstFolder() throws IOException {
        Path thesis = pdf("thesis.pdf", 1000);
        List<Path> opened = new ArrayList<>();
        ActionResult result = new PdfViewerAction(t -> List.of("thesis.pdf"), pdfs -> {
            opened.addAll(pdfs);
            return ActionResult.success("ok");
        }).run(task(List.of(dir.toString())));
        assertThat(result.ok()).isTrue();
        assertThat(opened).containsExactly(thesis);
    }

    @Test
    void wildcardPicksTheNewestMatch() throws IOException {
        pdf("main - 2026-11-02.pdf", 1000);
        Path newest = pdf("main - 2026-12-03.pdf", 3000);
        pdf("main - 2026-09-20.pdf", 2000);
        pdf("other.pdf", 9000);
        assertThat(PdfViewerAction.resolve("main - *.pdf", dir)).isEqualTo(newest);
        assertThat(PdfViewerAction.resolve(dir + "/main - *.pdf", null)).isEqualTo(newest);
        assertThat(PdfViewerAction.resolve("nothing-*.pdf", dir)).isNull();
    }

    @Test
    void missingFilesAreNamedButTheOthersOpen() throws IOException {
        Path thesis = pdf("thesis.pdf", 1000);
        List<Path> opened = new ArrayList<>();
        ActionResult result = new PdfViewerAction(t -> List.of(thesis.toString(), "gone.pdf"), pdfs -> {
            opened.addAll(pdfs);
            return ActionResult.success("thesis.pdf");
        }).run(task(List.of(dir.toString())));
        assertThat(opened).containsExactly(thesis);
        assertThat(result.ok()).isFalse();
        assertThat(result.detail()).isEqualTo("thesis.pdf; not found: gone.pdf");
    }

    @Test
    void relativeEntryWithoutFolderIsNotFound() {
        ActionResult result = new PdfViewerAction(t -> List.of("thesis.pdf"),
                pdfs -> ActionResult.success("opened")).run(task(List.of()));
        assertThat(result.ok()).isFalse();
        assertThat(result.detail()).isEqualTo("PDF not found: thesis.pdf");
    }

    @Test
    void configuredByTheFrontmatterList() {
        assertThat(TaskFileParser.frontmatterStrings("---\npdfs:\n  - a.pdf\n  - ''\n---\n", "pdfs"))
                .containsExactly("a.pdf");
        assertThat(new PdfViewerAction(t -> List.of(), pdfs -> ActionResult.success(""))
                .isConfigured(task(List.of()))).isFalse();
    }
}
