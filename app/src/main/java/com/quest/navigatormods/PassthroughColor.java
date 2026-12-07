/*
 * Copyright (C) 2026 Saurabh Nakkarike
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.quest.navigatormods;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/**
 * Root bridge to the {@code quest2ptcolor} Magisk module ({@code ptcolor} CLI).
 * Detects whether the module is installed and enabled, reads {@code tint.conf}, and applies changes
 * live via {@code su -c}.
 */
final class PassthroughColor {
    private static final String MODULE_DIR = "/data/adb/modules/quest2ptcolor";
    private static final String PT_BIN = MODULE_DIR + "/system/bin/ptcolor";
    private static final ExecutorService EXEC = Worker.single("qnm-ptcolor");

    enum Status { CHECKING, NOT_INSTALLED, DISABLED, READY }

    record State(
            Status status,
            boolean enabled,
            boolean gradient,
            String tintColor,
            float strength,
            float brightness,
            String c0Color,
            String c1Color,
            String c2Color
    ) {
        static State ofStatus(Status status) {
            return new State(status, true, false, "#FFD27D", 0.55f, 1.10f,
                    "#14426E", "#7FA6BD", "#FFE0A6");
        }
    }

    private PassthroughColor() {}

    static void probe(Consumer<State> callback) {
        EXEC.execute(() -> {
            State result = querySync();
            callback.accept(result);
        });
    }

    static void run(String args, Consumer<Boolean> callback) {
        EXEC.execute(() -> {
            String cmd = "if command -v ptcolor >/dev/null 2>&1; then ptcolor " + args
                    + "; else sh " + PT_BIN + " " + args + "; fi";
            int code = execExitCode(cmd);
            if (callback != null) callback.accept(code == 0);
        });
    }

    private static State querySync() {
        String script = "if [ ! -f " + MODULE_DIR + "/ptlib.sh ]; then echo STATUS=NOT_INSTALLED; exit 0; fi; "
                + "if [ -f " + MODULE_DIR + "/disable ]; then echo STATUS=DISABLED; exit 0; fi; "
                + ". " + MODULE_DIR + "/ptlib.sh && load_config && echo STATUS=READY && "
                + "echo ENABLED=$ENABLED && echo GRADIENT=$GRADIENT && "
                + "echo TINT_COLOR=$TINT_COLOR && echo STRENGTH=$STRENGTH && "
                + "echo BRIGHTNESS=$BRIGHTNESS && echo C0_COLOR=$C0_COLOR && "
                + "echo C1_COLOR=$C1_COLOR && echo C2_COLOR=$C2_COLOR";
        String out = execOutput(script);
        if (out == null) return State.ofStatus(Status.NOT_INSTALLED);

        Map<String, String> map = new HashMap<>();
        for (String line : out.split("\n")) {
            int eq = line.indexOf('=');
            if (eq > 0) map.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
        }
        String status = map.get("STATUS");
        if ("DISABLED".equals(status)) return State.ofStatus(Status.DISABLED);
        if (!"READY".equals(status)) return State.ofStatus(Status.NOT_INSTALLED);

        return new State(
                Status.READY,
                "1".equals(map.getOrDefault("ENABLED", "1")),
                "1".equals(map.getOrDefault("GRADIENT", "0")),
                map.getOrDefault("TINT_COLOR", "#FFD27D"),
                parseFloat(map.get("STRENGTH"), 0.55f),
                parseFloat(map.get("BRIGHTNESS"), 1.10f),
                map.getOrDefault("C0_COLOR", "#14426E"),
                map.getOrDefault("C1_COLOR", "#7FA6BD"),
                map.getOrDefault("C2_COLOR", "#FFE0A6")
        );
    }

    private static float parseFloat(String raw, float fallback) {
        if (raw == null || raw.isEmpty()) return fallback;
        try {
            return Float.parseFloat(raw);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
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
            return proc.waitFor() == 0 ? sb.toString() : null;
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            return null;
        }
    }

    private static int execExitCode(String cmd) {
        try {
            Process proc = new ProcessBuilder("su", "-c", cmd)
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                while (reader.readLine() != null) {
                    // Drain output so the child never receives SIGPIPE before exiting.
                }
            }
            return proc.waitFor();
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            return -1;
        }
    }
}
