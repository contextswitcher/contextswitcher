package com.contextswitcher.terminal;

import java.util.List;

import com.pty4j.PtyProcess;
import com.pty4j.PtyProcessBuilder;
import com.pty4j.WinSize;
import com.techsenger.jeditermfx.core.util.TermSize;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static org.assertj.core.api.Assertions.assertThat;

/// A guest view of an app-owned session: it gets a copy of the output, its
/// input reaches the process, and the pty's size goes to whoever typed last.
// [utest->dsn~intellij-local-terminal~1]
@DisabledOnOs(OS.WINDOWS)
class PtyTtyConnectorGuestTest {

    @Test
    void guestSeesOutputTypesAndHoldsTheSizeUntilTheAppTypes() throws Exception {
        List<String> command = List.of("cat");
        PtyProcess process = new PtyProcessBuilder()
                .setCommand(command.toArray(String[]::new))
                .setConsole(false)
                .start();
        try {
            PtyTtyConnector connector = new PtyTtyConnector(process, command);
            connector.resize(new TermSize(100, 30));
            StringBuilder copied = new StringBuilder();
            connector.copyOutput(copied::append);

            connector.guestResize(80, 20);
            connector.guestWrite("from-ide\r");
            StringBuilder read = new StringBuilder();
            char[] buffer = new char[256];
            while (!read.toString().contains("from-ide")) {
                int n = connector.read(buffer, 0, buffer.length);
                read.append(buffer, 0, n);
            }
            assertThat(copied.toString()).as("the guest got what the widget got").isEqualTo(read.toString());
            Thread.sleep(400);
            assertThat(size(process)).as("the guest's size, after the redraw nudge").isEqualTo("80x20");

            connector.write("x");
            assertThat(size(process)).as("the app typed: its size again").isEqualTo("100x30");

            connector.guestWrite("y");
            assertThat(size(process)).as("the guest typed: its size again").isEqualTo("80x20");
        } finally {
            process.destroy();
        }
    }

    private static String size(PtyProcess process) throws java.io.IOException {
        WinSize size = process.getWinSize();
        return size.getColumns() + "x" + size.getRows();
    }
}
