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
import java.util.Locale;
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
    private static final String CONF_FILE = MODULE_DIR + "/tint.conf";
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

        static State stock() {
            return new State(Status.READY, false, false, "#FFFFFF", 0.0f, 1.0f,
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

    /**
     * Writes all config values to {@code tint.conf} in one shell call and runs {@code ptcolor apply}
     * once, so {@code mrsystemservice} is restarted at most once per Apply.
     */
    static void apply(State desired, Consumer<Boolean> callback) {
        EXEC.execute(() -> {
            StringBuilder script = new StringBuilder();
            script.append("CONF=").append(CONF_FILE).append("; ");
            script.append("set_kv() { grep -q \"^$1=\" \"$CONF\" 2>/dev/null ")
                    .append("&& sed -i \"s|^$1=.*|$1=$2|\" \"$CONF\" ")
                    .append("|| echo \"$1=$2\" >>\"$CONF\"; }; ");
            script.append("set_kv ENABLED ").append(desired.enabled() ? "1" : "0").append("; ");
            script.append("set_kv GRADIENT ").append(desired.gradient() ? "1" : "0").append("; ");
            script.append("set_kv TINT_COLOR '").append(safeHex(desired.tintColor(), "#FFD27D")).append("'; ");
            script.append("set_kv STRENGTH ").append(formatFloat(desired.strength(), 0f, 1f)).append("; ");
            script.append("set_kv BRIGHTNESS ").append(formatFloat(desired.brightness(), 0.5f, 2f)).append("; ");
            script.append("set_kv C0_COLOR '").append(safeHex(desired.c0Color(), "#14426E")).append("'; ");
            script.append("set_kv C1_COLOR '").append(safeHex(desired.c1Color(), "#7FA6BD")).append("'; ");
            script.append("set_kv C2_COLOR '").append(safeHex(desired.c2Color(), "#FFE0A6")).append("'; ");
            script.append("if command -v ptcolor >/dev/null 2>&1; then ptcolor apply; else sh ")
                    .append(PT_BIN).append(" apply; fi");
            int code = execExitCode(script.toString());
            if (callback != null) callback.accept(code == 0);
        });
    }

    private static String safeHex(String raw, String fallback) {
        if (raw == null) return fallback;
        String hex = raw.replaceAll("[^0-9A-Fa-f]", "");
        return hex.length() == 6 ? "#" + hex.toUpperCase(Locale.US) : fallback;
    }

    private static String formatFloat(float value, float min, float max) {
        float clamped = Math.max(min, Math.min(max, value));
        return String.format(Locale.US, "%.2f", clamped);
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
                "1".equals(nonEmpty(map.get("ENABLED"), "1")),
                "1".equals(nonEmpty(map.get("GRADIENT"), "0")),
                safeHex(map.get("TINT_COLOR"), "#FFD27D"),
                parseFloat(map.get("STRENGTH"), 0.55f),
                parseFloat(map.get("BRIGHTNESS"), 1.10f),
                safeHex(map.get("C0_COLOR"), "#14426E"),
                safeHex(map.get("C1_COLOR"), "#7FA6BD"),
                safeHex(map.get("C2_COLOR"), "#FFE0A6")
        );
    }

    private static String nonEmpty(String raw, String fallback) {
        return raw == null || raw.isEmpty() ? fallback : raw;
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
