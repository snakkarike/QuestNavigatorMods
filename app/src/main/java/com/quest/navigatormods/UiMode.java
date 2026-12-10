package com.quest.navigatormods;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/**
 * Detects whether the headset is currently running in Navigator mode ({@code
 * com.oculus.panelapp.library}) or classic Dock mode ({@code com.oculus.systemux}).
 */
final class UiMode {
    enum Mode { DETECTING, NAVIGATOR, DOCK, UNKNOWN }

    private static final ExecutorService EXEC = Worker.single("qnm-uimode");

    private UiMode() {}

    static void probe(Consumer<Mode> callback) {
        EXEC.execute(() -> callback.accept(detectSync()));
    }

    private static Mode detectSync() {
        String out = execOutput("dumpsys window windows | grep -E 'AnytimeUIActivity|NavigatorLibraryActivity|SystemBarActivity|systemux/com\\.oculus\\.panelapp\\.library'");
        if (out == null || out.isEmpty()) return Mode.UNKNOWN;
        if (out.contains("NavigatorLibraryActivity") || out.contains("SystemBarActivity")) {
            return Mode.NAVIGATOR;
        }
        if (out.contains("AnytimeUIActivity") || out.contains("systemux/com.oculus.panelapp.library.LibraryActivity")) {
            return Mode.DOCK;
        }
        return Mode.UNKNOWN;
    }

    private static String execOutput(String cmd) {
        try {
            Process proc = new ProcessBuilder("su", "-c", cmd)
                    .redirectErrorStream(true)
                    .start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                for (String line; (line = reader.readLine()) != null; ) {
                    sb.append(line).append('\n');
                }
            }
            proc.waitFor();
            return sb.toString();
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            return null;
        }
    }
}
