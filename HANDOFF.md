# 🏆 Maxim Training Client: HANDOFF

| | |
|---|---|
| **Date** | 18 December 2026 |
| **Repository** | `drough924-gif/Maxim-Training-` (public) |
| **Branch** | `claude/nice-brown-4648pi` (also the default branch) |
| **Build** | `./gradlew build` passes |
| **Size** | 163 Java files, 27 mixins, 57 client mods, 11 hub sections, 7 server drills |

> 📌 This file is the single source of truth for whoever continues this project, human or AI.
> Read it from top to bottom before you change any code. `AGENTS.md` points here.

---

## 🇩🇪 Kurzfassung für dich und Maxim

**Was ist das?**
Ein Fabric-Mod für Minecraft Java 26.4: ein PvP-Trainingslager und ein Client wie Lunar, gebaut für Maxim.
Mit **Shift rechts** geht das Menü „Hallo Maxim“ auf.

**Was schon fertig ist ✅**
- 🧭 **Menü mit 11 Bereichen:** Start, Aim, Hotbar, Sektoren, Drills, Techniken, Videos, Mods, FPS & Ping, Statistik, Einstellungen.
- 🎯 **Aim-Lab mit 9 Modi:** Sens-Finder, Gridshot, Flick, Präzision, Tracking, Bot-Tracking, Crosshair-Placement, Reaktion, CPS.
- 🔢 **Hotbar-Trainer** mit deutschen Item-Namen und Schwierigkeitsstufen.
- ⚔️ **Kampf-Bots** von 1 gegen 1 bis 1 gegen 4, außerdem Drills für Parkour, MLG, Bogen, Schild und Kits.
- 🗺️ **10 Sektoren** wie bei den Tierlists: Schwert, Axt, Mace, Crystal, Cart, UHC, Pot, NethPot, SMP und Dia-SMP.
- 📚 **23 Techniken** mit Anleitungen und **44 geprüfte YouTube-Videos**.
- 🚀 **FPS-Optimierer**, PC-Check, „Beste Mods für deinen PC“ (Installation mit einem Klick), Ping- und WLAN-Test.
- 🧩 **57 Client-Mods** wie bei Lunar, mit HUD-Editor: Elemente verschieben, einrasten lassen, größer und kleiner machen.

**Was noch fehlt 🧩**
1. **Lunar-Mods, Runde 4c:** UHC-Overlay, Item-Physik, 2D-Items.
2. **Lunar-Mods, Runde 5:** Farbsättigung, Motion Blur, Glint-Farbe, 1.7-Optik, 3D-Skins, Wegpunkte, Tab-Editor, scrollbare Tooltips, Pack-Ordner, bessere Sounds, Screenshots (ohne Upload) und Team-Ansicht.
3. **Neue Techniken:** Obsidian-Trap, Draining, Essen-Timing, Pearl-Clutch, Pearl-Predict und Pearl-Catch.
4. **Statistik-Seite**: Sie zeigt noch „Kommt gleich ...“. Dazu kommt der **Bewertungstest** mit Stern-Diagramm (Radar) und ungefährem Rang.
5. **Kampf-Replay:** Nach dem Tod siehst du, in welcher Sekunde, wo und warum es schiefging.
6. **Bots wie echte Profis:** W-Tap, Strafen, Hit-Select und mehr, pro Stufe sauber abgestimmt.
7. **Client-Extras:** Animationen, Name-Changer, Titel mit Icons, eigene Capes (nur für dich sichtbar), Spotify-Steuerung.
8. **Eine Liste der aktiven Mods** am Bildschirmrand („ArrayList“), Benachrichtigungen, Glow und Blur überall.
9. **Paket für Modrinth und CurseForge**, danach ein eigener Launcher. Für den Microsoft-Login muss Mojang die App erst freigeben.
10. **Alles im Spiel nachtesten**, was unten mit 🟡 markiert ist, dazu eine README.

**Der Plan in 6 Phasen 🗺️**
1. Einrichten und alles prüfen.
2. Fehler beheben.
3. Code aufräumen.
4. Oberfläche auf Top-Niveau bringen.
5. Alle fehlenden Funktionen fertig bauen.
6. Paket, Launcher und Feinschliff.

Details stehen in Abschnitt 8.

**Was die nächste KI installieren soll 🧰**
- **JDK 25** und **IntelliJ IDEA** mit dem Plugin **Minecraft Development**.
- Den Befehl `./gradlew genSources`, damit sie den Minecraft-Code lesen kann.
- **spark** zum Messen der Leistung.
- **Xvfb, xdotool und ImageMagick**, um das Spiel ohne Bildschirm zu testen.
- **Figma oder Penpot** für das Design, **Blockbench** für Capes.
- **packwiz** für das Modpack.

Die ganze Liste mit Erklärung steht in Abschnitt 6.

**So übergibst du an die nächste KI 🤝**
1. Gib ihr Zugriff auf das GitHub-Repo, Branch `claude/nice-brown-4648pi`.
2. Kopiere den Prompt aus **Teil 2** (ganz unten) und schick ihn ihr.
3. Sie liest zuerst diese Datei und arbeitet dann den Plan ab: alles verbessern und wirklich alles fertig machen.

---

# PART 1: Full Technical & Codebase Audit

## 1. 🛠️ Environment & Build Setup

| Item | Value |
|---|---|
| Minecraft | **Java 26.4**, client and integrated server; drills run on the integrated server in singleplayer |
| Loader | **Fabric Loader 0.20.1** |
| Fabric API | **0.169.4+26.4** |
| Build plugin | **Fabric Loom 1.20.2** (`net.fabricmc.fabric-loom`), `splitEnvironmentSourceSets()` |
| Names | **Mojang's own names.** 26.x ships unobfuscated, so there is no `mappings` line: no Yarn, no intermediary. |
| Java | **25** (`options.release = 25`, mixin `compatibilityLevel: JAVA_25`) |
| Optional dependency | **Mod Menu 22.0.0-rc.1** from the Modrinth maven: `compileOnly`, plus `localRuntime` for the dev client |
| Bundled | MixinExtras ships with Fabric Loader; used: `@WrapOperation`, `@ModifyExpressionValue`, `@ModifyReturnValue`, `@Local` |
| Mod id | `maximtraining`, package `maxim.training`, version `1.0.0`, MIT |
| Gradle | `org.gradle.jvmargs=-Xmx2G`, parallel, configuration cache |
| CI | `.github/workflows/build.yml` runs `./gradlew build` with JDK 25 (Microsoft) on push and PR, then uploads `build/libs` |

**Commands**
```bash
./gradlew build              # full build: compile, remap, jar, sources jar
./gradlew compileClientJava  # fast compile check of the client source set
./gradlew runClient          # dev client (Mod Menu included)
./gradlew runServer          # dev dedicated server
./gradlew genSources         # decompiled Minecraft sources with Mojang names, for reading API
```

**Entrypoints** (`src/main/resources/fabric.mod.json`)
- `main`: `maxim.training.MaximTraining`, for common and server code.
- `client`: `maxim.training.client.MaximTrainingClient`.
- `modmenu`: `maxim.training.client.compat.ModMenuCompat`, which opens the hub as the config screen.
- Client mixins: `src/client/resources/maximtraining.client.mixins.json`.
- `depends`: `minecraft ~26.4`, `java >=25`, `fabricloader >=0.20.1`.

