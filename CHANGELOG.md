# Changelog

All notable changes to QuestNavigatorMods (Quest 2 / Horizon OS `1049.0.0.135.539` fork) are documented in this file.

## [1.0.174] - 2026-12-08

### Added
- **Navigator vs Dock mode detection (`UiMode`)**: Automatically detects whether the headset is in **Navigator mode** (`com.oculus.panelapp.library`) or classic **Dock mode** (`com.oculus.systemux`) and adapts the Settings tabs accordingly (with a manual **Navigator view / Dock view** toggle in the header).
- **Dock mode (`com.oculus.systemux`) support (`SystemUxMods`)**:
  - Added `com.oculus.systemux` to LSPosed scope and `QuestNavigatorMods`.
  - Customizable **Dock Library grid columns** (`3–7` columns) by hooking `LibraryRecyclerView$initialize$manager$1` and `GridLayoutManager.setSpanCount(int)`.
  - Feature-gate toggles for Dock Library: **Hide Quest+ in Library**, **Hide Worlds in Library**, **Hide PC tab in Library**, and **Hide Edu banner**.
  - **Kill launcher** also restarts `com.oculus.systemux` when in Dock mode.

### Fixed
- **Passthrough live apply & slider hover crash**: Single-quoted `#RRGGBB` values in `PassthroughColor.apply()` so `/system/bin/sh` doesn't treat `#` as a comment, added empty-string guards in `querySync()` / `parseColorSafe()`, and deferred `renderPassthroughStatus` via `container.post(...)` to prevent `ViewGroup.dispatchHoverEvent` NPEs when releasing sliders in VR.

## [1.0.173] - 2026-12-07

### Added & Improved
- **Visual Passthrough Color Picker**: Added a 4×4 color swatch grid, R/G/B sliders, and live preview (with optional hex entry) so you don't need the VR keyboard.
- **3-Stop Gradient UI & Presets**: Added a **3-stop gradient mode** toggle with `Shadows (C0)`, `Midtones (C1)`, and `Highlights (C2)` color pickers, plus 8 flat presets (*Warm*, *Amber*, *Cool*, *Ice*, *Night Vision*, *Neon Pink*, *Darkroom Red*, *Violet*) and 5 gradient presets (*Multitone*, *Sunset*, *Cyberpunk*, *Thermal*, *Ocean*).
- **Batched Live Apply & Reset**: All Passthrough edits stay in draft with a live preview bar until you tap **Apply live** (writes `tint.conf` in one `su` call and restarts `mrsystemservice` at most once), plus a one-tap **Reset to stock** button.
- **Documentation**: Rewrote `README.md` with complete feature documentation, installation/build instructions, and GPL-3.0 credits.

## [1.0.172] - 2026-12-07

### Compatibility Fixes (Horizon OS Library `1049.0.0.135.539`)
- **Grid (`KondoGrid`)**: Removed hardcoded `26`-parameter count (now `29` parameters), added fallback for the `87f` stock padding constant (`32f` content margin) when `103f` is absent, and made the static `int` column-count field optional.
- **Sidebar**: Removed hardcoded parameter counts on `SideNavSectionKondoImpl` (`18` -> `17`) and `KondoSidenavLayout` (`12` -> `13`), added fallback for the tab enum's abstract `() -> int` title method, added fallback for `Modifier.width` via `KondoSidenavLayout` invokes, and added fallback for `CompositionLocal` reads via the static `(CompositionLocal, ComposerImpl) -> Object` helper.
- **Bottom bar (`KondoSystemBar`)**: Located the `List` parameter dynamically instead of assuming index `14` (shifted to `16` on newer builds along with change/default masks and `STORE`/`BROWSER` gates).
- **Pinning**: Removed unused `PIN`/`UNPIN` factory lookups and replaced `AppItem` `itemKey` lookup with lazy resolution of `NavigationItem`'s `itemId` field from `NavigationItem.toString()`.

### Added
- **Multiple bottom-bar dividers**: Add (`Add divider`), remove (`✕`), toggle, and drag-reorder extra dividers (`DIVIDER_2`, `DIVIDER_3`, …) in **Dock** settings.
- **Status indicators & battery %**: Individual toggles for **Time**, **Wi-Fi**, **Battery**, and **Privacy**, plus **Battery percentage** in `NavigatorBatteryIconLabeled`.
- **Wayfinder menu editor**: Show, hide, and drag-reorder `TRAVEL_MR_OR_VR_HOME`, `REPORT_ABUSE`, `LEAVE`, and `QUIT`.
- **Separate folder grid**: Independent **Folder columns** and **Folder rows** when **Separate folder grid** is enabled.
- **Default tab**: Open Library to **Default**, **Remember last**, or any chosen tab.
- **One-click hide**: Appends `DISABLE_HIDE_CONFIRMATION` to tile hide actions to skip the confirmation prompt.
- **Feature gate overrides**: **Hide Horizon+ banner** and **System bar in folders** (`Default` / `Always show` / `Always hide`).
- **Keep in Unknown Sources**: Per-app toggles (`excluded_sideloaded`) to keep selected sideloaded apps out of **All**.
- **Extra OCMS safety hook**: Guards `ThirdPartyPackageWarnOrBlockIntentService.onHandleIntent` alongside `ThirdPartyPackageStartedReceiver`.
- **Passthrough color integration**: Detects the `quest2ptcolor` Magisk module via root (`su -c`) and provides a live preview bar, flat & 3-stop gradient presets, a visual 4×4 color swatch + RGB slider picker (no keyboard needed), 3-stop gradient controls (`Shadows C0`, `Midtones C1`, `Highlights C2`), strength/brightness sliders, **Reset to stock**, and batched **Apply live** (restarts `mrsystemservice` at most once per Apply).
- **Tabbed Settings UI**: Organized settings into **Grid**, **Navigation**, **Dock**, **Apps**, and **Passthrough** tabs with a pinned **Kill launcher** header.

### Changed & Documentation
- **Build version**: Pinned `moduleVersionCode=172` (`1.0.172`) in `gradle.properties`.
- **Sideloaded cleanup**: Replaced `var` with explicit `HashSet<String>` in `Sideloaded.sweep()` for cleaner IDE compatibility.
- **Licensing & attribution**: Added **License & Copyright** section in `README.md` (GPL-3.0, crediting `OrfiDev` and `Saurabh Nakkarike`) and SPDX/GPL-3.0 header in `PassthroughColor.java`.
