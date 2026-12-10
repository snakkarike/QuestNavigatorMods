package com.quest.navigatormods;

import android.content.SharedPreferences;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.TextView;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.enums.StringMatchType;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.WeakHashMap;

/**
 * Hooks for classic Dock mode ({@code com.oculus.systemux}): feature gates (Quest+, Worlds, PC tab,
 * Edu banner) and {@code LibraryRecyclerView} grid column count.
 */
final class SystemUxMods {
    private static final String GATE_ANCHOR = "oculus_systemux:oculus_enable_quest_plus_in_library";
    private static final String SPAN_LOOKUP_ANCHOR = "LibrarySpanSizeLookup";
    private static final String OC_RV = "com.oculus.ocui.view.list.OCRecyclerView";
    private static final String GRID_MANAGER =
            "com.oculus.panelapp.library.tabinfra.views.tabs.apps.LibraryRecyclerView$initialize$manager$1";
    private static final String ALL_GRID_MANAGER =
            "com.oculus.panelapp.library.tabinfra.views.tabs.all.LibraryAllTabView$createLayoutManager$layoutManager$1";

    private final QuestNavigatorMods module;
    private final SharedPreferences settings;
    private final WeakHashMap<View, int[]> origTileSizes = new WeakHashMap<>();
    private SharedPreferences.OnSharedPreferenceChangeListener settingsListener;

    SystemUxMods(QuestNavigatorMods module, SharedPreferences settings) {
        this.module = module;
        this.settings = settings;
    }

    void install(ClassLoader loader, String apkPath) {
        settingsListener = (prefs, key) -> {
            if ("restart_request".equals(key)) {
                android.os.Process.killProcess(android.os.Process.myPid());
            }
        };
        settings.registerOnSharedPreferenceChangeListener(settingsListener);
        boolean customGrid = settings.getBoolean("dock_custom_grid", false);
        int cols = settings.getInt("dock_columns", 4);
        Log.i(QuestNavigatorMods.TAG, "SystemUX install: dock_custom_grid=" + customGrid + " dock_columns=" + cols);
        module.say(Log.INFO, QuestNavigatorMods.TAG,
                "SystemUX install: dock_custom_grid=" + customGrid + " dock_columns=" + cols);
        try {
            System.loadLibrary("dexkit");
            try (DexKitBridge dex = DexKitBridge.create(loader, true)) {
                hookFeatureGates(loader, dex);
                hookGridColumns(loader, dex);
            }
        } catch (Throwable error) {
            module.say(Log.WARN, QuestNavigatorMods.TAG, "SystemUX hook failed", error);
        }
    }

    private void hookFeatureGates(ClassLoader loader, DexKitBridge dex) throws Exception {
        boolean hideQuestPlus = settings.getBoolean("dock_hide_quest_plus", false);
        boolean hideWorlds = settings.getBoolean("dock_hide_worlds", false);
        boolean hidePc = settings.getBoolean("dock_hide_pc_tab", false);
        boolean hideEdu = settings.getBoolean("dock_hide_edu_banner", false);
        if (!hideQuestPlus && !hideWorlds && !hidePc && !hideEdu) return;

        var methods = dex.findMethod(FindMethod.create().matcher(MethodMatcher.create().usingStrings(GATE_ANCHOR)));
        if (methods.isEmpty()) throw new IllegalStateException("Missing SystemUX gate anchor");
        MethodData anchor = methods.get(0);
        Method gateReader = null;
        for (var invoked : anchor.getInvokes()) {
            if (invoked.getName().startsWith("<")) continue;
            Method m = invoked.getMethodInstance(loader);
            if (!Modifier.isStatic(m.getModifiers()) && m.getReturnType() == boolean.class
                    && Arrays.equals(m.getParameterTypes(), new Class<?>[]{String.class})) {
                gateReader = m;
                break;
            }
        }
        if (gateReader == null) throw new IllegalStateException("Missing SystemUX gate reader");
        module.hook(gateReader).intercept(chain -> {
            String gate = (String) chain.getArg(0);
            if (hideQuestPlus && GATE_ANCHOR.equals(gate)) return false;
            if (hidePc && "oculus_systemux:vr_library_pc_tab_public_enabled".equals(gate)) return false;
            if (hideWorlds && ("oc_library:oc_library_worlds_removal_enabled".equals(gate)
                    || "oculus_systemux:enable_discover_worlds_tile".equals(gate))) {
                return "oc_library:oc_library_worlds_removal_enabled".equals(gate);
            }
            if (hideEdu && "oc_library:oc_library_remove_edu_banner_enabled".equals(gate)) return true;
            return chain.proceed();
        });
    }

