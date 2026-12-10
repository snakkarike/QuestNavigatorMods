package com.quest.navigatormods;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.ClipData;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import com.google.android.material.button.MaterialButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import com.google.android.material.slider.Slider;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.tabs.TabLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class SettingsActivity extends AppCompatActivity {
    private static final int ACCENT = 0xffa9c7ff;
    private static WeakReference<SettingsActivity> visible = new WeakReference<>(null);
    private static XposedService service;
    private static boolean listening;
    private SharedPreferences preferences;
    private LinearLayout content;
    private int selectedTab;
    private UiMode.Mode detectedMode = UiMode.Mode.DETECTING;
    private boolean viewingDockMode;
    private PassthroughColor.State ptSaved;
    private PassthroughColor.State ptDraft;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        visible = new WeakReference<>(this);
        if (!listening) {
            listening = true;
            XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
                @Override
                public void onServiceBind(XposedService bound) {
                    android.util.Log.i(QuestNavigatorMods.TAG, "XposedService bound: " + bound);
                    service = bound;
                    refresh();
                }

                @Override
                public void onServiceDied(XposedService dead) {
                    android.util.Log.w(QuestNavigatorMods.TAG, "XposedService died: " + dead);
                    if (service == dead) service = null;
                    refresh();
                }

                private void refresh() {
                    SettingsActivity activity = visible.get();
                    if (activity != null) activity.runOnUiThread(activity::showSettings);
                }
            });
        }
        showSettings();
        probeUiMode();
    }

    private void probeUiMode() {
        UiMode.probe(mode -> runOnUiThread(() -> {
            detectedMode = mode;
            if (mode == UiMode.Mode.DOCK) {
                viewingDockMode = true;
            } else if (mode == UiMode.Mode.NAVIGATOR) {
                viewingDockMode = false;
            }
            selectedTab = 0;
            showSettings();
        }));
    }

    private void showSettings() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xff14171d);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(32), dp(28), dp(32), dp(28));
        scroll.addView(content);
        setContentView(scroll);
        text("Quest Navigator", 28, Color.WHITE);

        try {
            preferences = service == null ? null : service.getRemotePreferences("settings");
        } catch (RuntimeException error) {
            android.util.Log.e(QuestNavigatorMods.TAG, "getRemotePreferences failed", error);
            preferences = null;
        }
        if (preferences == null) {
            section("Module not connected");
            text("Enable QuestNavigatorMods in your Xposed manager, select Quest Library and reopen this app.", 16, Color.WHITE);
            return;
        }

        restartButton();
        modeBanner();
        text("Settings save automatically. Restart Library to apply changes.", 15, 0xffb6bfce);

        TabLayout tabs = new TabLayout(this);
        tabs.setBackgroundColor(0xff14171d);
        tabs.setTabTextColors(0xffb6bfce, ACCENT);
        tabs.setSelectedTabIndicatorColor(ACCENT);
        tabs.setTabMode(TabLayout.MODE_SCROLLABLE);
        content.addView(tabs, new LinearLayout.LayoutParams(-1, -2));

        List<LinearLayout> pages = new ArrayList<>();
        String[] titles = viewingDockMode
                ? new String[]{"Dock Library", "Apps", "Passthrough"}
                : new String[]{"Grid", "Navigation", "Dock", "Apps", "Passthrough"};
        if (selectedTab >= titles.length) selectedTab = 0;
        for (int i = 0; i < titles.length; i++) {
            tabs.addTab(tabs.newTab().setText(titles[i]), i == selectedTab);
            LinearLayout page = new LinearLayout(this);
            page.setOrientation(LinearLayout.VERTICAL);
            page.setVisibility(i == selectedTab ? View.VISIBLE : View.GONE);
            content.addView(page, new LinearLayout.LayoutParams(-1, -2));
            pages.add(page);
        }
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                selectedTab = tab.getPosition();
                for (int i = 0; i < pages.size(); i++) {
                    pages.get(i).setVisibility(i == selectedTab ? View.VISIBLE : View.GONE);
                }
                scroll.scrollTo(0, 0);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        LinearLayout root = content;
        try {
            if (viewingDockMode) {
                content = pages.get(0);
                dockLibrarySection();

                content = pages.get(1);
                appsSection();

                content = pages.get(2);
                section("Passthrough color");
                passthroughColorSection();
            } else {
                content = pages.get(0);
                section("App grid");
                toggle("Customize grid", "custom_grid", true);
                toggle("Aligned rows", "aligned", true);
                slider("Columns", "columns", 4, 8, 6, value -> value + " columns");
                slider("Rows", "rows", 2, 6, 4, value -> value + " rows");
                text("Tiles shrink to fit the rows on a page. Raise the columns to fill the width again.",
                        14, 0xffb6bfce);
                slider("Page animation", "page_speed", 1, 4, 2, value -> value + "× speed");
                toggle("Separate folder grid", "custom_collection_grid", false);
                slider("Folder columns", "collection_columns", 4, 8, 6, value -> value + " columns");
                slider("Folder rows", "collection_rows", 2, 6, 4, value -> value + " rows");

                content = pages.get(1);
                section("Navigation");
                toggle("Expanded left tabs", "sidebar", true);
                text("Search and Sort remain available.", 14, 0xffb6bfce);
                toggle("Sidebar rows from the top", "top_sidebar", true);
                text("On, the rows start from the top, dropped clear of it, and hold still when Sort comes "
                        + "and goes. Off, Library centres them and they shift by half a row.", 14, 0xffb6bfce);
                defaultTabButton();
                collectionBarButton();
                toggle("Hide Horizon+ banner", "hide_horizon_plus_banner", false);
                toggle("Pin to top menu entry", "pinning", false);
                text("Off by default: Library already has its own pin to top.", 14, 0xffb6bfce);
                section("Sidebar tabs");
                text("Off hides the tab. Search and Sort always stay, and a tab this Library does not "
                        + "have, or has nothing to put in, is a switch that does nothing.", 14, 0xffb6bfce);
                for (String tab : Hidden.TABS) toggle(Hidden.label(tab), Hidden.tabKey(tab), Hidden.tabShown(tab));

                content = pages.get(2);
                section("Bottom bar");
                text("Use each switch to show or hide an item. Long-press and drag a row to reorder it.",
                        14, 0xffb6bfce);
                bottomBarEditor();
                submenu("Status indicators", () -> {
                    toggle("Battery percentage", "battery_percentage", false);
                    for (String item : Hidden.STATUS_INDICATORS) {
                        toggle(Hidden.label(item), Hidden.statusKey(item), true);
                    }
                });
                submenu("Wayfinder menu", () -> {
                    text("Show, hide, or long-press and drag to reorder Wayfinder menu items.", 14, 0xffb6bfce);
                    wayfinderEditor();
                });

                content = pages.get(3);
                appsSection();

                content = pages.get(4);
                section("Passthrough color");
                passthroughColorSection();
            }
        } finally {
            content = root;
        }
    }

    private void modeBanner() {
        String detectedLabel = switch (detectedMode) {
            case DETECTING -> "Detecting UI mode…";
            case DOCK -> "Detected: Dock mode (com.oculus.systemux)";
            case NAVIGATOR -> "Detected: Navigator mode (com.oculus.panelapp.library)";
            case UNKNOWN -> "UI mode not auto-detected (select below)";
        };
        TextView info = text(detectedLabel, 13, ACCENT);
        info.setPadding(0, dp(4), 0, dp(4));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.bottomMargin = dp(6);

        MaterialButton navBtn = new MaterialButton(this);
        navBtn.setText((!viewingDockMode ? "✓ " : "") + "Navigator mods");
        navBtn.setAllCaps(false);
        navBtn.setEnabled(viewingDockMode);
        navBtn.setOnClickListener(v -> {
            viewingDockMode = false;
            selectedTab = 0;
            showSettings();
        });
        LinearLayout.LayoutParams navLp = new LinearLayout.LayoutParams(0, -2, 1f);
        navLp.rightMargin = dp(6);
        row.addView(navBtn, navLp);

        MaterialButton dockBtn = new MaterialButton(this);
        dockBtn.setText((viewingDockMode ? "✓ " : "") + "Dock mods");
        dockBtn.setAllCaps(false);
        dockBtn.setEnabled(!viewingDockMode);
        dockBtn.setOnClickListener(v -> {
            viewingDockMode = true;
            selectedTab = 0;
            showSettings();
        });
        LinearLayout.LayoutParams dockLp = new LinearLayout.LayoutParams(0, -2, 1f);
        dockLp.leftMargin = dp(6);
        row.addView(dockBtn, dockLp);

        content.addView(row, rowLp);
    }

    private void dockLibrarySection() {
        section("Dock mode Library (SystemUX)");
        text("Requires com.oculus.systemux enabled in LSPosed scope.", 14, 0xffb6bfce);
        toggle("Customize Dock Library grid", "dock_custom_grid", false);
        slider("Dock grid columns", "dock_columns", 3, 7, 4, value -> value + " columns");
        section("Hide tabs & banners");
        toggle("Hide Quest+ in Library", "dock_hide_quest_plus", false);
        toggle("Hide Worlds in Library", "dock_hide_worlds", false);
        toggle("Hide PC tab in Library", "dock_hide_pc_tab", false);
        toggle("Hide Edu banner", "dock_hide_edu_banner", false);
    }

    private void appsSection() {
        section("Hiding apps");
        toggle("Allow hiding any app", "hide_any_app", true);
        text("Library will not offer Hide on Store, Chats or the other system apps. On, every tile's "
                + "menu offers it, and the Hidden section unhides them again.", 14, 0xffb6bfce);
        toggle("One-click hide (skip confirmation)", "one_click_hide", false);
        section("Sideloaded apps");
        toggle("Move launcher apps into the library", "promote_apps", true);
        toggle("High-resolution original icons", "high_res_icons", true);
        toggle("Store names and artwork", "store_metadata", true);
        text("Looks up names and store artwork for sideloaded apps in the community catalogue and "
                + "saves them. They appear the next time Library asks for the app.", 14, 0xffb6bfce);
        toggle("Prefer square cover art", "store_covers", true);
        text("On, tiles use the store's square art, as they do for store apps; off, they use the "
                + "store icon. The other one, then the app's own icon, fill in where it is "
                + "missing.", 14, 0xffb6bfce);
        submenu("Keep in Unknown Sources", () -> excludedSideloadedEditor());
        clearArtworkButton();
        section("App safety");
        toggle("Hide “Restore App” warning", "hide_unofficial_dialog", true);
        text("Stops the app manager's warning that a store app has been sideloaded or modified. "
                + "It takes effect on the app's next launch; the first time needs a reboot.", 14, 0xffb6bfce);
    }

    /**
     * A collapsible group. The body draws into the panel rather than the page, so the toggle and
     * slider helpers work inside one unchanged.
     */
    private void submenu(String title, Runnable body) {
        TextView header = text("\u25b8  " + title, 16, Color.WHITE);
        header.setPadding(0, dp(12), 0, dp(12));
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), 0, 0, dp(10));
        panel.setVisibility(View.GONE);
        LinearLayout page = content;
        content = panel;
        body.run();
        content = page;
        content.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        header.setOnClickListener(view -> {
            boolean open = panel.getVisibility() != View.VISIBLE;
            panel.setVisibility(open ? View.VISIBLE : View.GONE);
            header.setText((open ? "\u25be  " : "\u25b8  ") + title);
        });
    }

    private void clearArtworkButton() {
        MaterialButton clear = new MaterialButton(this);
        clear.setText("Clear saved artwork");
        clear.setAllCaps(false);
        clear.setOnClickListener(view -> {
            try {
                preferences.edit().putLong("clear_artwork_request", System.currentTimeMillis()).apply();
                Toast.makeText(this, "Saved artwork cleared. Reopen Library.", Toast.LENGTH_SHORT).show();
            } catch (RuntimeException error) {
                Toast.makeText(this, "Xposed connection lost. Reopen settings.", Toast.LENGTH_LONG).show();
            }
        });
        content.addView(clear, new LinearLayout.LayoutParams(-1, dp(64)));
    }

    private void restartButton() {
        MaterialButton restart = new MaterialButton(this);
        restart.setText("Kill launcher");
        restart.setAllCaps(false);
        restart.setOnClickListener(view -> {
            try {
                preferences.edit().putLong("restart_request", System.currentTimeMillis()).apply();
                Toast.makeText(this, "Kill request sent. Reopen Library.", Toast.LENGTH_SHORT).show();
            } catch (RuntimeException error) {
                Toast.makeText(this, "Xposed connection lost. Reopen settings.", Toast.LENGTH_LONG).show();
            }
        });
        content.addView(restart, new LinearLayout.LayoutParams(-1, dp(64)));
    }

    private void toggle(String title, String key, boolean defaultValue) {
        MaterialSwitch control = new MaterialSwitch(this);
        control.setText(title);
        control.setTextSize(16);
        control.setTextColor(Color.WHITE);
        control.setPadding(0, dp(8), 0, dp(8));
        control.setMinHeight(dp(52));
        control.setChecked(preferences.getBoolean(key, defaultValue));
        control.setOnCheckedChangeListener((button, checked) -> preferences.edit().putBoolean(key, checked).apply());
        content.addView(control, new LinearLayout.LayoutParams(-1, -2));
    }

    private void bottomBarEditor() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        content.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        List<String> order = new ArrayList<>(Hidden.buttonOrder(
                preferences.getString(Hidden.BUTTON_ORDER_KEY, null)));
        drawBottomBarEditor(panel, order);
        panel.setOnDragListener((view, event) -> reorderDrag(panel, order, Hidden.BUTTON_ORDER_KEY, event));

        MaterialButton addDivider = new MaterialButton(this);
        addDivider.setText("Add divider");
        addDivider.setAllCaps(false);
        addDivider.setOnClickListener(view -> {
            int n = 2;
            while (order.contains("DIVIDER_" + n)) n++;
            String next = "DIVIDER_" + n;
            int wayfinder = order.indexOf("WAYFINDER");
            order.add(wayfinder < 0 ? order.size() : wayfinder, next);
            preferences.edit()
                    .putBoolean(Hidden.buttonKey(next), true)
                    .putString(Hidden.BUTTON_ORDER_KEY, String.join(",", order))
                    .apply();
            drawBottomBarEditor(panel, order);
        });
        content.addView(addDivider, new LinearLayout.LayoutParams(-1, dp(56)));
    }

    private void drawBottomBarEditor(LinearLayout panel, List<String> order) {
        panel.removeAllViews();
        for (String item : order) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setTag(item);
            MaterialSwitch control = new MaterialSwitch(this);
            control.setText(Hidden.label(item));
            control.setTextSize(16);
            control.setTextColor(Color.WHITE);
            control.setChecked(preferences.getBoolean(
                    Hidden.buttonKey(item), Hidden.buttonShown(item)));
            control.setOnCheckedChangeListener((button, checked) ->
                    preferences.edit().putBoolean(Hidden.buttonKey(item), checked).apply());
            row.addView(control, new LinearLayout.LayoutParams(0, dp(56), 1));
            if (Hidden.isExtraDivider(item)) {
                TextView remove = new TextView(this);
                remove.setText("✕");
                remove.setTextSize(20);
                remove.setTextColor(0xffb6bfce);
                remove.setGravity(Gravity.CENTER);
                remove.setOnClickListener(view -> {
                    order.remove(item);
                    preferences.edit()
                            .remove(Hidden.buttonKey(item))
                            .putString(Hidden.BUTTON_ORDER_KEY, String.join(",", order))
                            .apply();
                    drawBottomBarEditor(panel, order);
                });
                row.addView(remove, new LinearLayout.LayoutParams(dp(48), dp(56)));
            }
            TextView handle = new TextView(this);
            handle.setText("☰");
            handle.setTextSize(24);
            handle.setTextColor(0xffb6bfce);
            handle.setGravity(Gravity.CENTER);
            row.addView(handle, new LinearLayout.LayoutParams(dp(56), dp(56)));
            View.OnLongClickListener drag = view -> {
                row.startDragAndDrop(ClipData.newPlainText("bottom-bar-item", item),
                        new View.DragShadowBuilder(row), item, 0);
                return true;
            };
            row.setOnLongClickListener(drag);
            handle.setOnLongClickListener(drag);
            panel.addView(row, new LinearLayout.LayoutParams(-1, dp(56)));
        }
    }

    private boolean reorderDrag(LinearLayout panel, List<String> order, String key, DragEvent event) {
        if (!(event.getLocalState() instanceof String item) || !order.contains(item)) return false;
        if (event.getAction() == DragEvent.ACTION_DRAG_LOCATION) {
            int from = order.indexOf(item);
            int to = panel.getChildCount() - 1;
            for (int i = 0; i < panel.getChildCount(); i++) {
                View child = panel.getChildAt(i);
                if (event.getY() < child.getTop() + child.getHeight() / 2f) {
                    to = i;
                    break;
                }
            }
            if (to != from) {
                View row = panel.getChildAt(from);
                panel.removeViewAt(from);
                panel.addView(row, to);
                order.remove(from);
                order.add(to, item);
                preferences.edit().putString(key, String.join(",", order)).apply();
            }
        }
        return true;
    }

    private void slider(String title, String key, int minimum, int maximum, int defaultValue,
                        IntFunction<String> label) {
        int value = preferences.getInt(key, defaultValue);
        TextView caption = text(title + " · " + label.apply(value), 16, Color.WHITE);
        Slider slider = new Slider(this);
        slider.setValueFrom(minimum);
        slider.setValueTo(maximum);
        slider.setStepSize(1);
        slider.setValue(Math.max(minimum, Math.min(maximum, value)));
        slider.setContentDescription(title);
        slider.setLabelFormatter(number -> label.apply((int) number));
        slider.addOnChangeListener((bar, number, fromUser) -> {
            caption.setText(title + " · " + label.apply((int) number));
            if (fromUser) preferences.edit().putInt(key, (int) number).apply();
        });
        content.addView(slider, new LinearLayout.LayoutParams(-1, dp(56)));
    }

    private void section(String title) {
        TextView label = text(title, 14, ACCENT);
        label.setTypeface(null, Typeface.BOLD);
        label.setPadding(0, dp(22), 0, dp(6));
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(0, 0, 0, dp(8));
        content.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return view;
    }

    private void defaultTabButton() {
        List<String> values = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        values.add("DEFAULT");
        labels.add("Default");
        values.add("REMEMBER");
        labels.add("Remember last");
        for (String tab : Hidden.TABS) {
            values.add(tab);
            labels.add(Hidden.label(tab));
        }
        choiceButton("Default tab", "default_tab", "DEFAULT", values, labels);
    }

    private void collectionBarButton() {
        choiceButton("System bar in folders", "collection_system_bar", "DEFAULT",
                List.of("DEFAULT", "SHOW", "HIDE"),
                List.of("Default", "Always show", "Always hide"));
    }

    private void choiceButton(String title, String key, String defaultValue,
                              List<String> values, List<String> labels) {
        MaterialButton button = new MaterialButton(this);
        Runnable updateText = () -> {
            String current = preferences.getString(key, defaultValue);
            int idx = values.indexOf(current);
            button.setText(title + ": " + (idx >= 0 ? labels.get(idx) : current));
        };
        updateText.run();
        button.setAllCaps(false);
        button.setOnClickListener(view -> new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    preferences.edit().putString(key, values.get(which)).apply();
                    updateText.run();
                })
                .show());
        content.addView(button, new LinearLayout.LayoutParams(-1, dp(56)));
    }

    private void wayfinderEditor() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        content.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        List<String> order = new ArrayList<>(Hidden.wayfinderOrder(
                preferences.getString(Hidden.WAYFINDER_ORDER_KEY, null)));
        for (String item : order) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setTag(item);
            MaterialSwitch control = new MaterialSwitch(this);
            control.setText(Hidden.label(item));
            control.setTextSize(16);
            control.setTextColor(Color.WHITE);
            control.setChecked(preferences.getBoolean(Hidden.wayfinderKey(item), true));
            control.setOnCheckedChangeListener((button, checked) ->
                    preferences.edit().putBoolean(Hidden.wayfinderKey(item), checked).apply());
            row.addView(control, new LinearLayout.LayoutParams(0, dp(56), 1));
            TextView handle = new TextView(this);
            handle.setText("☰");
            handle.setTextSize(24);
            handle.setTextColor(0xffb6bfce);
            handle.setGravity(Gravity.CENTER);
            row.addView(handle, new LinearLayout.LayoutParams(dp(56), dp(56)));
            View.OnLongClickListener drag = view -> {
                row.startDragAndDrop(ClipData.newPlainText("wayfinder-item", item),
                        new View.DragShadowBuilder(row), item, 0);
                return true;
            };
            row.setOnLongClickListener(drag);
            handle.setOnLongClickListener(drag);
            panel.addView(row, new LinearLayout.LayoutParams(-1, dp(56)));
        }
        panel.setOnDragListener((view, event) -> reorderDrag(panel, order, Hidden.WAYFINDER_ORDER_KEY, event));
    }

    private List<ResolveInfo> launcherApps(boolean sideloadedOnly) {
        PackageManager pm = getPackageManager();
        Map<String, ResolveInfo> byPkg = new HashMap<>();
        for (String cat : new String[]{Intent.CATEGORY_INFO, Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER}) {
            for (ResolveInfo info : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                if (info.activityInfo == null || !info.activityInfo.exported) continue;
                ApplicationInfo app = info.activityInfo.applicationInfo;
                if (app == null || (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
                if (sideloadedOnly) {
                    try {
                        if ("com.oculus.ocms".equals(pm.getInstallSourceInfo(app.packageName).getInstallingPackageName())) {
                            continue;
                        }
                    } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
                }
                byPkg.putIfAbsent(app.packageName, info);
            }
        }
        List<ResolveInfo> list = new ArrayList<>(byPkg.values());
        list.sort(Comparator.comparing(r -> r.loadLabel(pm).toString(), String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    private void excludedSideloadedEditor() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = launcherApps(true);
        if (apps.isEmpty()) {
            text("No sideloaded launcher apps found.", 14, 0xffb6bfce);
            return;
        }
        for (ResolveInfo info : apps) {
            String pkg = info.activityInfo.packageName;
            MaterialSwitch control = new MaterialSwitch(this);
            control.setText(info.loadLabel(pm) + " (" + pkg + ")");
            control.setTextSize(15);
            control.setTextColor(Color.WHITE);
            control.setMinHeight(dp(52));
            Set<String> current = preferences.getStringSet("excluded_sideloaded", Set.of());
            control.setChecked(current.contains(pkg));
            control.setOnCheckedChangeListener((button, checked) -> {
                Set<String> next = new HashSet<>(preferences.getStringSet("excluded_sideloaded", Set.of()));
                if (checked) next.add(pkg);
                else next.remove(pkg);
                preferences.edit().putStringSet("excluded_sideloaded", next).apply();
            });
            content.addView(control, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private static final String[] COLOR_SWATCHES = {
            "#FFFFFF", "#FFD27D", "#FFB347", "#FF8C42",
            "#FF4444", "#FF6699", "#D946EF", "#B388FF",
            "#A8C8FF", "#66CCFF", "#22D3EE", "#55FF88",
            "#A3E635", "#D4A373", "#14426E", "#1B0B54"
    };

    private record PtPreset(String label, boolean gradient, String tint, float strength, float brightness,
                            String c0, String c1, String c2) {}

    private static final PtPreset[] PT_PRESETS = {
            new PtPreset("Warm", false, "#FFD27D", 0.55f, 1.10f, "#14426E", "#7FA6BD", "#FFE0A6"),
            new PtPreset("Amber", false, "#FFB347", 0.80f, 1.15f, "#14426E", "#7FA6BD", "#FFE0A6"),
            new PtPreset("Cool", false, "#A8C8FF", 0.50f, 1.05f, "#14426E", "#7FA6BD", "#FFE0A6"),
            new PtPreset("Ice", false, "#66CCFF", 0.80f, 1.10f, "#14426E", "#7FA6BD", "#FFE0A6"),
            new PtPreset("Night Vision", false, "#55FF88", 1.00f, 1.00f, "#14426E", "#7FA6BD", "#FFE0A6"),
            new PtPreset("Neon Pink", false, "#FF6699", 1.00f, 1.00f, "#14426E", "#7FA6BD", "#FFE0A6"),
            new PtPreset("Darkroom Red", false, "#FF4444", 0.85f, 1.00f, "#14426E", "#7FA6BD", "#FFE0A6"),
            new PtPreset("Violet", false, "#B388FF", 0.75f, 1.05f, "#14426E", "#7FA6BD", "#FFE0A6"),
            new PtPreset("Multitone (Gradient)", true, "#FFD27D", 0.55f, 1.05f, "#14426E", "#7FA6BD", "#FFE0A6"),
            new PtPreset("Sunset (Gradient)", true, "#FFD27D", 0.55f, 1.10f, "#2B1055", "#D64550", "#FFD166"),
            new PtPreset("Cyberpunk (Gradient)", true, "#FFD27D", 0.55f, 1.05f, "#120458", "#FF00A0", "#00F0FF"),
            new PtPreset("Thermal (Gradient)", true, "#FFD27D", 0.55f, 1.10f, "#1B0B54", "#E63946", "#FFF3B0"),
            new PtPreset("Ocean (Gradient)", true, "#FFD27D", 0.55f, 1.10f, "#072540", "#1B7F8E", "#A8F9FF")
    };

    private void passthroughColorSection() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        content.addView(container, new LinearLayout.LayoutParams(-1, -2));
        renderPassthroughStatus(container, PassthroughColor.State.ofStatus(PassthroughColor.Status.CHECKING));
        PassthroughColor.probe(state -> runOnUiThread(() -> {
            ptSaved = state;
            ptDraft = state;
            renderPassthroughStatus(container, state);
        }));
    }

    private void renderPassthroughStatus(LinearLayout container, PassthroughColor.State state) {
        container.removeAllViews();
        LinearLayout saved = content;
        content = container;
        try {
            if (state.status() == PassthroughColor.Status.CHECKING) {
                text("Checking for Quest 2 Passthrough Colorizer Magisk module…", 14, 0xffb6bfce);
                return;
            }
            if (state.status() != PassthroughColor.Status.READY) {
                text(state.status() == PassthroughColor.Status.DISABLED
                        ? "Quest 2 Passthrough Colorizer Magisk module is disabled in Magisk."
                        : "Quest 2 Passthrough Colorizer Magisk module not detected (or root access denied).",
                        14, 0xffb6bfce);
                MaterialButton retry = new MaterialButton(this);
                retry.setText("Retry detection");
                retry.setAllCaps(false);
                retry.setOnClickListener(v -> {
                    renderPassthroughStatus(container,
                            PassthroughColor.State.ofStatus(PassthroughColor.Status.CHECKING));
                    PassthroughColor.probe(next -> runOnUiThread(() -> {
                        ptSaved = next;
                        ptDraft = next;
                        renderPassthroughStatus(container, next);
                    }));
                });
                content.addView(retry, new LinearLayout.LayoutParams(-1, dp(52)));
                return;
            }

            boolean dirty = ptSaved != null && !ptSaved.equals(state);

            // Live color preview bar
            View preview = new View(this);
            preview.setBackground(makePreviewDrawable(state));
            LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(-1, dp(36));
            previewLp.bottomMargin = dp(8);
            content.addView(preview, previewLp);

            String summary = !state.enabled()
                    ? "Stock greyscale (tint disabled)"
                    : state.gradient()
                    ? String.format(java.util.Locale.US, "3-stop gradient · %s → %s → %s · %.2f×",
                            state.c0Color(), state.c1Color(), state.c2Color(), state.brightness())
                    : String.format(java.util.Locale.US, "Flat tint · %s · strength %.2f · %.2f×",
                            state.tintColor(), state.strength(), state.brightness());
            text(summary + (dirty ? "  [Pending — tap Apply live]" : ""),
                    13, dirty ? ACCENT : 0xffb6bfce);

            MaterialSwitch enabledSwitch = new MaterialSwitch(this);
            enabledSwitch.setText("Enable passthrough tint");
            enabledSwitch.setTextSize(16);
            enabledSwitch.setTextColor(Color.WHITE);
            enabledSwitch.setMinHeight(dp(50));
            enabledSwitch.setChecked(state.enabled());
            enabledSwitch.setOnCheckedChangeListener((button, checked) ->
                    updateDraft(container, new PassthroughColor.State(
                            state.status(), checked, state.gradient(), state.tintColor(),
                            state.strength(), state.brightness(),
                            state.c0Color(), state.c1Color(), state.c2Color())));
            content.addView(enabledSwitch, new LinearLayout.LayoutParams(-1, -2));

            MaterialSwitch gradSwitch = new MaterialSwitch(this);
            gradSwitch.setText("3-stop gradient mode");
            gradSwitch.setTextSize(16);
            gradSwitch.setTextColor(Color.WHITE);
            gradSwitch.setMinHeight(dp(50));
            gradSwitch.setChecked(state.gradient());
            gradSwitch.setOnCheckedChangeListener((button, checked) ->
                    updateDraft(container, new PassthroughColor.State(
                            state.status(), true, checked, state.tintColor(),
                            state.strength(), state.brightness(),
                            state.c0Color(), state.c1Color(), state.c2Color())));
            content.addView(gradSwitch, new LinearLayout.LayoutParams(-1, -2));

            MaterialButton presetBtn = new MaterialButton(this);
            presetBtn.setText("Choose preset (flat & gradient)");
            presetBtn.setAllCaps(false);
            presetBtn.setOnClickListener(v -> showPresetDialog(container, state));
            content.addView(presetBtn, new LinearLayout.LayoutParams(-1, dp(50)));

            if (!state.gradient()) {
                colorRowButton(container, "Flat tint color", state.tintColor(), hex ->
                        updateDraft(container, new PassthroughColor.State(
                                state.status(), true, false, hex,
                                state.strength() < 0.05f ? 0.60f : state.strength(),
                                state.brightness(),
                                state.c0Color(), state.c1Color(), state.c2Color())));

                ptSlider(container, "Tint strength", 0.0f, 1.0f, state.strength(),
                        v -> String.format(java.util.Locale.US, "%.2f", v),
                        v -> updateDraft(container, new PassthroughColor.State(
                                state.status(), state.enabled(), state.gradient(), state.tintColor(),
                                v, state.brightness(),
                                state.c0Color(), state.c1Color(), state.c2Color())));
            } else {
                colorRowButton(container, "Shadows (C0)", state.c0Color(), hex ->
                        updateDraft(container, new PassthroughColor.State(
                                state.status(), true, true, state.tintColor(),
                                state.strength(), state.brightness(),
                                hex, state.c1Color(), state.c2Color())));
                colorRowButton(container, "Midtones (C1)", state.c1Color(), hex ->
                        updateDraft(container, new PassthroughColor.State(
                                state.status(), true, true, state.tintColor(),
                                state.strength(), state.brightness(),
                                state.c0Color(), hex, state.c2Color())));
                colorRowButton(container, "Highlights (C2)", state.c2Color(), hex ->
                        updateDraft(container, new PassthroughColor.State(
                                state.status(), true, true, state.tintColor(),
                                state.strength(), state.brightness(),
                                state.c0Color(), state.c1Color(), hex)));
            }

            ptSlider(container, "Passthrough brightness", 0.50f, 2.00f, state.brightness(),
                    v -> String.format(java.util.Locale.US, "%.2f×", v),
                    v -> updateDraft(container, new PassthroughColor.State(
                            state.status(), state.enabled(), state.gradient(), state.tintColor(),
                            state.strength(), v,
                            state.c0Color(), state.c1Color(), state.c2Color())));

            // Apply live + Reset to stock row (restarts mrsystemservice at most once)
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(-1, -2);
            actionsLp.topMargin = dp(8);

            MaterialButton applyBtn = new MaterialButton(this);
            applyBtn.setText(dirty ? "Apply live *" : "Apply live");
            applyBtn.setAllCaps(false);
            applyBtn.setEnabled(dirty);
            applyBtn.setOnClickListener(v -> applyPtState(container, state));
            LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(0, dp(52), 1f);
            applyLp.rightMargin = dp(8);
            actions.addView(applyBtn, applyLp);

            MaterialButton resetBtn = new MaterialButton(this);
            resetBtn.setText("Reset to stock");
            resetBtn.setAllCaps(false);
            resetBtn.setOnClickListener(v -> applyPtState(container, PassthroughColor.State.stock()));
            actions.addView(resetBtn, new LinearLayout.LayoutParams(0, dp(52), 1f));

            content.addView(actions, actionsLp);
        } finally {
            content = saved;
        }
    }

    private void updateDraft(LinearLayout container, PassthroughColor.State next) {
        ptDraft = next;
        container.post(() -> {
            if (ptDraft == next) renderPassthroughStatus(container, next);
        });
    }

    private void applyPtState(LinearLayout container, PassthroughColor.State desired) {
        Toast.makeText(this, "Applying passthrough color…", Toast.LENGTH_SHORT).show();
        PassthroughColor.apply(desired, ok -> runOnUiThread(() -> {
            Toast.makeText(this, ok ? "Passthrough color applied live" : "ptcolor apply failed",
                    Toast.LENGTH_SHORT).show();
            PassthroughColor.probe(next -> runOnUiThread(() -> {
                ptSaved = next;
                ptDraft = next;
                renderPassthroughStatus(container, next);
            }));
        }));
    }

    private GradientDrawable makePreviewDrawable(PassthroughColor.State state) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(10));
        gd.setStroke(dp(1), 0x44ffffff);
        if (!state.enabled()) {
            gd.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            gd.setColors(new int[]{0xff2a2a2a, 0xff808080, 0xffe0e0e0});
        } else if (state.gradient()) {
            gd.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            gd.setColors(new int[]{
                    parseColorSafe(state.c0Color(), 0xff14426E),
                    parseColorSafe(state.c1Color(), 0xff7FA6BD),
                    parseColorSafe(state.c2Color(), 0xffFFE0A6)
            });
        } else {
            gd.setColor(parseColorSafe(state.tintColor(), 0xffFFD27D));
        }
        return gd;
    }

    private void colorRowButton(LinearLayout container, String label, String hex,
                                java.util.function.Consumer<String> onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = dp(4);

        View swatch = new View(this);
        GradientDrawable dot = new GradientDrawable();
        dot.setCornerRadius(dp(8));
        dot.setColor(parseColorSafe(hex, Color.WHITE));
        dot.setStroke(dp(1), 0x66ffffff);
        swatch.setBackground(dot);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        swLp.rightMargin = dp(10);
        row.addView(swatch, swLp);

        MaterialButton btn = new MaterialButton(this);
        btn.setText(label + ": " + hex);
        btn.setAllCaps(false);
        btn.setOnClickListener(v -> showColorPickerDialog(label, hex, onPick));
        row.addView(btn, new LinearLayout.LayoutParams(0, dp(50), 1f));

        container.addView(row, rowLp);
    }

    private void showPresetDialog(LinearLayout container, PassthroughColor.State state) {
        String[] labels = new String[PT_PRESETS.length];
        for (int i = 0; i < PT_PRESETS.length; i++) labels[i] = PT_PRESETS[i].label();
        new AlertDialog.Builder(this)
                .setTitle("Passthrough preset")
                .setItems(labels, (d, which) -> {
                    PtPreset p = PT_PRESETS[which];
                    updateDraft(container, new PassthroughColor.State(
                            state.status(), true, p.gradient(), p.tint(), p.strength(),
                            p.brightness(), p.c0(), p.c1(), p.c2()));
                })
                .show();
    }

    private void showColorPickerDialog(String title, String initialHex,
                                       java.util.function.Consumer<String> onSave) {
        int initial = parseColorSafe(initialHex, 0xffFFD27D);
        final int[] rgb = {Color.red(initial), Color.green(initial), Color.blue(initial)};

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(12), dp(18), dp(4));

        View preview = new View(this);
        GradientDrawable previewBg = new GradientDrawable();
        previewBg.setCornerRadius(dp(10));
        previewBg.setStroke(dp(1), 0x66ffffff);
        previewBg.setColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
        preview.setBackground(previewBg);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(-1, dp(42));
        pLp.bottomMargin = dp(8);
        root.addView(preview, pLp);

        TextView hexLabel = new TextView(this);
        hexLabel.setTextColor(Color.WHITE);
        hexLabel.setTextSize(15);
        hexLabel.setTypeface(Typeface.MONOSPACE);
        hexLabel.setText(formatHex(rgb));
        hexLabel.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(hexLabel);

        // 4x4 quick swatch grid
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(-1, -2);
        gLp.topMargin = dp(8);
        gLp.bottomMargin = dp(8);

        Slider[] channelSliders = new Slider[3];
        Runnable syncUi = () -> {
            int color = Color.rgb(rgb[0], rgb[1], rgb[2]);
            previewBg.setColor(color);
            hexLabel.setText(formatHex(rgb));
            for (int c = 0; c < 3; c++) {
                if (channelSliders[c] != null && Math.round(channelSliders[c].getValue()) != rgb[c]) {
                    channelSliders[c].setValue(rgb[c]);
                }
            }
        };

        for (int r = 0; r < 4; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 4; c++) {
                String swHex = COLOR_SWATCHES[r * 4 + c];
                int swColor = parseColorSafe(swHex, Color.WHITE);
                View sw = new View(this);
                GradientDrawable swBg = new GradientDrawable();
                swBg.setCornerRadius(dp(8));
                swBg.setColor(swColor);
                swBg.setStroke(dp(1), 0x55ffffff);
                sw.setBackground(swBg);
                sw.setOnClickListener(v -> {
                    rgb[0] = Color.red(swColor);
                    rgb[1] = Color.green(swColor);
                    rgb[2] = Color.blue(swColor);
                    syncUi.run();
                });
                LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(36), 1f);
                sLp.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(sw, sLp);
            }
            grid.addView(row);
        }
        root.addView(grid, gLp);

        String[] chNames = {"Red", "Green", "Blue"};
        for (int i = 0; i < 3; i++) {
            int idx = i;
            TextView chCap = new TextView(this);
            chCap.setTextColor(0xffb6bfce);
            chCap.setTextSize(13);
            chCap.setText(chNames[idx] + ": " + rgb[idx]);
            root.addView(chCap);

            Slider s = new Slider(this);
            s.setValueFrom(0f);
            s.setValueTo(255f);
            s.setStepSize(1f);
            s.setValue(rgb[idx]);
            s.addOnChangeListener((bar, val, fromUser) -> {
                int iv = Math.round(val);
                chCap.setText(chNames[idx] + ": " + iv);
                if (fromUser) {
                    rgb[idx] = iv;
                    previewBg.setColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
                    hexLabel.setText(formatHex(rgb));
                }
            });
            channelSliders[idx] = s;
            root.addView(s, new LinearLayout.LayoutParams(-1, dp(44)));
        }

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(root)
                .setPositiveButton("Select", (d, w) -> onSave.accept(formatHex(rgb)))
                .setNeutralButton("Type hex", (d, w) -> showHexDialog(title, formatHex(rgb), onSave))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static String formatHex(int[] rgb) {
        return String.format(java.util.Locale.US, "#%02X%02X%02X", rgb[0], rgb[1], rgb[2]);
    }

    private static int parseColorSafe(String hex, int fallback) {
        if (hex == null || hex.isEmpty()) return fallback;
        try {
            return Color.parseColor(hex);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private void showHexDialog(String title, String initial, java.util.function.Consumer<String> onSave) {
        EditText input = new EditText(this);
        input.setHint("#FFD27D");
        input.setText(initial);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(input)
                .setPositiveButton("Select", (d, w) -> {
                    String hex = cleanHex(input.getText().toString());
                    if (hex == null) {
                        Toast.makeText(this, "Enter a 6-digit hex color like #FFD27D", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    onSave.accept(hex);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static String cleanHex(String raw) {
        String hex = raw.replaceAll("[^0-9A-Fa-f]", "");
        return hex.length() == 6 ? "#" + hex.toUpperCase(java.util.Locale.US) : null;
    }

    private interface FloatFormatter { String format(float value); }
    private interface FloatConsumer { void accept(float value); }

    private void ptSlider(LinearLayout container, String title, float min, float max, float current,
                          FloatFormatter label, FloatConsumer onCommit) {
        float clamped = Math.max(min, Math.min(max, Math.round(current * 20f) / 20f));
        TextView caption = text(title + " · " + label.format(clamped), 16, Color.WHITE);
        Slider slider = new Slider(this);
        slider.setValueFrom(min);
        slider.setValueTo(max);
        slider.setStepSize(0.05f);
        slider.setValue(clamped);
        slider.setContentDescription(title);
        slider.setLabelFormatter(label::format);
        slider.addOnChangeListener((bar, value, fromUser) ->
                caption.setText(title + " · " + label.format(value)));
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(Slider bar) {}

            @Override
            public void onStopTrackingTouch(Slider bar) {
                onCommit.accept(bar.getValue());
            }
        });
        container.addView(slider, new LinearLayout.LayoutParams(-1, dp(56)));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
