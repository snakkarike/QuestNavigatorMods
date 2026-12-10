# QuestNavigatorMods

An Xposed (LSPosed) module and companion settings app that customizes and enhances the Meta Horizon OS Navigator (Quest Library) panel.

Updated and maintained for **Quest 2 / Horizon OS** (tested on Horizon OS Library `1049.0.0.135.539`).

## Features

### Grid & Folders
- **Custom Library grid**: Configure 4–8 columns, 2–6 rows, optional aligned rows, and up to 4× page-flip speed.
- **Separate folder grid**: Independently customize columns and rows inside folders/collections.
- **Folder system bar control**: Choose **Default**, **Always show**, or **Always hide** for the bottom system bar inside folder views.

### Sidebar & Navigation
- **Expanded left sidebar**: Replaces the icon-only rail with a labelled, left-justified list (configurable top/bottom alignment) with Search and Sort, and opens the Sort menu above its button.
- **Default tab**: Open Library to **Default**, **Remember last**, or any specific tab.
- **Tab visibility & hidden tabs**: Show/hide sidebar tabs, including unlocking **Employee Only**.
- **Hide Horizon+ banner**: Optionally hide the Horizon+ non-subscriber banner CTA.

### Dock & Status Bar
- **Bottom-bar customization**: Show/hide and drag-reorder dock buttons (including **Store**, **Browser**, and **Search**).
- **Multiple dividers**: Add, remove, toggle, and reorder multiple dock dividers.
- **Status indicators & battery %**: Toggle **Time**, **Wi-Fi**, **Battery**, and **Privacy** indicators individually, and display **Battery percentage** on the dock battery icon.
- **Wayfinder menu editor**: Show, hide, and reorder Wayfinder items (`Travel`, `Report Abuse`, `Leave`, `Quit`).

### Apps, Sideloaded & Safety
- **Pin to top**: Pin any app to the top of the Library regardless of the active sort order.
- **Hide any app & one-click hide**: Unlocks hiding for system tiles (e.g., Store, Chats) and optionally skips the hide confirmation dialog.
- **Sideloaded apps in All**: Promotes launcher apps from Unknown Sources into the **All** tab with real icons/titles (via [MetaMetadata](https://github.com/threethan/MetaMetadata), store covers, or APK resources), with per-app exclusions (**Keep in Unknown Sources**).
- **Suppress "Restore App" / unofficial app prompts**: Hooks `com.oculus.ocms` (`ThirdPartyPackageStartedReceiver` and `ThirdPartyPackageWarnOrBlockIntentService`) to skip unofficial-app warning dialogs.

### Passthrough (Root / Magisk)
- **Passthrough color integration**: Detects the [Quest 2 Passthrough Colorizer (`quest2ptcolor` v0.3.0)](https://github.com/snakkarike/q1-modules/releases/tag/v0.3.0) Magisk module via root (`su -c`) and provides a live preview bar, flat & 3-stop gradient presets, a visual color swatch + RGB slider picker, strength/brightness sliders, **Reset to stock**, and batched **Apply live** (restarts `mrsystemservice` at most once per Apply).

### Settings App
- **Tabbed, mode-aware UI**: Auto-detects **Navigator mode** vs **Dock mode** (`UiMode`) and switches tabs accordingly (with a manual view toggle and a pinned **Kill launcher** button).

### Dock Mode (`com.oculus.systemux`)
- **Dock Library customization**: Customize Dock Library grid columns (`3–7`) and hide **Quest+**, **Worlds**, **PC tab**, and the **Edu banner**.

## Installing

1. Install the APK on your Quest.
2. In **LSPosed**, enable **QuestNavigatorMods** and select the scopes:
   - `com.oculus.panelapp.library` (Navigator mode)
   - `com.oculus.systemux` (Dock mode)
   - `com.oculus.ocms` (App safety)
3. Reboot the headset.
4. Open **QuestNavigatorMods** to configure settings, then tap **Kill launcher** and reopen the Library panel for changes to apply.

## Building

Requires Android SDK and JDK 17+:

```powershell
.\gradlew.bat :app:assembleDebug
```

Or use `build.ps1` on Windows to build, verify signing, install over ADB, and save to `builds/`:

```powershell
.\build.ps1 -RestartLauncher
```

See [CHANGELOG.md](CHANGELOG.md) for release notes.

## Credits

- [**OrfiDev**](https://github.com/OrfiDev): Original **QuestNavigatorMods** author.
- [**threethan**](https://github.com/threethan): [MetaMetadata](https://github.com/threethan/MetaMetadata) and Lightning Launcher references.

## License & Copyright

This project is licensed under the [GNU General Public License v3.0](LICENSE).

- Original **QuestNavigatorMods**: Copyright © [OrfiDev](https://github.com/OrfiDev)
- Fork & modifications (Quest 2 / Horizon OS `1049.0.0.135.539` compatibility, UI & feature additions): Copyright © 2026 [Saurabh Nakkarike](https://github.com/snakkarike)
