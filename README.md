<p align="center">
  <img src="app/src/emunative/res/mipmap-xxxhdpi/ic_launcher.png" width="128" height="128" alt="Emu Native logo">
</p>

<h1 align="center">Emu Native</h1>

<p align="center">
  Your Switch games, playing natively on Android.
</p>

<p align="center">
  <img alt="status" src="https://img.shields.io/badge/release-0.1.2-brightgreen"> <!-- PEANUTS -->
  <img alt="license" src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue">
  <img alt="platform" src="https://img.shields.io/badge/platform-Android%2013%2B-green">
</p>

> [!NOTE]
> Emu Native is still in development. The current release is on the [releases page](https://github.com/Kenny-PR/Emu-Native/releases). It is not affiliated with Nintendo.
>
> Emu Native is a fork of [Peanuts Native](https://github.com/igawa6/peanuts-native) by igawa6.

## Contents <!-- PEANUTS -->

[Supported games](#supported-games) | [Features](#features) | [What you need](#what-you-need) | [Getting started](#getting-started) | [Settings](#settings-worth-knowing) | [FAQ](#faq) | [Contributing](#contributing) | [Credits](#credits-and-license) <!-- PEANUTS -->

## What it is

Emu Native brings the Switch games you already own to your Android phone. It doesn't emulate them — it rebuilds each
game into a native app: your game's code is rewritten to run on your phone's processor, its graphics are replayed with
Vulkan, and its shaders are translated right on your device. All with your own game files, keys and firmware. You pick
a game, tap Build, and play — everything happens on your phone.

What we focus on is simple: more of your games working, and working well. The app's library shows every game that's
supported — if you see it there, you can build it and play it.

0.2.2 was checked on an AYN Thor (Adreno 740): the update from 0.2.1 kept every build kit and the games' history. Super Mario Odyssey and Mario Kart 8 Deluxe were played at 60 fps along their whole test route, in turns with 0.2.1, with no new errors in their logs.

## Supported games

The full list of supported games, with title IDs and supported updates, is in [peanuts-docs/players/supported-games.md](peanuts-docs/players/supported-games.md).

## Features

Emu Native focuses on stability over unnecessary features: steadier pacing, controlled temperatures, and a clean
experience on normal phones. Cold phone mode, Adaptive Cold, EmuFlow frame generation with Quality MAX, and a hard
Power budget ceiling are built for that goal.

The full feature list, with who made each part, is in
[CONTRIBUTORS.md](peanuts-docs/project/CONTRIBUTORS.md#features).

## What you need

- An Android phone or handheld.
- Android 13 or later, a Snapdragon GPU with Vulkan 1.3, and 12 GB of RAM recommended (less is fine
  when the game runs fine on your phone). A Turnip Vulkan driver is
  recommended; the app can download one.
- Android 12 (experimental): the app installs and opens, and the library, settings, imports and saves work, but games
  need Android 13. Starting a game says so. <!-- PEANUTS: Android 12 support (app only) -->
- Free storage for the game and its build. Plan for the size of the game plus a few GB.
- Your own `prod.keys`, your own firmware dump (a folder or a `.zip`) and your own game dump (NSP, XCI, either compressed
  as NSZ or XCZ, or a dump folder), with its update. <!-- PEANUTS: .nsz and .xcz (issue #149) -->

## Your keys and games

Emu Native only runs games you dumped from your own console, with keys from that console. It contains no Nintendo
code, firmware or keys, never downloads any, and does not link to places that offer them. Nobody from this project
will ever ask you for money, keys or game files.

## Getting started

1. Install the APK and allow All files access when asked.
2. On the first screen, add your **Keys** (`prod.keys`), pick your **Game folder**, and add your **Firmware**. Both
   keys and firmware are needed before the first build. A build folder is optional (Settings, Library, **Build
   folder**): pick one, on the phone or the microSD card, to keep every build there, organized by title ID.
3. Open a game from the library and tap **Build**. The app imports the game, rewrites its code and translates its
   shaders. Most games take 5 to 40 minutes on the Thor.
4. Tap the game to play.

Hold a game's cover to open its own page: picture and speed settings, mods, saves and storage.
After an app update, rebuilding every game is strongly recommended: hold the cover, open **Storage**, tap
**Build again**, then **Rebuild**.

## Settings worth knowing

- **Console mode**: Docked or Handheld, for all games in Settings and per game on its page. It can also be changed
  while the game runs, from the in-game panel.
- **Resolution scale** (first version): 0.5x to 2x of the size the game draws at. Not every effect follows it.
- **Mods & Cheats**: hold the cover, then **Mods & Cheats**. Add cheats or mods from a file, zip or folder; each one
  has its own switch, also in the in-game panel's **Mods** tab. A mod that changes the game's code gets its own build,
  and **Play** waits for it, so a modded save never opens without its mod. <!-- PEANUTS: issue #514 -->
- **Saves**: back up, restore, import and **Delete save data** on the game's **Saves** tab.
- **Saves folder**: Settings › Library › Add folder › **Saves** puts every game's save in one folder you pick, each in a
  folder named after its title ID (`0100…`), so a sync app such as Syncthing can reach them. Your saves are copied there first
  (nothing is deleted), and a game with a different save in each place asks which one to keep. **Turn off** copies them back
  the same way. A game with its own save folder (its **Folders**) keeps that one. Needs All files access. Beside each save the app
  keeps working files that a sync app should leave out: `*.lock`, `*.work`, `*.new`, `*.re`, `*.restore`, `*.restore-set`, `*.old`,
  `*.pend1`, `*.pend2` and `.*.copying` (in Syncthing, the folder's Ignore Patterns). <!-- PEANUTS -->

A game can also be built on a computer and copied to the device. On Windows and Linux,
[Peanuts Native Builder](https://github.com/davdxpx/peanuts-native-builder), the official Peanuts Native Builder, does it
in one window: drop the game on it, and it builds the game and copies it to the device over USB. Get it from its
[latest release](https://github.com/davdxpx/peanuts-native-builder/releases/latest). On macOS a script does the
same: see [BUILDER.md](peanuts-docs/development/BUILDER.md). <!-- PEANUTS: builder paragraph trimmed -->

## FAQ

**Is this piracy?** No. It runs only a dump of a game you own, made from your own console, and ships no game code,
firmware or keys.

**My game update is different from the one the app lists. Will it work?** The game's page tells you. Some games support more than
one update; others need the exact one listed. For an unsupported update the app asks before building, and the result
may not start.

**Can I share my built game or its shaders?** No. Both are made from your own game's files. Share nothing derived
from a game, and point other players to their own dump instead.

More questions and troubleshooting: [FAQ.md](peanuts/docs/FAQ.md).

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for adding a game, fixing a bug and testing on a device. Run
`sh scripts/install-hooks.sh` once after cloning.

## Credits and license

Emu Native is a fork of [Peanuts Native](https://github.com/igawa6/peanuts-native) by igawa6, built on
[Banana Native](https://git.eden-emu.dev/moceure/BananaNative) by moceure and
[nxnative](https://github.com/seedds/nxnative) by seedds (MIT). The companion runtime and package format come from
[Eden Duo](https://github.com/igawa6/eden-duo).

Some fixes are adapted from [nx2android](https://github.com/shirai91/nx2android) (MIT). Cheat files use the `.mncf` format
library of [Mistel](https://github.com/davdxpx/mistel) by davdxpx and the Mistel contributors (MIT). Miis are drawn with
[vee](https://github.com/j0lol/vee) and [bcdec](https://github.com/iOrange/bcdec) (both MIT). Animal Crossing: New
Horizons' 60 fps choice uses [ACNH 60 FPS + SpeedFix](https://github.com/tmouh/acnh-60fps) v1.4.5 by tmouh
(CC BY-NC 4.0). Frame generation is ported from Eden and lsfg-vk. <!-- PEANUTS: credits trimmed 2026-12-01 -->

### Contributors

Everyone who brought code, games and tools, with what they made, is listed in
[CONTRIBUTORS.md](peanuts-docs/project/CONTRIBUTORS.md). Thank you all.

### License <!-- PEANUTS -->

The project is licensed GPL-3.0-or-later. Bundled components keep their own licenses: see `app/NOTICE.md` and
`third_party/README.md`.
