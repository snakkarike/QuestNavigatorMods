# Changelog

All notable changes to QuestNavigatorMods (Quest 2 / Horizon OS `1049.0.0.135.539` fork) are documented in this file.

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
- **Passthrough color integration**: Detects the `quest2ptcolor` Magisk module via root (`su -c`) and provides live controls for enabling, presets (`default`, `cool`, `warm`, `cooler`, `warmer`), flat hex color, tint strength, and brightness.
- **Tabbed Settings UI**: Organized settings into **Grid**, **Navigation**, **Dock**, **Apps**, and **Passthrough** tabs with a pinned **Kill launcher** header.

### Changed & Documentation
- **Build version**: Pinned `moduleVersionCode=172` (`1.0.172`) in `gradle.properties`.
- **Sideloaded cleanup**: Replaced `var` with explicit `HashSet<String>` in `Sideloaded.sweep()` for cleaner IDE compatibility.
- **Licensing & attribution**: Added **License & Copyright** section in `README.md` (GPL-3.0, crediting `OrfiDev` and `Saurabh Nakkarike`) and SPDX/GPL-3.0 header in `PassthroughColor.java`.