    private void hookGridColumns(ClassLoader loader, DexKitBridge dex) {
        if (!settings.getBoolean("dock_custom_grid", false)) return;
        int columns = Math.max(3, Math.min(7, settings.getInt("dock_columns", 4)));
        try {
            for (String clsName : new String[]{GRID_MANAGER, ALL_GRID_MANAGER}) {
                Class<?> managerClass = loader.loadClass(clsName);
                for (Constructor<?> ctor : managerClass.getDeclaredConstructors()) {
                    Class<?>[] params = ctor.getParameterTypes();
                    int spanIdx = -1;
                    for (int i = 0; i < params.length; i++) {
                        if (params[i] == int.class) {
                            spanIdx = i;
                            break;
                        }
                    }
                    if (spanIdx < 0) continue;
                    int finalSpanIdx = spanIdx;
                    module.hook(ctor).intercept(chain -> {
                        Object[] args = chain.getArgs().toArray();
                        args[finalSpanIdx] = columns;
                        return chain.proceed(args);
                    });
                }
            }

            // LibraryRecyclerView also updates spanCount dynamically via GridLayoutManager's
            // obfuscated setSpanCount(int) method.
            var methods = dex.findMethod(FindMethod.create().matcher(
                    MethodMatcher.create().usingStrings(
                            java.util.List.of(SPAN_LOOKUP_ANCHOR), StringMatchType.Contains)));
            module.say(Log.INFO, QuestNavigatorMods.TAG,
                    "SystemUX: dock_custom_grid=" + settings.getBoolean("dock_custom_grid", false)
                            + " cols=" + columns + " updaterMatches=" + methods.size());
            if (!methods.isEmpty()) {
                MethodData updater = methods.get(0);
                Class<?> gridLayoutManager = loader.loadClass("androidx.recyclerview.widget.GridLayoutManager");
                for (var invoked : updater.getInvokes()) {
                    if (invoked.getName().startsWith("<")) continue;
                    Method m = invoked.getMethodInstance(loader);
                    if (m.getDeclaringClass() == gridLayoutManager
                            && m.getReturnType() == void.class
                            && Arrays.equals(m.getParameterTypes(), new Class<?>[]{int.class})) {
                        module.hook(m).intercept(chain -> {
                            Object target = chain.getThisObject();
                            if (target != null && target.getClass().getName().startsWith("com.oculus.panelapp.library.")) {
                                return chain.proceed(new Object[]{columns});
                            }
                            return chain.proceed();
                        });
                        module.say(Log.INFO, QuestNavigatorMods.TAG,
                                "SystemUX: hooked GridLayoutManager." + m.getName() + " -> " + columns + " cols");
                        break;
                    }
                }
            }

            // Shrink tile subtrees only inside Library views (never AnytimeUI bottom dock).
            // Expanded sidebar fits ~3.3 stock-width tiles across, so scale by 3.3f / columns
            // rather than trusting parent MeasureSpec (which can be 1260px before sidebar inset).
            Class<?> ocRvClass = loader.loadClass(OC_RV);
            Class<?> rvBaseClass = loader.loadClass("androidx.recyclerview.widget.RecyclerView");
            float scale = columns > 3 ? Math.min(1f, 3.3f / columns) : 1f;
            if (scale < 1f) {
                module.hook(android.content.res.Resources.class.getDeclaredMethod("getDimensionPixelSize", int.class))
                        .intercept(chain -> {
                            int id = (Integer) chain.getArg(0);
                            int px = (Integer) chain.proceed();
                            if (id == 0x7f07003e || id == 0x7f07003b) {
                                return Math.max(1, Math.round(px * scale));
                            }
                            return px;
                        });
                module.hook(ocRvClass.getDeclaredMethod("onAttachedToWindow")).intercept(chain -> {
                    Object res = chain.proceed();
                    ViewGroup rv = (ViewGroup) chain.getThisObject();
                    if (isLibraryView(rv)) {
                        rv.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
                            @Override
                            public void onChildViewAdded(View parent, View child) {
                                if (isLibraryTile(child)) applyScaleTree(child, scale, true);
                            }

                            @Override
                            public void onChildViewRemoved(View parent, View child) {}
                        });
                    }
                    return res;
                });
                module.hook(rvBaseClass.getDeclaredMethod("onMeasure", int.class, int.class)).intercept(chain -> {
                    ViewGroup rv = (ViewGroup) chain.getThisObject();
                    if (isLibraryView(rv)) {
                        boolean anyChanged = false;
                        for (int i = 0; i < rv.getChildCount(); i++) {
                            View child = rv.getChildAt(i);
                            if (isLibraryTile(child) && applyScaleTree(child, scale, true)) {
                                anyChanged = true;
                            }
                        }
                        if (anyChanged) rv.post(rv::requestLayout);
                    }
                    return chain.proceed();
                });
            }
        } catch (Throwable error) {
            module.say(Log.WARN, QuestNavigatorMods.TAG, "SystemUX grid hook failed", error);
        }
    }

    private static boolean isLibraryView(View v) {
        for (ViewParent p = v.getParent(); p != null; p = p.getParent()) {
            if (p.getClass().getName().startsWith("com.oculus.panelapp.library.")) return true;
        }
        return false;
    }

    private static boolean isLibraryTile(View child) {
        return child.getClass().getName().endsWith("OCButtonConstraintLayout");
    }

    private boolean applyScaleTree(View view, float s, boolean isRoot) {
        boolean anyChanged = false;
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null && (lp.width > 0 || lp.height > 0)) {
            int[] orig = origTileSizes.get(view);
            if (orig == null) {
                orig = new int[]{lp.width, lp.height};
                origTileSizes.put(view, orig);
            }
            if (s < 1f) {
                boolean changed = false;
                if (orig[0] > 0) {
                    int w = Math.max(1, Math.round(orig[0] * s));
                    if (lp.width != w) { lp.width = w; changed = true; }
                }
                if (view instanceof TextView) {
                    if (lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                        changed = true;
                    }
                } else if (orig[1] > 0) {
                    int h;
                    if (isRoot) {
                        int labelReserve = Math.round(28 * view.getResources().getDisplayMetrics().density);
                        int cardPart = Math.max(0, orig[1] - labelReserve);
                        h = Math.max(1, Math.round(cardPart * s) + labelReserve);
                    } else {
                        h = Math.max(1, Math.round(orig[1] * s));
                    }
                    if (lp.height != h) { lp.height = h; changed = true; }
                }
                if (changed) {
                    view.setLayoutParams(lp);
                    anyChanged = true;
                }
            }
        }
        if (view instanceof TextView tv && s < 1f) {
            if (tv.getTag(0x7f090433) == null) {
                tv.setTag(0x7f090433, Boolean.TRUE);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, tv.getTextSize() * Math.max(0.78f, s));
            }
        }
        if (view instanceof ViewGroup vg) {
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (applyScaleTree(vg.getChildAt(i), s, false)) anyChanged = true;
            }
        }
        return anyChanged;
    }
}
