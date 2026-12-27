# StaffView (Fabric, Minecraft 1.21.11, Java 21)

ESP and freecam for **your own singleplayer worlds**. On multiplayer servers, and on a
world you have opened to LAN, the menu does not open and every module is off.

## Get the jar with GitHub

1. Create an empty repository on github.com.
2. Unzip `staffview.zip` and upload everything inside the `staffview` folder.
3. Check that `.github/workflows/build.yml` exists. The website upload often skips it;
   if so, use **Add file > Create new file** with that path and paste the contents in.
4. Wait for the green tick under **Actions**, open the run and download `staffview-jar`.
5. Put the jar and Fabric API in your `mods` folder (Fabric Loader 0.20.1+).

If the run is red, open the failed step and copy the lines containing `error:`.

## Controls

Right Alt opens the menu and F4 toggles freecam (both rebindable). Click a switch to
toggle a module; click its name or arrow area to expand its settings (in the column
layout, the arrow or a right click). Press Escape while setting a keybind to clear it.

## Menu

- **Layouts:** *Columns* or *Sidebar* (search, list and grid views). Change it under
  Settings > Interface > Layout.
- **Per module:** colour, opacity, width, filled or outline, range, tracers, keybind.
  Entity modules use vanilla's glow outline by default; turn *Glow outline* off to get
  boxes with their own opacity, width and fill.
- **Freecam:** fly speed, sprint multiplier, scroll to change speed, show body.
- **Settings:** accent, dim, rose image, GUI scale, animations, box limit, profiles.
- **GUI scale** is applied in steps of 25% and is limited so the menu fits the window.
  It is independent of Minecraft's GUI scale.

Profiles are stored in `config/staffview-profiles/`. The menu font is Inter, under the
SIL Open Font License (`assets/staffview/font/inter_license.txt`).

## NPCs

Mannequins, entity types with `npc` in the id, and player models missing from the tab
list. Edit `NPC_TYPES` in `EntityEsp.java` to add more.

## Versions

| Part | Version |
| --- | --- |
| Minecraft | 1.21.11 |
| Yarn mappings | 1.21.11+build.6 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.141.7+1.21.11 |
| Fabric Loom | 1.20-SNAPSHOT (`fabric-loom-remap`) |

Local build: install JDK 25 (used to run Gradle; the mod targets Java 21), then run
`./gradlew build`. The jar appears in `build/libs/`.
