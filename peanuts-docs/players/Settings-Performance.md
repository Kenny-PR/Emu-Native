# Settings: Performance

The settings that change how fast a game runs and how sharp it looks: frame rate cap, resolution, upscaler, dynamic resolution, GPU driver, frame generation and the Advanced rows. Most are on the **Performance** tab of a game's page; the same choices exist globally under **Settings > Game defaults**. For what to try in what order, see [Settings: Performance](Settings-Performance.md).

<!-- TODO screenshot: a game page, Performance tab, Picture section -->

Not every game shows every row. A row appears only when the game's profile has the lever behind it, so the rows below say which games have them. Performance numbers are in [Settings: Performance](Settings-Performance.md) and on each game's page; this page does not give any that were not measured.

## Picture

### Graphics mode
- **What it does:** sets the resolution and upscaler together in one choice: **Speed** (0.5x, Bilinear), **Normal** (1x, SGSR 1), **Quality** (1.5x, SGSR 1). Picking a mode overwrites the Resolution and Upscaler rows' values; only the upscaler applies at once, the resolution applies after restarting the game.
- **When to toggle:** Speed when the frame rate is too low, Quality when you have GPU time to spare and want a sharper picture.
- **Default:** Normal, per game or as the global default.

### Resolution
- **What it does:** sets the size of the picture the game draws. Which form you see depends on the game:
  - Most games: the window size, from the list **Original** (the game's own size), **Phone 1440p**, **Phone 1080p**, **Phone 720p**, **Phone 540p**, **Phone 480p**. Games that do not have the lever show no row.
  - A game with **Resolution presets**: choices that set the window and the 3D scene together, each with a second line saying what you get ("window 1280x720 · 3D about 960x540").
  - A game with **Docked / Handheld** rows: those two choices.
- **When to toggle:** lower it when the frame rate is too low and the GPU is the limit; raise it on a QHD screen if you have GPU time to spare.
- **What to expect:** a lower size is faster and softer. In a running game, some games change the window at once and the 3D picture at the next start; the row says which.
- **Default:** Phone 1080p. A game's profile can give another default when you chose none, and a game's recommendation comes before the global default.

### Upscaler
- **What it does:** chooses what scales a smaller picture up to the screen. Where a game has its own neural upscaler, this replaces it, because that network is slow on phones. The choices:
  - Nearest neighbor (fastest, blocky)
  - Bilinear (fastest, softest)
  - FSR 1 (sharp, fast; the list warns it is too bright on Qualcomm's driver in some games)
  - Native (sharpest, slowest): the game's own network
  - SGSR 1 (sharp, fast, one pass)
- **When to toggle:** if the picture is too soft, try SGSR 1 or FSR 1; if the frame rate is too low, try Bilinear or Nearest neighbor.
- **What to expect:** the row appears only for a game whose network the app can replace (it is learned the first time the game runs) and not at all for a game with Resolution presets unless Tester settings are on. Changes apply from the next frame in the in-game panel.
- **Default:** SGSR 1.
- **FSR sharpness** (shown only with FSR 1): Off, Softer, Soft, Default, Max. Default: Default.
- **A game on the DLSS stand-in** has its own Upscaler list instead: **GSR 2 (smooth images)**, **FSR 1 (sharp, fast)**, **Bilinear (fastest, softest)**, **FSR 3.1 (sharp, steady)**, with **Motion clarity** and a sharpness row where the mode has them.

### CRT filter
<!-- the CRT filter (CrtFilter) -->
- **What it does:** draws the picture as a CRT shows it. The choices:
  - Off
  - Scanlines
  - CRT (scanlines, mask, vignette): scanlines, an aperture-grille mask and a light vignette
  - Curved CRT (as CRT, with a curved screen)
  - Dot matrix (a handheld LCD's dots): round dots in a grid, as on a handheld's LCD
  - LCD3x (an LCD's RGB subpixels): red, green and blue stripes with faint rows, as an LCD looks up close; a little darker than Off
- **CRT filter on the bottom screen:** on a phone with two screens, the same look on a game's companion screen (Android 13 and later). The in-game panel has it as a box under the CRT filter's choices.
- **When to toggle:** for older games, and for newer 2D HD games drawn in a retro style, such as the Dragon Quest HD-2D remakes.
- **What to expect:** it takes the place of the Upscaler's scaling to the screen, and costs one full-screen pass. Settings > Graphics > Picture sets it for every game, the game's page sets it for one game, and the in-game panel's Display tab changes it from the next frame and keeps it for that game.
- **Default:** Off.

### Display
- **What it does:** how the picture sits on the screen: **Fit (keep aspect)** or **Stretch to screen**. The in-game panel adds a size slider and a position; see [The in-game panel](Side-Panel-In-Game.md).
- **When to toggle:** Stretch if you prefer to fill the screen over the right shape.
- **Default:** Fit.

### Aspect ratio
- **What it does:** shown only for a game with an aspect mod in its profile. **16:9 (as shipped)** or another ratio, marked "native" (cameras and menus laid out for it) or "3D view" (the 3D view follows it; HUD and menus keep their 16:9 layout). **Screen shape** lets the picture fill the window's own shape; it is read at the start.
- **Default:** 16:9 (as shipped).

### Frame rate cap
- **What it does:** limits the game to a frame rate.
  - Most games: **Default**, **The game's own**, **60**, **30**, **20**, **15 fps**. The app writes the cap into the game's own frame limiter, so the game runs at that rate and at the right speed. A rate the game cannot hold is greyed.
  - A game whose speed follows its frame rate: a frame limit instead, **60 / 45 / 40 / 30 / 20 fps**.
  - A game that picks its own frame rate: the row says "This game picks its own frame rate" and has no choices (it is learned from an earlier run).
  - Before a game's first run, the caps the app cannot confirm yet show greyed with "unknown until the first run". The app knows them up front where the game's profile or its prepared code names the game's frame limiter (an Unreal Engine game, for example); the others open up once the game has run for about 30 seconds.
- **When to toggle:** a lower cap leaves the GPU and CPU less to do; use it when the game cannot hold its rate anyway and swings between values.
- **What to expect:** 40 and 45 are not offered for most games because a game that steps its logic by its present interval runs at the wrong speed there; a stored 40 or 45 reads as 30.
- **Default:** follows Settings, then the game's profile (for example 60 or 30).

### Hold 60 fps
- Only for a game with fixed steps per frame. **Off:** the game drops to 30 fps when it cannot keep 60, as on the console. **On:** the game always runs its 60 fps mode, so it never drops to 30; the frame rate is less even and the game runs a little slower while under 60.
- **Default:** off (a recommendation can change that).

### Full game speed
- Only for a game whose profile makes its speed follow its measured frame rate. **On:** normal speed when the frame rate drops. **Off:** the game slows with the frame rate, as on the console. Also in the in-game panel, worded "Full game speed at low frame rates".
- **Default:** on.

### Dynamic resolution
- **What it does:** lets the render size move between a lowest value and 100 % of the window. Choices: **Off**, 80 %, 70 %, 60 %, 50 %, 40 %, 30 % (the lowest size).
- **When to toggle:** on a game that drops frames in heavy scenes; off if you want a steady sharp picture.
- **What to expect:** shown only for a game whose render size the app can steer, and in Settings only while the app has such a game. Hidden for a game with Resolution presets unless Tester settings are on.
- **Default:** 40 % to 100 %.

### Thermal cap
- While the phone is hot, frame rates above 30 hold 30 fps; the chosen rate comes back once it has cooled. Also in **Settings**, for every game; this row is for this game only.
- **Default:** on.

### Adaptive resolution
- Draws one step smaller than the chosen Resolution scale while the game's own rate misses its target with the GPU as the bottleneck, or while the phone is critically hot (severe alone does not step it down); back when both are fine. Also in **Settings**, for every game; this row is for this game only. A game with its own dynamic resolution or Resolution presets is left alone.
- **Default:** off.

### Frame pacing
- With frame generation on, extra frames are shown evenly between the game's own frames, on the screen's own rhythm, so motion stays steady instead of bunching up. Also in **Settings**, for every game; this row is for this game only.
- **Default:** off.

### Cold phone mode
- In **Settings › Graphics › Performance**, for every game: made for phones without a cooler. Games start capped at 30 with frame generation on, so they look smooth while drawing half the frames, and adaptive resolution steps down early, on Android's thermal forecast, before the phone gets hot. The thermal cap, frame pacing, EmuFlow ghosting and gentle shader preparation are automatic while it is on. Your own switches and cap stay as they were underneath; turn it off and everything is back, for comparing. A game with its own dynamic resolution or Resolution presets still skips adaptive resolution, and a game-owned start keeps its own timing.
- **Default:** on.

### Power budget
- In **Settings › Graphics › Performance**, for every game (a game can have its own in its settings): keep the whole phone, screen included, under a chosen draw — **Off**, or 3.0 to 10.0 W in 0.5 W steps. The cap steps down or up to stay inside it (checked every 30 seconds, and every 5 seconds while it is holding the cap down inside the budget, so raising the watts recovers promptly), never under 20 fps, never above the cap you chose (inside Cold phone mode's 30 when that is on; the thermal cap still wins while hot). The budget is a hard ceiling: if the watts you picked cannot sustain 30 fps, the cap drops below 30 (to 20 fps) and the panel and overlay say so plainly — "3.0 W is not enough for 30 fps: capped at 20 fps. Raise the watts to get 30 fps back." Raise it (say to 3.5 W) and, if that sustains 30, the cap steps back up promptly and stays there; the choice of watts is yours, the app does not raise it for you. Even at the 20 fps floor a very low budget may still be over (a 3.0 W budget on a phone drawing 6 W); the tab then says it is still above budget. It pauses while charging, holding the last cap. The in-game panel's Emu Native tab adjusts it live with a slider and −/+ and keeps it for that game; raising the watts is judged at once on the recent draw and the cap steps back up, and turning it off gives your chosen cap back at once. Picking a play-time goal there turns the budget off, and the other way round. The overlay shows it only while it is holding the cap down.
- **Default:** off.

### GPU clock
- Automatic, no row to set: how high the GPU clock is held while a frame's work runs follows what each frame needs — stepping down in light scenes, back to the highest clock at once when a frame nears its time — when the game starts capped at 30 or below, Cold phone mode is on, or a Power budget is set; a 60 fps start keeps the highest clock, as before. The log's pace line shows the floor it is at (`GPU clock floor KGSL 50 %` and the like), and each change is logged while it follows.

### EmuFlow ghosting
- In **Settings › Graphics › Performance**, for every game: how the extra frames EmuFlow draws handle unsure motion. **On** follows the motion smoothly between blocks, keeps still pixels (the HUD) in place, and where the two warped pictures disagree leans on the sharp current picture instead of blending two positions, so silhouettes and fast pans double less. **Off** is the old mix, for comparing.
- **Default:** on.

### EmuFlow Quality MAX
- In the **Frame generation** rows (in-game menu and Settings), under the EmuFlow engine, for every game: **Off** is Cold, the cheap motion search made for phones without a cooler, and the default. **On** is Quality MAX, the most motion quality EmuFlow can do: the motion is worked out at twice the resolution (8×8 pixel blocks instead of 16×16), the coarsest search is exhaustive, every level is refined against its neighbours and median-filtered, and the finest vectors are subpixel, so fast motion doubles least (least ghosting) and the GPU works hardest. It applies at once while frame generation is on (the chain rebuilds, so generation pauses a moment) and is kept for the next starts.
- **Default:** off (Cold).

### Gentle shader preparation
- In **Settings › Graphics › Performance**, for every game: while the phone is hot, preparing a game's shaders ahead of play rests between compiles (longer when very hot, a shorter rest while charging and warm), so the phone stays cooler. Preparation can take a little longer; playing is never slowed.
- **Default:** on.

### Frame generation for this game
- **What it does:** picks the [frame generator](#frame-generation) for this game only: **Off**, **ZeroFG** or **LSFG**. The first entry, **Default**, follows Settings. Its target, multiplier and motion estimation resolution are the ones in Settings, for every game. A `DM_LSFG` or `DM_FG_BACKEND` line in the game's **Extra environment** still wins at its start.
- **Default:** follows Settings.

### GPU driver
- **What it does:** picks the Vulkan driver for this game: **System (the phone's own driver)**, or an installed one such as Turnip. First entry is **Default** (the one from Settings) or **Recommended (…)**. Applies at the next start. See [GPU drivers](faq/gpu-drivers.md).

## Advanced (testing and troubleshooting)

Folded on a phone; tap **Show**. These are for testers; the defaults are the tested ones.

| Row | What it does | Default |
|---|---|---|
| **GPU timing** | What the game's GPU timestamps measure. **Per segment** lets a game's dynamic resolution and frame pacing see the real GPU time; **Per submission** is the older behaviour. | Game default (from the profile) |
| **Instanced draws** | Repeated meshes drawn as one. | Off. A tester lost the GPU on Adreno 830 with Turnip in 1 to 2 of 5 starts with it or Classic render passes on (open). |
| **Classic render passes** | Less CPU for each pass on Qualcomm's driver. | Off (same open report) |
| **Background pipelines** | A pipeline the cache does not have is made on background threads: "A short pop-in, not a stutter". Off: "Made when first drawn: may stutter". | On |
| **RAM saver** | Keeps texture data in a file instead of compressed RAM. Needs gigabytes of free storage and writes to storage at each area load. For phones short of RAM. | Off |
| **Use fast cores** | Keeps busy threads off the small cores. Also in **Settings**. | Off: "not measured yet", and it may work against the app's own performance hints |
| **Pause on return** | Returning from the background shows the game paused until a tap. | On |
| **Extra environment** | One `KEY=VALUE` line per setting, for testers. | None |

## Frame generation

- **What it does:** adds generated frames between the game's frames, using Lossless Scaling's frame generation (LSFG). It needs a `Lossless.dll` you already own: the app looks in `Documents/Emulation/bios`, `Switch2` and `Download` on the phone's storage and copies the first it finds, or you pick one with **Pick Lossless.dll**. Without a usable file the overlay says LSFG is unavailable.
- **Settings:** on / off; **Target frame rate** (Fixed, 60, 90, 120); **Frames per game frame** (2x, 3x, 4x, with Fixed); **Motion estimation resolution** (25, 50, 75, 100 %; lower is faster). The in-game panel applies changes from the next frame.
- **Per game:** on / off can be set for one game on its page ([Picture](#frame-generation-for-this-game)); a game without its own follows Settings. The in-game panel's switch changes the running game's own on / off; its other choices change the ones for every game.
- **What it does:** adds generated frames between the game's frames. Pick the generator in Settings › **Frame generation**:
  - **Off**.
  - **ZeroFG**: built into the app, needs nothing.
  - **LSFG**: Lossless Scaling's frame generation. It needs a `Lossless.dll` you already own: the app looks in `Documents/Emulation/bios`, `Switch2` and `Download` on the phone's storage and copies the first it finds. If it finds none, choosing LSFG opens the file picker; **Pick Lossless.dll** in **Frame generation options** does the same later. Without a usable file LSFG does not run, and the in-game panel says it needs your `Lossless.dll`. The app never runs ZeroFG in its place.
- **Settings:** **Frame generation options**, shown while a generator is picked: **Target frame rate** (Fixed, 60, 90, 120); **Frames per game frame** (2x, 3x, 4x, with Fixed); **Motion estimation resolution** (25, 50, 75, 100 %; lower is faster; LSFG only). The in-game panel applies changes from the next frame, a change of generator too.
- **Per game:** the generator can be picked for one game on its page ([Speed](#frame-generation-for-this-game)); a game without its own follows Settings. The in-game panel's list changes the running game's own generator; its other choices change the ones for every game.
- **Overlay and stats:** with the frame rate item on, the overlay names the generator that runs (`ZeroFG` or `LSFG`): an **FG** row in the table style, before the frame rate in the pill style, a line of its own in the classic style, which says `no FG` when the one picked cannot run. The stats page's pill reads `ZeroFG 2×`, `LSFG 60` or `FG off`.
- **From an older version:** frame generation that was on becomes **LSFG** when the app finds your `Lossless.dll`, else **ZeroFG**. Off stays off.
- **What to expect:** the game's own frame is shown last, so the picture is one game frame behind. The app also makes no more generated frames than the screen's refresh leaves room for. A game that is limited by the GPU gets no free frames from it: how much it costs on a phone is **not measured yet** in this wiki.
- **Default:** off; motion estimation 50 %.

## Learn shaders while playing

- **What it does:** remembers the shaders a game uses while you play, so its next start makes them before the game begins. The switch for all games is **Settings** › **Graphics** › **Learn shaders while playing**; the in-game menu's Peanuts tab has one for the running game, which wins.
- **When to toggle:** leave it on. Turn it off for a game that runs short of memory.
- **What to expect:** the first start only learns; from the second one on, objects no longer show up late because their shaders were still being made. The phone's own Qualcomm driver gains the most; with Turnip there is little to gain in scenes you have played before. Hitches with another cause stay. After a change of the GPU driver the game starts from what the last driver learned. The Peanuts tab says how many shaders were ready before the start and how many were new while you played.
- **Default:** On.

## Overlay

- **What it does:** a text block over the game: top left the build tag, top right the frame rate and frame time, a **throttle dot** (green, yellow or red), GPU load, clock and time per frame, CPU clock caps, battery temperature and level, and memory. A master switch and one switch per item (Frame rate and frame time, Throttle dot, GPU load, clock and time a frame, CPU clock caps, Battery temperature and level, Build tag, Memory).
- **When to toggle:** leave it on while you tune; turn it off for recordings or if it distracts. The text is drawn by the game's own present step rather than by Android views, to keep its cost low (what it costs is not measured here).
- **Default:** on, every item on.

The dot is red when the system reports thermal status moderate or worse, or severe headroom, or the main CPU cluster is capped below 65 % of its top clock; yellow for light status or a cap below 85 %; green otherwise; grey when nothing could be read. More in [Heat and battery](troubleshooting/performance-and-audio.md#the-phone-gets-hot-and-the-frame-rate-drops-after-a-while).

## Resolution and the 3D scene (profiles with presets)

Games with Resolution presets can show **Advanced (for testers)** when Tester settings are on: **Window** and **3D scene** set apart. The 3D scene overlay is part of the game's files in the pack, so a pack made before the overlay existed shows **Needs Prepare again** on the row; see [Getting started](faq/getting-started.md#how-do-i-go-from-a-fresh-install-to-a-running-game).

## Sources

`GameSettings.java`, `GameUpscaler.java`, `DlssTune.java`, `Prefs.java`, `Lsfg.java`, `Overlay.java`, `ResPresets.java`, `Profile.java`, `res/values/strings.xml`, `games/*/game.tsv`, `app/README.md`.
