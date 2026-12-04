package com.contextswitcher.local;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~pdf-viewer-action~1]
class SumatraPdfTest {

    @Test
    void anySumatraExecutableCounts() {
        assertThat(SumatraPdf.isSumatra("C:\\Program Files\\SumatraPDF\\SumatraPDF.exe")).isTrue();
        assertThat(SumatraPdf.isSumatra("C:\\src\\sumatrapdf\\out\\rel64\\SumatraPDF.exe")).isTrue();
        assertThat(SumatraPdf.isSumatra("C:\\Tools\\SumatraPDF-3.6-64.exe")).isTrue();
        assertThat(SumatraPdf.isSumatra("C:\\Windows\\explorer.exe")).isFalse();
    }

    @Test
    void processNameDropsTheExtension() {
        assertThat(SumatraPdf.processName(Path.of("SumatraPDF-3.6-64.exe"))).isEqualTo("SumatraPDF-3.6-64");
        assertThat(SumatraPdf.processName(Path.of("SumatraPDF"))).isEqualTo("SumatraPDF");
    }
}
