# The session report

Every game session in Emu Native is measured while it runs: the frame rate and its 1% low, the stutters, the power, the battery, the SoC's temperature. The
quick menu's Emu Native tab shows it, and the Session report at the bottom of the tab exports it. The same report is written as files, so a tester gets it
with adb. It is the evidence for a new game's test build ([NEW-GAME.md](NEW-GAME.md#7-test-on-the-device)): how long the game ran, how smoothly it ran,
on which driver and with which settings.

## In the game

Open the quick menu (Home held, or Back held on the AYN Thor), then the Emu Native tab (the peanut at the top of the rail). At the bottom of the tab:

- **Export** writes the report now and sends its JSON file to another app (a chat, Files, a GitHub app).
- **Share** sends the report as text, ready to paste into an issue or a comment.

## With adb

The report is written every minute while the game runs, when the game leaves the screen and when it is stopped from the game menu. It lives in the
app's external files:

```sh
adb pull /sdcard/Android/data/<application ID>/files/reports/latest.json
adb pull /sdcard/Android/data/<application ID>/files/reports/latest.txt
```

The application ID is the app's: `dev.nxnative.android.peanuts` for the release app, the test app's own for a test build
([NEW-GAME.md](NEW-GAME.md#6-a-test-app)). Each session also keeps its own pair, `<title ID>-<yyyyMMdd-HHmm>.json` and `.txt` (the time the session
started), a schema 2 copy under `sessions/<title ID>/`, and `last-<title ID>.json`, so earlier sessions stay:

```sh
adb shell ls /sdcard/Android/data/<application ID>/files/reports/
```

## What it holds

The text report is meant for people:

```
Emu Native session report
Game: <name> (<title ID>, <version>)
App: Emu Native <version>
Device: AYN Thor, Android 13
GPU driver: <driver>
Played: 42m
Frame rate: 29.8 fps on average, 1% low 24 fps
Pacing: 98.2% even holds, 0.6% short, 1.2% long, 59.9 shown fps
Stutters: 3
Power: 7.9 W on average, 5.5 Wh used
SoC: peak 61 C
Settings: 30 fps cap, Balanced, play for 2h 00m
Written: 2026-12-03 21:15
```

The JSON report is meant for tools. Its fields:

| Field | Meaning |
|---|---|
| `report`, `schema` | the format's version, 2 |
| `title_id`, `name`, `version` | the game; `version` only when the game file says it |
| `app` | the app's version |
| `device`, `android` | the device's maker and model, its Android version |
| `driver` | the GPU driver the game ran on |
| `played_s` | the session's length in seconds |
| `fps_avg`, `fps_low1` | the session's frames over their time, and the frame rate of its slowest 1% of frames; -1 when there was no reading |
| `pacing_even_pct`, `pacing_short_pct`, `pacing_long_pct` | shown frames held exactly / fewer / more refreshes than they were presented for, as percents (generated frames count too); only when the display reported present times |
| `shown_fps` | the rate the display actually showed over the reported span; with the pacing fields |
| `stutters` | frames that took 50 ms or more and over 2.5 times the median (`dev.peanuts.shaders.ShaderWatch`) |
| `watts_avg`, `wh_used` | the power on average while the game played and the device did not charge, and the energy used then; `watts_avg` -1 without a reading |
| `soc_peak` | the SoC's highest temperature in °C, -1 without a reading |
| `settings` | the frame rate cap, Battery target's profile and goal, the Emu Native tab's switches |
| `config`, `config_hash` | schema 2 structured start config (Cold, cap, window/resolution, upscaler, EmuFlow MAX, driver choice, power budget, adaptive/thermal/pacing, display Hz, DeX detected) and its stable hash |
| `frames`, `battery_start_pct`, `battery_end_pct`, `charging_fraction` | played frames and battery conditions |
| `soc_start`, `soc_end`, `thermal_start`, `thermal_max`, `headroom_start`, `headroom_max`, `headroom_mean` | heat conditions; -1/null without a reading |
| `end_state` | `running` in periodic saves, `normal` after a normal destroy; a crash leaves the last periodic file at `running` |
| `cold_adaptive_shadow` | Phase 0 state object kept for compatibility: `enabled`, `state`, `would`, `reason` and `changes`; sustained streaks, hysteresis and a 30 s dwell keep it from flapping |
| `cold_adaptive` | Phase 2 guardrail object: `enabled`, `allowed` (Cold on, not game-owned, no `DM_COLD_ADAPT=off` rollback), `state`, `applied` temporary levers (`res`, `max_cold`, `prewarm_pause`, `floor_auto`, or `none`) and `actions`; levers restore on pause/exit and are never persisted |
| `fps` | the frame rate over the session, up to 120 points, oldest first; each the worst of its stretch, so dips stay visible; `null` for no reading |

Nothing in the report names the player, their account or their files: only the game, the app, the device and how the session ran.

The numbers come from `dev.peanuts.ingame.Session`, sampled every 2 seconds for the whole session, whether a menu shows or not. A moment without new
frames (the game paused, or in the background) counts for nothing: not in the averages, the energy or the graph, where it is a gap. The newest 50
sessions' files are kept; older ones go when a new session writes its first report.