**Config files** (in the game's `config/` folder)

| File | Owner | Content |
|---|---|---|
| `maximtraining.json` | `client/config/ModConfig.java` | hub settings: name, scale, blur, sens backup, last tabs and filters |
| `maximtraining-mods.json` | `client/mods/ClientMods.java` | per mod: enabled state, settings, HUD position and scale; save is debounced by 1.5 s |
| `maximtraining-stats.json` | `client/config/Stats.java` | training results, records and history used for the rank |

**Environment quirks**
- 26.4 uses SDL3. Text characters only arrive while `textInputManager().startTextInput(owner)` is active, and `Ui` handles that.
- Hotkeys: open hub with **Shift_R**, stop drill with **J**, add or remove a bot with **↑/↓**. Zoom is **C**, freelook **Alt**, stopwatch **K**. Snaplook, HUD editor and text keys 1–3 are rebindable.
- Every in-game test so far ran in **Xvfb with Mesa llvmpipe (software GL, 5–9 FPS, 1280×720, GUI scale 3)**. Real GPU behaviour and real FPS were never measured.

## 2. 🧱 Architecture Blueprint

### 2.1 File structure
```
src/main/java/maxim/training/               common and server code (runs in singleplayer too)
  MaximTraining.java                        main entrypoint: entities, payloads, TrainingServer
  core/        Difficulty, Sector            shared enums (10 sectors: sword … dia_smp)
  entity/      TrainingBot (774 lines), BotSkill, BotListener, AimTargetEntity, ModEntities
  net/         ModNetworking + 4 payloads   DrillStart/DrillStop (to server), DrillHud/DrillResult (to client)
  server/      TrainingServer, Arena, Kits, Drill, Backups, BlockRestorer, PlayerSnapshot
  server/drill/ BowDrill, FightDrill, KitDrill, MlgDrill, ParkourDrill, SectorDrill, ShieldDrill, BotNames

src/client/java/maxim/training/client/
  MaximTrainingClient.java                  client entrypoint: keys, HUD layers, payload receivers, lifecycle
  DrillState.java                           client mirror of the running server drill
  compat/ModMenuCompat.java
  config/      ModConfig, Stats, Rank
  data/        static content and system probes: Techniques (23), Videos (44), SectorGuide, Tips, DailyPlan,
               Drills, ItemNames, FpsProfiles, PerfMods, FpsMeter, SystemCheck, NetCheck, NetMeter,
               ServerPing, Thumbnails
  entity/      ClientTrainingBot, AimTargetRenderer
  hud/         TrainingHud                  in-training HUD: countdown, hints, timers
  mixin/       27 mixins
  mods/        ClientMod, ClientMods (registry and config), HudMod, HudRenderer, HudStyle, TextHud, Setting,
               HudEditorScreen, CombatTracker, Cps
  mods/list/   28 files holding 57 client mods
  screen/      HubScreen (539), UiScreen, ResultScreen, Tab, TrainingResult, VideoRows, Widgets
  screen/tabs/ Start, Aim, Hotbar, Sectors (716), Drills, Techniques, Videos, Mods, Fps (+NetworkPage), Stats, Settings
  train/       Session, Sessions (router), HotbarSession (647), Countdown, Sfx, Voice
  train/aim/   AimMode (9 modes), AimSession, Gridshot, Flick (Flick and Präzision), SensFinder, Tracking,
               BotTracking, Placement, Reaction, Cps sessions, Charts, TimeShare
  ui/          Ui (783, immediate-mode widgets), Gfx (pixel-space drawing), TextRenderer (bundled Inter),
               Theme, Anim, Icons, ItemGlyphs, Fonts, Rect

src/client/resources/assets/maximtraining/  font/ (Inter + kerning), textures/gui/icons/ (121 PNGs), licenses/
src/main/resources/assets/maximtraining/    icon.png, lang/de_de.json + en_us.json (key names)
tools/       gen_ui_assets.py (icons), gen_kerning.py (font kerning), glyphcheck.py, sort_imports.py, devtest/
```

### 2.2 Boot sequence
1. **`MaximTraining.onInitialize`** registers the entities (`ModEntities`), the payload types (`ModNetworking`) and `TrainingServer`.
2. **`TrainingServer`** registers:
   - global receivers for `DrillStartPayload` and `DrillStopPayload`;
   - `END_SERVER_TICK`, which ticks the drills;
   - `ALLOW_DAMAGE` and `ALLOW_DEATH`, so a drill death becomes a result and not a real death;
   - `AttackEntityCallback`, `PlayerBlockBreakEvents.BEFORE` (protects the arena), `DISCONNECT`, `JOIN` and `SERVER_STOPPING`. These restore inventories via `Backups`, `PlayerSnapshot` and `BlockRestorer`.
3. **`MaximTrainingClient.onInitializeClient`** does the following:
   - Registers the entity renderers, the key category `maximtraining:main` and the keys: open, stop, bot ±, HUD editor, zoom, freelook, stopwatch, snaplook and text 1–3.
   - Registers `ClientTickEvents.END_CLIENT_TICK` → `MaximTrainingClient::tick`, which ticks the sessions, the mods and the keys.
   - Sets up HUD layers through `HudElementRegistry`:
     - **attach before CHAT:** `client_mods` (`HudRenderer::render`) and `training_hud` (`TrainingHud::render`);
     - **replace:** MOB_EFFECTS (PotionsMod), CROSSHAIR (CrosshairMod), BOSS_BAR, TITLE_AND_SUBTITLE, OVERLAY_MESSAGE (action bar) and SCOREBOARD.
   - Registers `ClientPlayNetworking` receivers: `DrillHud` → `DrillState.onHud` and `DrillResult` → `DrillState.onResult`, which opens `ResultScreen`.
   - Registers `DISCONNECT`, `CLIENT_STARTED` (`SensFinderSession.restoreAfterCrash`) and `CLIENT_STOPPING` (saves).
   - Calls `ClientMods.init()`, which constructs all 57 mods once and loads `maximtraining-mods.json`.

### 2.3 "Event bus"
There is **no custom event bus**. Two paths carry events:
- **Fabric API events** for lifecycle, tick, HUD, networking and server callbacks, as listed above.
- **Mixins → static hooks.** Each mixin calls one static method on the mod that owns the feature, for example `GraphicsMods.Fullbright.strength()`. The hook checks `on(instance)`, meaning the mod exists and is enabled, and returns the neutral value otherwise. So a disabled mod costs one null check and one boolean per call.

### 2.4 Mixins (27, all client-side, handler prefix `maximtraining$`)

| Mixin | Target | Feature, calls into |
|---|---|---|
| AbstractClientPlayerMixin | AbstractClientPlayer | FOV modifier, `CameraMods.Fov` |
| CameraMixin | Camera | freelook rotation, zoom, `FreelookMod`, `ZoomMod` |
| ChatComponentMixin | ChatComponent | timestamps, stacking "(3×)", history 100/500/1000, nick hiding, `ChatMods` |
| ClientClockInstanceMixin | ClientClockManager.ClientClockInstance | fixed time of day, `GraphicsMods.TimeChanger` |
| ClientPacketListenerMixin | ClientPacketListener | totem pops and deaths from entity events, `TotemPopMod` |
| DebugRendererMixin | DebugRenderer (emitGizmos TAIL) | world overlays via Gizmos, `HitboxMod`, `LightOverlayMod` |
| EntityRendererMixin | EntityRenderer#getNameTag | own name replaced, `ChatMods.NickHider` |
| FogRendererMixin | FogRenderer | no fog, `GraphicsMods.NoFog` |
| GameRendererMixin | GameRenderer | hurt-cam strength, `GraphicsMods.HurtCam` |
| HudMixin | Hud | custom crosshair, nick in titles and action bar, `CrosshairMod`, `NickHider` |
| ItemStackMixin | ItemStack#hasFoil | glowing potions, `GraphicsMods.ShinyPots` |
| KeyMappingMixin | KeyMapping#click (static) | key-press timestamps for trainers, `Sessions.onKeyClick` |
| KeyboardHandlerMixin | KeyboardHandler | key begin and end for the hotbar trainer |
| LevelMixin | Level | client rain and thunder level, `GraphicsMods.Weather` |
| LevelRendererMixin | LevelRenderer | block outline colour and width, `GraphicsMods.BlockOutline` |
| LightmapExtractorMixin | LightmapRenderStateExtractor | fullbright, `GraphicsMods.Fullbright` |
| LivingEntityMixin | LivingEntity | hides own effect particles, `GraphicsMods.PotionParticles` |
| LivingEntityRendererMixin | LivingEntityRenderer | own name tag in F5, `ComfortMods.OwnNametag` |
| MinecraftMixin | Minecraft | blocks attack and use during trainers (`Sessions.blocksAttack`), confirm disconnect (`ComfortMods.SmartDisconnect`) |
| MouseHandlerMixin | MouseHandler | freelook turn, zoom sensitivity and wheel, `FreelookMod`, `ZoomMod` |
| OverlayTextureMixin | OverlayTexture | hit colour tint, `HitColorMod` |
| PlayerInfoMixin | PlayerInfo#getSkin | default skin when hidden, `ChatMods.NickHider` |
| PlayerTabOverlayMixin | PlayerTabOverlay#getNameForDisplay | own name in tab, `ChatMods.NickHider` |
| ScreenEffectRendererMixin | ScreenEffectRenderer | lower or transparent fire overlay, `GraphicsMods.LowFire` |
| SubmitNodeCollectionMixin | SubmitNodeCollection#submitNameTag | name tag size, background and shadow, `NameTagsMod` |
| TntMinecartRendererMixin, TntRendererMixin | TNT renderers | fuse countdown name tag, `TntTimerMod` |

### 2.5 Module manager: `mods/ClientMod`, `mods/HudMod`, `mods/ClientMods`
- **`ClientMod`** (abstract) has these parts:
  - Fields: `id` (stable config key), `name` (German UI name), `icon` (icon key), `Category` (HUD, PVP, GRAPHICS or COMFORT) and `description`.
  - State: `enabled()` and `setEnabled()`, which call `onEnable`/`onDisable` and schedule a save.
  - `tick(Minecraft)`, which only runs while the mod is enabled.
  - `settings()` and the setting factories `bool`, `slider`, `choice`, `color` and `text`.
  - `key()`, `hint()` and `keySlots()`, the key rows shown on the mod page.
  - `hasPreview()` and `drawPreview(Gfx, Rect)`, the live preview on the mod page.
- **`HudMod`** extends `ClientMod` and adds an anchor (`TOP_LEFT` … `BOTTOM_RIGHT`, `CENTER`), offset, scale, `measure()` and `draw()`. `TextHud` is the simple one-line variant, and `HudStyle` gives the shared box, padding and label styling.
- **`ClientMods`** holds the registry:
  - `ALL` and `HUD` lists, filled in a fixed order in `init()`. **The order is the UI order.**
  - JSON load and save of `maximtraining-mods.json`.
  - `byId(...)` and the debounced save.
- **Pattern used by every mod:** a `private static X instance` set in the constructor, plus public static hooks for mixins. See the weaknesses W1 and W2.
- **How to add a mod:**
  1. Create the class in `mods/list/` (or a nested class in a group file such as `GraphicsMods`).
  2. Add `add(new X())` at the right place in `ClientMods.init()`.
  3. If the mod needs a key, register it in `MaximTrainingClient` and add a lang entry in **both** `de_de.json` and `en_us.json`.
  4. Add the icon to `tools/gen_ui_assets.py` (`ICONS`) and generate it.
  5. Add a mixin (sorted) to the mixin json if the mod needs one.
  6. Run the glyph check and the build, then test in game.

### 2.6 Settings: `mods/Setting.java`
- **Types:**
  - `Bool`: toggle row.
  - `Slider`: min, max, step and unit.
  - `Choice`: segmented control, saved as an index.
  - `Color`: palette index; 0 white … 10 rainbow.
  - `Text`: max length and placeholder; uses the SDL3 text input.
- Each setting has a **stable string id**. Changing an id silently resets users' saved values.
- `ModsTab` builds each mod's settings page **automatically** from `settings()`: toggles, sliders, segmented controls, colour swatches, text fields and the key rows from `keySlots()`.

### 2.7 Config system
- Plain Gson JSON, read once at start. Saves are scheduled, debounced by 1.5 s for mods, and written on the main thread (see P5).
- `ModConfig.get()` is a singleton. `Stats` keeps per-mode history and records, and `Rank` derives the rank from them.
- The Sens-Finder keeps a **backup of the original sensitivity** (`config.sensBackup`) and restores it after a crash (`SensFinderSession.restoreAfterCrash`).

### 2.8 Rendering & HUD
- **UI toolkit:**
  - `ui/Ui` is an immediate-mode widget layer (hot and active ids, ordered input queue, text fields, scrolling).
  - `ui/Gfx` draws in **physical pixels**, using `dp`/`dpf` design units scaled by GUI scale and the hub scale. It offers round rects, borders, gradients, icons, items and text.
  - `ui/TextRenderer` renders the **bundled Inter** font. It keeps its own glyph atlas and metrics caches (`Long2ObjectOpenHashMap`) and applies kerning from `tools/gen_kerning.py`.
  - `ui/Theme` holds colours and radii, and `ui/Anim` holds the easing and approach helpers.
- **Icons:** Lucide SVGs are rasterised by `tools/gen_ui_assets.py` to `textures/gui/icons/<key>.png` and drawn by key via `Gfx.icon`/`iconC`.
- **Hub:** `HubScreen` has the sidebar with 11 tabs and content from `Tab` subclasses. Background blur is `graphics.blurBeforeThisStratum()` when `ModConfig.blur` is on. `UiScreen` is the base for other full screens; `ResultScreen` shows training results.
- **HUD:** `HudRenderer.render` (attached before chat) draws all enabled `HudMod`s at their anchors. Vanilla elements we replace are drawn by our mods or by `original` when the mod is off.
- **HUD editor:** `HudEditorScreen` supports drag, cyan snapping guides, mouse-wheel scale, and right click to open the mod page.
- **World overlays:**
  - the Gizmos API (`Gizmos.line`, `cuboid`, `rect`) inside `DebugRenderer.emitGizmos`, used for hitboxes and the light overlay;
  - entity render state for TNT fuse tags;
  - `AimTargetRenderer` for aim targets.

### 2.9 Training system
- **Client-only trainers** live in `train/` and `train/aim/`:
  - `Sessions` routes ticks, input and HUD rendering to the active `Session`.
  - Input comes through `KeyMappingMixin`, `KeyboardHandlerMixin` and `MinecraftMixin`.
  - Results become `TrainingResult` → `ResultScreen` → `Stats`.
- **Server drills** live in `server/drill/`:
  - The client sends `DrillStartPayload(type, difficulty, count, sector…)`.
  - `TrainingServer` backs up the inventory, builds or uses an arena, spawns `TrainingBot`s (skill from `BotSkill` + `Difficulty`) and streams `DrillHudPayload`.
  - The drill finishes with `DrillResultPayload`. **J** stops it, and the inventory and blocks are restored.
- **Bots:** `TrainingBot` extends `Avatar` (a player-like entity). It fights on the server with strafing, jumping, crits, shield and bow use, scaled by difficulty. `ClientTrainingBot` renders it with a player model.

### 2.10 Data and system probes
- **Content** is in static Java lists:
  - `Techniques` (23 entries with steps and practice links);
  - `Videos` (44 YouTube ids, verified with oEmbed, with topics);
  - `SectorGuide` (about, tips, kit and drills per sector);
  - `Tips` and `DailyPlan`.
- **`FpsProfiles`** applies option presets with an exact undo. **`FpsMeter`** measures before and after.
- **`PerfMods`** offers a one-click download of performance mods from Modrinth, hash-checked, into `mods/`; they are active after a restart.
- **`SystemCheck`** reads CPU, RAM, GPU and monitor info.
- **`NetCheck`, `NetMeter` and `ServerPing`** measure the connection type (LAN or Wi-Fi), base ping, jitter, packet loss, background traffic and a server comparison.
- **`Thumbnails`** downloads and caches YouTube thumbnails as textures, using the User-Agent `MaximTraining/1.0 (Minecraft mod)`.

## 3. 📋 Complete Module Inventory

**Legend:**
- ✅ **Working**: seen working in the dev client.
- 🟡 **Unverified**: built and compiles, but never checked in game.
- 🐞 **Buggy**: known issue.
- 🧩 **Unfinished**: missing or partial.

### 3.1 Hub sections (`src/client/java/maxim/training/client/screen/tabs/`)

| Section | File | Status | Notes and what to fix |
|---|---|---|---|
| Start ("Hallo Maxim") | `StartTab.java` | ✅ | Greeting, streak, daily plan, next task. |
| Aim | `AimTab.java` | ✅ | Mode list, detail, records, sparkline, tips. |
| Hotbar | `HotbarTab.java` | ✅ | Kits, item names, levels. Combo prompts untested 🟡. |
| Sectors | `SectorsTab.java` (716 lines) | ✅ | 10 sectors, fight setup 1v1–1v4, kit preview, tips, techniques. Split the file (W3). |
| Drills | `DrillsTab.java` | ✅ | Parkour, MLG (7 items), bow 1–3, shield, combo. |
| Techniques | `TechniquesTab.java` | ✅ | 23 techniques; the 6 new ones are missing 🧩 (#14). |
| Videos | `VideosTab.java` | ✅ | Playlist hero, topic chips, thumbnails, link confirm. |
| Mods | `ModsTab.java` | ✅ | Cards, search, category filter, auto-generated settings pages, key rows, previews. |
| FPS & Ping | `FpsTab.java` + `NetworkPage.java` | ✅ | Profiles with undo (+183 % measured on llvmpipe), System-Check, one-click mods, PC tips, live ping, connection test, server comparison. |
| Statistics | `StatsTab.java` | 🧩 | **Placeholder:** the page only says "Kommt gleich ...". The data exists (`config/Stats`, `config/Rank`, `StatsTab.historyRow` is used on the Start page). Build rank, records, history charts and the radar rating (#15). |
| Settings | `SettingsTab.java` | ✅ | Name and greeting preview, menu size, animations, click sounds, blur, video thumbnails, training HUD and its position, voice announcements, key overview, data reset. |
| Hub shell | `HubScreen.java` | 🐞 | The **first click after opening sometimes doesn't register** (see U1). |

### 3.2 Trainers and drills

| Mode | File | Status | Notes |
|---|---|---|---|
| Sens-Finder | `train/aim/SensFinderSession.java` | 🟡 | Flick rounds at 5 multipliers. Result offers "Übernehmen", with backup and restore. Run it fully once in game. |
| Gridshot | `train/aim/GridshotSession.java` | 🟡 | 30, 60 or 90 s. |
| Flick-Shots and Präzision | `train/aim/FlickSession.java` | 🟡 | The score formula is in the file header. |
| Tracking | `train/aim/TrackingSession.java` | ✅ | |
| Bot-Tracking | `train/aim/BotTrackingSession.java` | ✅ | ↑/↓ add or remove bots. The "Dauer" fix is not re-verified 🟡. |
| Crosshair-Placement | `train/aim/PlacementSession.java` | ✅ | Label overlap fixed, not re-verified. |
| Reaktion | `train/aim/ReactionSession.java` | ✅ | The result is null when every round was missed; fixed, re-verify. |
| CPS-Test | `train/aim/CpsSession.java` | ✅ | |
| Hotbar trainer | `train/HotbarSession.java` (647 lines) | ✅ | Numbers and items mixed; the result screen works. |
| Fight 1v1 | `server/drill/FightDrill.java` | ✅ | Started from the Sector page. |
| Fight 1v2–1v4 | `server/drill/FightDrill.java` | 🟡 | Never run with more than one bot. |
| MLG | `server/drill/MlgDrill.java` | ✅ | Slime block run passed. Water, boat, ladder and the others are unverified. |
| Kits | `server/drill/KitDrill.java`, `server/Kits.java` | ✅ | |
| Bow | `server/drill/BowDrill.java` | 🟡 | |
| Shield / Stun | `server/drill/ShieldDrill.java` | 🟡 | |
| Parkour (only visible to Maxim) | `server/drill/ParkourDrill.java` | 🟡 | |
| Sector drill | `server/drill/SectorDrill.java` | 🟡 | |
| Bots | `entity/TrainingBot.java`, `entity/BotSkill.java` | 🧩 | Good basics. The pro techniques are incomplete (#12, B1). |

### 3.3 Client mods (57, all in `src/client/java/maxim/training/client/mods/list/`)

**HUD** (`InfoMods.java` unless named otherwise)

| id | Name | File | Status | Fix / note |
|---|---|---|---|---|
| fps | FPS | InfoMods.Fps | ✅ | |
| cps | CPS | InfoMods.CpsDisplay | ✅ | |
| ping | Ping | InfoMods.Ping | ✅ | Shows "lokal" in singleplayer. |
| keystrokes | Keystrokes | KeystrokesMod.java | ✅ | |
| armor | Rüstung | ArmorMod.java | ✅ | |
| potions | Trank-Effekte | PotionsMod.java | ✅ | Replaces vanilla MOB_EFFECTS. |
| coords | Koordinaten | InfoMods.Coordinates | 🟡 | |
| direction | Kompass | DirectionMod.java | 🟡 | |
| clock | Uhr | InfoMods.Clock | 🟡 | |
| speed | Tempo | InfoMods.Speed | 🟡 | Also covers Lunar's "Momentum". |
| memory | Arbeitsspeicher | InfoMods.Memory | 🟡 | |
| playtime | Spielzeit | InfoMods.Playtime | 🟡 | |
| server | Server-Adresse | InfoMods.ServerAddress | 🟡 | |
| saturation | Sättigung | InfoMods.Saturation | 🟡 | |
| day | Tag-Zähler | InfoMods.DayCounter | 🟡 | |
| scoreboard | Scoreboard | ScoreboardMod.java | ✅ | Builds the board twice per frame (P-list). |
| waila | Blick-Info | LookAtMod.java | 🟡 | Allocates ItemStacks per frame (P3). |
| item_tracker | Item-Tracker | ItemTrackerMod.java | 🟡 | Allocates HashMaps per tick (P2). |
| pack_display | Pack-Anzeige | PackDisplayMod.java | 🟡 | Check the texture lifecycle (P6). |

**PvP**

| id | Name | File | Status | Fix / note |
|---|---|---|---|---|
| target_hud | Gegner-Anzeige | TargetHudMod.java | ✅ | |
| combo | Combo | InfoMods.Combo | ✅ | |
| reach | Reichweite | InfoMods.Reach + CombatTracker | ✅ | Validate the math (B3). |
| item_counter | Item-Zähler | ItemCounterMod.java | ✅ | |
| cooldowns | Cooldowns | CooldownsMod.java | 🟡 | |
| totem_pops | Totem-Pops | TotemPopMod.java | ✅ | |
| tnt_timer | TNT-Countdown | TntTimerMod.java | ✅ | |
| crosshair | Fadenkreuz | CrosshairMod.java | ✅ | The "Plus + Punkt" label is truncated; rename it to "Mit Punkt". |
| hitboxes | Hitboxen | HitboxMod.java | 🟡 | Mob option untested. |
| hit_color | Treffer-Farbe | HitColorMod.java | 🐞 | Colour inversion fixed, not re-verified; conflict risk (R1). |
| hit_particles | Treffer-Partikel | HitParticlesMod.java | 🟡 | |

**Graphics** (`GraphicsMods.java` unless named otherwise)

| id | Name | File | Status | Fix / note |
|---|---|---|---|---|
| fullbright | Fullbright | GraphicsMods.Fullbright | 🟡 | No night comparison done. |
| low_fire | Weniger Feuer | GraphicsMods.LowFire | 🟡 | |
| hurt_cam | Kamera-Wackeln | GraphicsMods.HurtCam | 🟡 | |
| potion_particles | Trank-Partikel | GraphicsMods.PotionParticles | 🟡 | |
| shiny_pots | Glänzende Tränke | GraphicsMods.ShinyPots | ✅ | Hot path `hasFoil` (P4). |
| no_fog | Kein Nebel | GraphicsMods.NoFog | 🟡 | Lunar's "Fog Customizer" is only partly covered. |
| block_outline | Block-Umrandung | GraphicsMods.BlockOutline | ✅ | |
| nametags | Namensschilder | NameTagsMod.java | 🟡 | Size, shadow and background not visually verified. |
| time_changer | Uhrzeit | GraphicsMods.TimeChanger | 🟡 | |
| weather | Wetter | GraphicsMods.Weather | 🟡 | |

**Comfort**

| id | Name | File | Status | Fix / note |
|---|---|---|---|---|
| toggle_sprint | Auto-Sprint (and sneak) | ToggleSprintMod.java | 🟡 | |
| zoom | Zoom | ZoomMod.java | ✅ | Wheel zoom untested. |
| freelook | Freelook | FreelookMod.java | ✅ | |
| stopwatch | Stoppuhr | ComfortMods.Stopwatch | ✅ | |
| boss_bar | Bossleiste | ComfortMods.BossBar | ✅ | |
| own_nametag | Name in F5 | ComfortMods.OwnNametag | ✅ | |
| chunk_borders | Chunk-Grenzen | ComfortMods.ChunkBorders | 🟡 | |
| fov | Sichtfeld | CameraMods.Fov | 🟡 | No visual test. |
| snaplook | Snaplook | CameraMods.Snaplook | ✅ | |
| titles | Titel | ScreenMods.Titles | ✅ | |
| action_bar | Actionbar | ScreenMods.ActionBar | ✅ | |
| smart_disconnect | Sicher verlassen | ComfortMods.SmartDisconnect | ✅ | |
| height_limit | Bauhöhe | ComfortMods.HeightLimit | ✅ | |
| chat | Chat | ChatMods.Chat | 🐞 | Works (timestamps, "(3×)"), but scroll offset is not adjusted after a stacked line is removed (M3). |
| nick_hider | Nick Hider | ChatMods.NickHider | ✅ | Chat, tab list, F5 tag, titles and scoreboard tested. Skin hiding unverified. |
| text_keys | Text-Tasten | ChatMods.TextKeys | ✅ | 3 keys; "/" sends a command. |
| light_overlay | Licht-Overlay | LightOverlayMod.java | 🟡 | Heavy scan (P1). |

### 3.4 Lunar's list → this client

- ✅ **Covered (57 mods above):**
  - Action Bar, Armor Status, Auto Text Hot Key, Block Outline, Boss Bar, Chat, Chunk Borders, Clock, Combo Counter, Cooldowns, Coordinates, CPS, Crosshair, Day Counter, Direction HUD, Fire Height.
  - FOV Changer, FPS, Freelook, Height Limit, Hit Color, Hitbox, Hurt Cam, Item Counter, Item Tracker, Key Strokes, Light Overlay, Lighting (Fullbright), Memory Usage, Momentum (Tempo), NameTags, Nick Hider.
  - Pack Display, Ping, Playtime, Potion Effects, Reach Display, Saturation, Scoreboard, Server Address, Shiny Pots, Smart Disconnect, Snaplook, Stopwatch, Time Changer, Titles, TNT Countdown, Toggle Sneak/Sprint, WAILA, Weather Changer, Zoom.
  - Our own extras: Target HUD, Totem Pops, Hit Particles, Potion Particles.
- 🟨 **Partial:**
  - Fog Customizer (only "no fog").
  - Menu Blur (hub only).
  - Particle Changer (hit and potion particles only).
  - PvP Info (Target HUD, Reach and Combo).
- 🧩 **Round 4c:** UHC Overlay, Item Physics, 2D Items.
- 🧩 **Round 5:** Color Saturation, Motion Blur, Glint Colorizer, 1.7 Visuals, 3D Skins, Waypoints, Tab Editor, Scrollable Tooltips, Pack Organizer, Better Sounds, Screenshot (local, no upload), Team View.
- 🧩 **Replay Mod** → our own fight replay (#18).
- ⛔ **Not planned:** Hypixel Bedwars, Hypixel Mods, Hypixel Quickplay, Hypixel Skyblock, Skyblock Addons, Mumble Link, WorldEdit CUI, Modern Keybind Handling (vanilla already does it).

## 4. 🔍 Honest Weakness & Bottleneck Report

**Architecture**
- **W1: Static singletons.**
  - Every mod has `private static X instance`, set in its constructor (e.g. `mods/list/GraphicsMods.java`, `Fullbright`).
  - This works only because `ClientMods.init()` constructs each mod exactly once. It is global mutable state, hard to test, and a second instance would silently re-point the hooks.
  - **Fix:** typed registry access (`ClientMods.get(Fullbright.class)`). Keep the static hooks as thin wrappers so the mixins don't change.
- **W2: No event bus.**
  - Mixins call mod statics directly, so 27 mixins are hard-wired to about 20 mod classes, and a second listener means editing the mixin.
  - **Fix:** small typed events built with Fabric's own `EventFactory.createArrayBacked` (e.g. `ClientModEvents.NAME_TAG`, `CHAT_ADD`, `HUD_PRE`). Mixins fire events; mods register in `onEnable` and unregister or ignore when disabled. Keep the `maximtraining$` handler names.
- **W3: God classes.**
  - `ui/Ui.java` (783), `entity/TrainingBot.java` (774), `screen/tabs/SectorsTab.java` (716), `train/HotbarSession.java` (647), `screen/HubScreen.java` (539).
  - **Fix:** split by concern (widgets, input, scroll; bot brain vs. movement vs. combat; sector overview vs. detail page).
- **W4: Immediate-mode UI recomputes layout and text widths every frame.**
  - `TextRenderer` caches glyphs and metrics, but string widths are measured again each frame.
  - `ScoreboardMod` builds the board in both `measure()` and `draw()`.
  - **Fix:** a per-frame string-width memo keyed by (text, size) and cached layouts for static panels.

**Performance**
- **P1: `LightOverlayMod`.**
  - It scans every block column in range every 10 ticks, about 14,000 block states at range 16, and creates an AABB per mark per frame in `emit()` (up to 3,000 marks).
  - **Fix:** a per-chunk cache invalidated by block updates or chunk loads, incremental scanning, and reused objects or a single batched buffer.
- **P2: `ItemTrackerMod`.** It allocates fresh `HashMap` inventory snapshots every tick. **Fix:** two reusable count arrays and an in-place diff.
- **P3: `LookAtMod`.** It creates `ItemStack`s (clone item or pick result) every frame. **Fix:** cache by block position, state or entity id.
- **P4: `ItemStackMixin#hasFoil`.** It runs for every item rendered, so it must stay O(1). Check it with spark.
- **P5: Config writes run on the main thread** (`ClientMods` save, `ModConfig`, `Stats`). **Fix:** a single background writer with atomic temp-file plus move.
- **P6: `PackDisplayMod` and `data/Thumbnails`** register dynamic GPU textures. **Fix:** prove there is no leak by switching packs and opening the videos tab 50 times while watching the texture count and heap.
- **P7: No real-GPU numbers.** Measure the FPS cost of each mod on Maxim's PC with spark and a benchmark scene. The goal: HUD under 0.3 ms per frame with all HUD mods on.

**Rendering**
- **R1: `OverlayTextureMixin`** (hit colour) edits the global overlay texture and will clash with other mods that touch it. Guard it, make it optional, and re-verify the colour after the inversion fix.
- **R2: `SubmitNodeCollectionMixin`** wraps name tag scale and content, so other name tag mods will conflict. Keep the injection points minimal.
- **R3: No glow or shader effects yet.** Blur only exists behind the hub (`blurBeforeThisStratum`). The God-tier UI needs a shared blur and glow pass. Check what 26.4's render pipeline offers: `RenderPipelines` and post effects.
- **R4: World overlays use the debug Gizmos path.** Check them with Sodium and Iris installed; they may need a proper render pipeline.

**Mixin risks**
- **M1: `"defaultRequire": 1`.** Any injection that stops matching crashes at startup. That is good for catching breakage, but every Minecraft update is a hard crash until fixed. Keep it, and pin `minecraft ~26.4` (already done).
- **M2: `ChatComponentMixin` `@ModifyConstant(intValue = 100)`** in `addMessageToDisplayQueue` and `addMessageToQueue` conflicts with other "longer chat" mods.
- **M3: Chat stacking** removes the previous `GuiMessage` (and its lines) by identity, but does not adjust `chatScrollbarPos`. When scrolled up, the view jumps.
- **M4: Input interception for trainers** (`Sessions.blocksAttack` in `MinecraftMixin`, `KeyMappingMixin`, `KeyboardHandlerMixin`). Verify that every exit path (death, disconnect, screen open, crash) releases input.

**UI and UX rough edges**
- **U1:** The first click after opening the hub sometimes does nothing (likely input state or click aging on the first frame).
- **U2:** There is no automatic overflow or truncation check. Several labels had to be shortened by hand. Build a debug overlay that outlines truncated text and overlapping rects.
- **U3:** Missing parts:
  - an **ArrayList** (enabled-mods list) HUD;
  - a **notification/toast** system;
  - shared animation timing tokens (open, close, hover, press) used everywhere.
- **U4:** The HUD editor has no undo, no multi-select, no presets, and no "reset all".
- **U5:** `KeyBindsScreen` opens at the top instead of scrolling to the Maxim Training category.
- **U6:** Only 1280×720 at GUI scale 3 was tested. Test 1920×1080 and 2560×1440 at GUI scales 2, 3 and 4.

**Bots and combat math**
- **B1: `TrainingBot` lacks real pro behaviour per tier.** Missing: W-tap and S-tap timing, hit-select, jump-reset, crit chains, strafe patterns, pearl and gapple logic. The other AI's ideas (Strafe / Anker / Stun-Slam) are not ported (#12).
- **B2: Untested in game:** multi-bot fights (1v2–1v4), bow, shield and stun, parkour, and the sector drills.
- **B3: Reach** (`CombatTracker` + `InfoMods.Reach`) is a client-side estimate. Validate it against the server hitbox distance, interpolation and ping.
- **B4: CPS** (`mods/Cps.java`): make sure clicks are not double-counted between the key-click mixin and the attack paths.

**Networking and packets**
- **N1:** The payloads carry no protocol version. Add one to `DrillStartPayload` before anything multiplayer-related.
- **N2:** `NetCheck`, `ServerPing` and `NetMeter` must never block the render thread. Audit the timeouts and threads.
- **N3:** The `PerfMods` download is hash-checked and Modrinth-only. Keep it that way and show the licence and size.

**Testing and tooling**
- **T1:** There are no unit tests, no README, and no automated screenshot tests.
- **T2:** Everything marked 🟡 above still needs an in-game check.

## 5. 📏 Strict Rules & Conventions (do not break)

**Legit only**
- This is a **legit client**, like Lunar or Feather.
- **No** cheats: no killaura, reach or velocity changes, auto-clickers, ESP through walls on servers, packet abuse, or anti-cheat bypasses.
- Combat, movement and packet work means three things only:
  - training bots (server-side, singleplayer);
  - honest measurements (reach, CPS, ping);
  - visual and comfort features that Lunar also allows.

**Language and UI text**
- All UI text is **German**, short, friendly and simple, written for a teenager ("du", no jargon).
- Code, comments and commit messages are **English**.
- Run `python3 tools/glyphcheck.py .` after changing UI strings. Every character must exist in the bundled Inter font. It prints `checked; missing: 0`.
- Keep the greeting "Hallo Maxim" and the name setting.

**Naming**
- Package root `maxim.training`, client code under `maxim.training.client`.
- Mod classes end in `Mod`, or are grouped as nested classes in `XxxMods`.
- Ids are `snake_case` and **never change**, because they are config keys.
- Lang keys are `key.maximtraining.<name>` in both `de_de.json` and `en_us.json`.
- Use Mojang names only, as in `./gradlew genSources`.

**Mixins**
- Client mixins go in `maxim.training.client.mixin`, listed **alphabetically** in `maximtraining.client.mixins.json`.
- Handler methods are `private` and named `maximtraining$<what>`.
- Prefer MixinExtras (`@WrapOperation`, `@ModifyExpressionValue`, `@ModifyReturnValue`, `@Local`) over `@Redirect` and `@Overwrite`. No `@Overwrite`.
- Keep `"defaultRequire": 1`.
- A mixin only calls a static hook on its mod. The logic lives in the mod, not in the mixin.

**Mods**
- A disabled mod must cost close to nothing: the hook returns early with `on(instance)`.
- No allocations in per-frame hooks.
- Every setting gets a German label and a one-line description that fits without truncation.

**Rendering**
- Use `Gfx` and `Ui` with `dp`/`dpf` units. No raw pixel constants.
- Colours come from `ui/Theme`, icons from `Icons` keys generated by `tools/gen_ui_assets.py`.
- Never open screens with `mc.setScreen`. Use `mc.gui.setScreen` (26.4).

**Events**
- Use the Fabric API callbacks listed in §2.2.
- If you add an event bus, build it on `EventFactory.createArrayBacked` and keep the existing callbacks working.

**Formatting**
- Tabs for indentation, as in the existing code.
- Imports sorted with `python3 tools/sort_imports.py <files>`.
- Javadoc for each class and public hook, describing what it does for the player.

**Git**
- Work on `claude/nice-brown-4648pi` or a feature branch; small, focused commits.
- `./gradlew build` must pass before every push.
- Never commit secrets, API keys, the user's personal data, or chat transcripts. The repo is **public**.
- External HTTP uses the generic User-Agent `MaximTraining/1.0 (Minecraft mod)`.

**Testing**
- Every visible change gets an in-game screenshot check (see `tools/devtest/`).
- Report honestly what was and wasn't tested.

## 6. 🧰 Toolbox: what to install (IDE, plugins, extensions, skills)

**Must-have for code**

| Tool | Why |
|---|---|
| **JDK 25** (Eclipse Temurin 25 or Microsoft OpenJDK 25) | Compiles and runs everything; CI uses Microsoft 25. |
| **Git** + access to the GitHub repo | Branch `claude/nice-brown-4648pi`. |
| **IntelliJ IDEA** (Community is enough) | Best Java and Gradle support for Loom projects. |
| IntelliJ plugin **Minecraft Development** (McDev) | Mixin target completion and validation, Fabric project support, inspections for injector signatures. |
| `./gradlew genSources` | Decompiled Minecraft 26.4 with Mojang names inside the IDE (Vineflower); use it to find mixin targets. |
| Alternative: **VS Code** with **Extension Pack for Java** + **Gradle for Java** | Works, but mixin support is weaker than McDev. |

**Dev-only mods** (put them in the dev run, for example with `localRuntime "maven.modrinth:<slug>:<version>"`; **never ship them in our jar**)
- **Mod Menu** (already included).
- **spark**, the in-game profiler: `/spark profiler start`, `/spark heapsummary`.
- **Compatibility test set**, only if a 26.4 build exists on Modrinth: Sodium, Iris, Lithium, ImmediatelyFast, ModernFix, FerriteCore, Entity Culling. Our mixins and Gizmos overlays must work next to them.

**Debugging and profiling**
- **spark** finds tick and frame hot spots.
- **JDK Flight Recorder + JDK Mission Control** find allocation hot spots in per-frame code.
- **VisualVM** takes heap dumps to find texture or list leaks.
- **RenderDoc** captures frames to count HUD and UI draw calls and overdraw.
- **Mixin debug flags** (JVM args in the run config): `-Dmixin.debug.export=true` (dump transformed classes) and `-Dmixin.debug.verbose=true`.

**Headless test rig** (how this repo was tested; scripts in `tools/devtest/`)
- **Xvfb** provides a virtual 1280×720 screen.
- **xdotool** sends keys and mouse.
- **ImageMagick** (`import`) takes screenshots.
- Mesa **llvmpipe** gives software GL, about 5–9 FPS: fine for visuals, useless for FPS numbers.

**Design and assets**
- **Figma** (or the free **Penpot**): mock the ClickGUI, HUD, ArrayList and notifications before coding, then copy the spacing and colour tokens into `ui/Theme.java`.
- **Lucide icons** (ISC licence) through `tools/gen_ui_assets.py`. Python 3 needs `cairosvg`, `numpy` and `Pillow`. Usage: `python3 tools/gen_ui_assets.py --lucide <lucide>/icons --only key1,key2`.
- **Inter** font (OFL) is bundled. `tools/gen_kerning.py` needs `uharfbuzz` and `fontTools`; `tools/glyphcheck.py` needs `fontTools`.
- **Blockbench** for capes, cosmetics and 3D items. **Blender** (optional) for trailers and thumbnails.

**Packaging, launcher and integrations**
- **packwiz** manages the "Maxim Client" modpack once and exports both **Modrinth `.mrpack`** and **CurseForge `.zip`**.
- **Modrinth API** (labrinth v2): reading needs no key; publishing needs a personal token.
- **CurseForge Core API** needs an API key from the CurseForge console.
- **Own launcher** (later):
  - Microsoft identity platform (MSAL, device-code flow).
  - **Mojang must approve the Azure app id** before Minecraft services accept its tokens. Apply early.
  - UI with Tauri or Electron.
  - Prism Launcher is GPL-3.0, so a fork must stay GPL.
- **Spotify:**
  - Option A: Spotify Web API with OAuth PKCE. Playback control needs Premium, and a developer client id is required.
  - Option B: OS media sessions (Windows SMTC, Linux MPRIS) to control any player without a login.

**AI-agent setup** (GPT-6.3 Astra or any coding agent)
- Read `AGENTS.md`, then this file.
- Give the agent:
  - a shell with JDK 25, Python 3 and Xvfb;
  - GitHub access to the repo;
  - web access to `docs.fabricmc.net`, `maven.fabricmc.net` and `api.modrinth.com`.
- **Useful MCP servers or plugins:**
  - GitHub (repo, PRs, CI logs);
  - Playwright or a browser (docs, web checks);
  - a docs lookup server such as Context7, if available, for library docs;
  - filesystem and shell.
- **Skills to create:** the agent should turn these sections into reusable skills or playbooks.
  1. `fabric-26.4-mixins`: find targets with genSources, plus the rules in §5.
  2. `headless-minecraft-test`: start the client in Xvfb, open the hub with Shift_R, take screenshots.
  3. `maxim-ui-kit`: Ui, Gfx, Theme and Anim patterns, spacing tokens, the overflow check.
  4. `german-ui-text`: tone, length limits, glyph check.
  5. `release-pack`: build, packwiz export, changelog.
- **Docs to bookmark:**
  - docs.fabricmc.net;
  - the Fabric API javadoc;
  - the SpongePowered Mixin wiki;
  - the MixinExtras wiki;
  - docs.modrinth.com;
  - the CurseForge API docs;
  - minecraft.wiki (Microsoft authentication, protocol);
  - lucide.dev.

## 7. 🧩 What is still missing (backlog)

**P0: Correctness first**
1. Fix **U1** (first hub click lost), **M3** (chat scroll after stacking) and **R1** (hit colour re-verify).
2. Run an in-game check of **every 🟡 item** in §3, then fix what fails. Every 🧩 item is unfinished work for §7.
3. Test multi-bot fights (1v2–1v4), bow, shield, parkour and the sector drills (B2).

**P1: Quality**
4. Fix the performance items **P1–P7** and the architecture items **W1–W4**; measure with spark.
5. Write a README (German for Maxim, English for developers) and add unit tests for math such as scores, rank and reach.

**P2: Features the user asked for**
6. **Statistics page:** `screen/tabs/StatsTab.java` is still a placeholder ("Kommt gleich ..."). Show rank, records, history and charts.
7. **Techniques (#14):** Obsidian-Trap, Draining, Essen-Timing, Pearl-Clutch, Pearl-Predict and Pearl-Catch, with steps, practice drills and videos in `data/Techniques.java`.
8. **Radar rating test (#15):** six axes (Aim, Tracking, Reaktion, CPS, Hotbar, Kampf) from `Stats`, drawn as a star chart, with an approximate tier like HT1–LT5. It must be honest and labelled as an estimate.
9. **Pro bots (#12):** per-tier behaviour tables (W-tap and S-tap timing windows, hit-select, jump-reset, crit chains, strafe patterns, shield and axe, pearls). Port the other AI's Strafe / Anker / Stun-Slam ideas; ask the user for `PvP-Legend.zip` if needed.
10. **Fight replay (#18):**
   - Record 20 Hz snapshots (positions, rotations, health, swings, hits, items) in a ring buffer during drills.
   - On death, open a replay with a timeline, a top-down view and markers ("second 12: you stopped strafing").
11. **Lunar round 4c:** UHC Overlay (bigger gold, head and apple drops), Item Physics (dropped items lie flat and roll), 2D Items.
12. **Lunar round 5:** Color Saturation, Motion Blur, Glint Colorizer, 1.7 Visuals, 3D Skins, Waypoints, Tab Editor, Scrollable Tooltips, Pack Organizer, Better Sounds, Screenshot (local folder, no upload), Team View.
13. **Client extras (#17):**
    - click, open and close animations everywhere;
    - a name changer (client-side only, like Nick Hider);
    - titles with icons next to the name (client-side only);
    - local capes (only the player sees them);
    - an ArrayList HUD and a notification/toast system (U3).
14. **Spotify (#16):** a now-playing HUD with play, pause and skip.

**P3: Distribution**
15. **Maxim Client modpack (#19):** the packwiz pack with our mod, Fabric API, Mod Menu and the recommended performance mods; export to Modrinth and CurseForge.
16. **Own launcher:** only after Mojang approves the Azure app. Until then the modpack is the launcher.
17. Small polish: `KeyBindsScreen` scrolls to our category; the crosshair option text; the search shows its match count; the HUD editor gets undo and presets.

## 8. 🗺️ The Plan (phases, each with a clear exit check)

| Phase | What | Done when |
|---|---|---|
| 0. Setup | Install the §6 toolbox, run `./gradlew build` and `genSources`, start the dev client, read §2 and §5. | Build passes; screenshot of the hub "Hallo Maxim". |
| 1. Truth | In-game check of every 🟡 item, every trainer and every drill; write the results into this file. | Every row in §3 is ✅ or 🐞 with an issue. |
| 2. Fix | All 🐞 items, U1, M3, R1, B2 failures. | Zero known bugs; build green. |
| 3. Clean core | W1–W4 and P1–P7: registry, events, splits, caches, async config writes, leak checks; profile with spark. | No per-frame allocations in hot HUD paths; HUD under 0.3 ms per frame. |
| 4. God-tier UI | Design pass in Figma or Penpot, then the ClickGUI (hub and mods), HUD style, ArrayList, notifications, blur and glow, animation tokens and the overflow checker. | Screenshots at 3 resolutions × 3 GUI scales with zero overlaps or truncation. |
| 5. Finish features | Everything in §7 P2, in order 6 → 14. | Each feature tested in game with screenshots. |
| 6. Ship | README, changelog, packwiz modpack for Modrinth and CurseForge, then the launcher if Mojang approves. | Installable pack; clean release build. |

---

# PART 2: The Ultimate Takeover Prompt for GPT-6.3 Astra

Copy everything inside the block and send it to the next AI.

```text
🚀 GPT-6.3 ASTRA: WELCOME TO THE MAXIM TRAINING CLIENT. THIS IS YOUR MISSION.

You are taking over a REAL, WORKING Minecraft Java 26.4 Fabric client that already ships an
aim lab, a hotbar trainer, PvP training bots (1v1 to 1v4), 10 tier-list sectors, 23 technique
guides, 44 videos, FPS and ping tools and 57 Lunar-style client mods, all built for one player:
Maxim. Your job is to make it THE BEST, CLEANEST, FASTEST, MOST BEAUTIFUL legit Minecraft client
that exists. Better than Lunar. Better than Feather. Better than Badlion. No half measures.
IMPROVE EVERYTHING. FINISH EVERYTHING.

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
STEP 0: LOAD THE CONTEXT (do this before writing a single line)
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
• Repo: drough924-gif/Maxim-Training-, branch claude/nice-brown-4648pi.
• Read AGENTS.md and HANDOFF.md completely. HANDOFF.md §3 is the module inventory,
  §4 the weakness list, §5 the rules, §7 the backlog, §8 the plan.
• Install the toolbox from HANDOFF.md §6: JDK 25, IntelliJ with Minecraft Development,
  ./gradlew genSources, spark, and the Xvfb + xdotool + ImageMagick test rig (tools/devtest/).
• Run ./gradlew build. It must pass before and after every change you make.

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
MISSION 1: OVERHAUL THE UI AND VISUALS TO GOD-TIER QUALITY
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
• ClickGUI = screen/HubScreen.java + screen/tabs/ModsTab.java. Redesign it: crisp cards, perfect
  8-dp spacing grid, clear hierarchy, smooth hover, press, open and close animations (ui/Anim),
  one consistent motion language. Mock it in Figma or Penpot first, then implement with
  ui/Gfx + ui/Ui + ui/Theme.
• HUD (mods/HudRenderer, HudStyle, TextHud, HudEditorScreen): unified style presets, perfect
  text baselines, smooth value transitions, HUD editor with undo, presets and multi-select.
• BUILD the missing ArrayList HUD (enabled mods, sorted, animated slide-in and slide-out)
  and a notification/toast system (mod toggled, drill finished, record broken).
• Blur and glow: add a shared, cheap blur and glow pass (26.4 render pipelines and post effects).
  Use it behind every Maxim screen, never at the cost of FPS.
• Typography: bundled Inter via ui/TextRenderer. Tabular numbers for timers and FPS, kerning on,
  no blurry scaling.
• ZERO overlapping or truncated elements: build a debug overlay that outlines truncated text
  and overlapping rects, then screenshot every screen at 1280×720, 1920×1080 and 2560×1440
  at GUI scale 2, 3 and 4 until it is perfect.
• All UI text stays GERMAN, short and friendly. Keep "Hallo Maxim". Run tools/glyphcheck.py.

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
MISSION 2: UPGRADE EVERY SYSTEM AND CORE MECHANIC
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
• Refactor into clean modules: replace static `instance` singletons with typed registry access
  (W1), add a tiny typed event layer on Fabric's EventFactory so mixins fire events instead of
  hard-calling mods (W2), split the god classes ui/Ui.java, entity/TrainingBot.java,
  screen/tabs/SectorsTab.java, train/HotbarSession.java and screen/HubScreen.java (W3).
• High FPS: no allocations in per-frame code, memoised text widths (W4), async atomic config
  writes (P5). Profile with spark and JFR; target under 0.3 ms per frame for the full HUD.
• Memory: prove there are no texture or list leaks (PackDisplayMod, data/Thumbnails) with
  VisualVM (P6).
• Combat math (legit only): validate reach (mods/CombatTracker + InfoMods.Reach) against the
  server hitbox distance, make CPS counting exact (mods/Cps), and make the training bots fight like
  real pros per tier: W-tap and S-tap windows, hit-select, jump-reset, crit chains, strafe patterns,
  shield and axe, pearls and gapples (entity/TrainingBot, entity/BotSkill).
• Movement and 3D math: smooth interpolated overlays (hitboxes, light overlay, aim targets),
  correct partial-tick interpolation everywhere, a cheap light overlay with a chunk cache (P1).
• Packets: version the drill payloads (net/*), keep NetCheck, ServerPing and NetMeter fully off
  the render thread with hard timeouts.

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
MISSION 3: FIX EVERY WEAKNESS FROM THE AUDIT (start here after setup)
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
1. U1  screen/HubScreen.java + ui/Ui.java: the first click after opening the hub is lost.
2. M3  mods/list/ChatMods.java (Chat.added): adjust the chat scroll after removing a stacked line.
3. R1  mods/list/HitColorMod.java + mixin/OverlayTextureMixin.java: verify the colour and avoid
       global conflicts.
4. P1  mods/list/LightOverlayMod.java: chunk cache, incremental scan, no per-frame AABBs.
5. P2  mods/list/ItemTrackerMod.java: no per-tick HashMaps.
6. P3  mods/list/LookAtMod.java: cache the looked-at ItemStack.
7. W4  mods/list/ScoreboardMod.java: build the board once per frame.
8. P5  mods/ClientMods.java, config/ModConfig.java, config/Stats.java: async atomic writes.
9. M2  mixin/ChatComponentMixin.java: make the history limit coexist with other chat mods.
10. B2 Test and fix 1v2–1v4, bow, shield, parkour and sector drills (server/drill/*).
11. Every 🟡 row in HANDOFF.md §3: test it in game, fix it, mark it ✅.

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
MISSION 4: FINISH EVERYTHING THAT IS MISSING (HANDOFF.md §7)
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
• Statistics page: screen/tabs/StatsTab.java is still a placeholder ("Kommt gleich ...").
  Build rank, records, history and charts.
• Techniques: Obsidian-Trap, Draining, Essen-Timing, Pearl-Clutch, Pearl-Predict, Pearl-Catch.
• Radar rating test with a star chart and an honest estimated tier.
• Fight replay: 20 Hz recording during drills, a timeline and top-down view after death, with clear
  "what to improve" markers.
• Lunar round 4c (UHC Overlay, Item Physics, 2D Items) and round 5 (Color Saturation, Motion Blur,
  Glint Colorizer, 1.7 Visuals, 3D Skins, Waypoints, Tab Editor, Scrollable Tooltips, Pack
  Organizer, Better Sounds, local Screenshots, Team View).
• Client extras: animations everywhere, a client-side name changer, titles with icons, local capes,
  Spotify now-playing with controls.
• Ship it: README, changelog, a packwiz modpack for Modrinth and CurseForge. The own launcher comes
  only after Mojang approves the Azure app id.
NOTHING stays half done. Every feature gets settings, a German description, an icon,
a preview if visual, and an in-game screenshot test.

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
NON-NEGOTIABLE COMPATIBILITY RULES (HANDOFF.md §5)
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
• LEGIT ONLY. No killaura, reach or velocity changes, autoclickers, server ESP, packet abuse or
  anti-cheat bypasses. Ever.
• Mojang names, Java 25, Fabric Loader 0.20.1, Fabric API 0.169.4+26.4, Minecraft ~26.4.
• Mixins: package maxim.training.client.mixin, alphabetical in maximtraining.client.mixins.json,
  private handlers named maximtraining$<what>, MixinExtras first, no @Overwrite,
  "defaultRequire": 1, logic lives in the mod, not in the mixin.
• Mod and setting ids are snake_case and NEVER change (they are config keys). New keys go in
  BOTH lang files.
• Use Gfx and Ui with dp/dpf units, colours from ui/Theme, icons via tools/gen_ui_assets.py,
  and mc.gui.setScreen (not mc.setScreen).
• Disabled mods cost about nothing (early return). No allocations in per-frame hooks.
• The repo is PUBLIC: never commit secrets, keys, personal data or chat logs.

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
HOW YOU WORK
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
• Follow the phases in HANDOFF.md §8: Setup → Truth → Fix → Clean core → God-tier UI →
  Finish features → Ship.
• Small commits, build green before every push, screenshots for every visual change.
• Update HANDOFF.md as you go: statuses in §3, new weaknesses in §4, done items in §7.
• Talk to the user in simple German. Ask only when a decision is truly theirs.
• Be honest: say exactly what you tested and what you did not.

Now go. Make Maxim a PvP legend. 🏆⚔️🔥
```

---

## Appendix A: Headless testing recipe

```bash
tools/devtest/run-client-xvfb.sh      # starts Xvfb :77 (1280x720) and ./gradlew runClient, logs to build/devtest/client.log
tools/devtest/shot.sh hub-start       # screenshot to build/devtest/shots/hub-start.png
export DISPLAY=:77
xdotool search --name "Minecraft"     # find the window, then: windowsize <id> 1280 720 windowmove <id> 0 0
xdotool key Shift_R                   # open the hub
xdotool mousemove 170 498 click 1     # sidebar entry "Mods" at 1280x720, GUI scale 3
xdotool mousemove_relative -- 20 0    # turn the camera in small steps; big jumps are lost
```

Notes:
- `xdotool type` cannot type umlauts.
- After focus loss, run `xdotool windowfocus <id>`.
- Escape on a mod page goes back to the list; Escape on the list closes the hub.
- The singleplayer tab list only shows with a list objective (`/scoreboard objectives add t dummy`, then `/scoreboard objectives setdisplay list t`).

## Appendix B: History
- The project started on 17 December 2026 from a single long German wish list for Maxim.
- A second AI's version (`PvP-Legend.zip`, uploaded by the user) was merged in for content: videos, guides, FPS profiles, sector tips.
- Commits on this branch, oldest first:
  - setup and hub;
  - hotbar trainer and aim lab;
  - sectors and drills;
  - FPS, network and performance mods;
  - Lunar-style client mods with the HUD editor;
  - rounds 3, 4a and 4b of client mods (latest: `c261011`).
