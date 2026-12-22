# Hardcore HUD & Fast Reset

**Author:** Unai780  
**Minecraft:** 1.21.1 (NeoForge)  
**License:** MIT

A lightweight, classic Minecraft-style **Hardcore HUD**, **Hardcore Guidebook**, and **Fast Automatic World Reset** mod built for solo, duo, or squad (up to 4 players) hardcore challenges — with **full support for modded bosses**.

> *Inspired by the Hardcore Minecraft series by **Peereira7** & **Agustin51**.*

---

## Features

### 1. Classic Minecraft Hardcore HUD
- **Adaptive Player Heads & Names (1 to 4 Players, Zero HUD Growth):**
  - **1 player:** Single head on the left with Timer & Tries expanded across the right side.
  - **2 players:** Classic layout with one large head & name on each side of the panel.
  - **3–4 players:** Automatically switches to 2 compact stacked heads per side inside the exact same panel footprint.
- **Live Timer & Attempt Counter:** Tracks elapsed run time (`MM:SS` / `H:MM:SS`) and total attempts (`TRY: X`), synced to all players.
- **4 Vanilla 3D Boss Slots:** Renders real 3D models of the **Wither**, **Warden**, **Elder Guardian**, and **Ender Dragon** — muted/monochrome while undefeated, vibrant full color once defeated.
- **Health Below Nameplates & Tab Hearts:** Automatically displays player health below nameplates (`20 ❤`) and hardcore hearts in the Tab player list (configurable).
- **Responsive Scaling:** Automatically scales down on smaller window sizes so it never overlaps the hotbar.

### 2. Illustrated Hardcore Guidebook (`F8`)
- Custom pixel-art weathered purple-and-gold **two-page Hardcore Guidebook** with torn bloodstained parchment edges, snappy opening animation, page-turn sounds, side parchment tabs, and swallowtail close ribbon:
  - **Bosses Tab:** Tracks the 4 main vanilla bosses + an overall progress bar on the left page, and paginated modded bosses on the right page (auto-detects installed modded bosses, auto-checks on kill, and lets you manually check/uncheck any boss).
  - **Players Tab:** Dedicated page per player featuring a live **3D rotating skin render** and persistent Hardcore stats (**Deaths**, **Bosses Killed**, **Mobs Slain**, **Time Played**, **Best Run**).
  - **Settings Tab:** Quick in-book HUD controls (visibility, corner anchor, HUD scale, window auto-scale, timer/tries font sizes, compact style, minimap wipe) plus a shortcut to the full NeoForge Config screen.

### 3. Fast Automatic World Reset, Thunder & Join Protection
- **Spectator Death Cam & Thunder:** When **any player dies**, a dramatic thunderclap plays for all players, the timer pauses, everyone switches to **Spectator mode**, and all surviving teammates are **automatically teleported above the fallen player's location** (even across dimensions) during the 5-second countdown so everyone can see how they died.
- **Fast Reset Modes:**
  - **Dedicated Servers (`FAST_INPLACE` — default):** Unloads and wipes all dimensions (Overworld, Nether, End, and modded dimensions), `playerdata`, `advancements`, and `stats` (preserving `datapacks/` and `serverconfig/`), resets in-memory advancements & stats, assigns a fresh random seed, regenerates levels **without restarting the JVM**, clears client minimap/worldmap caches (Xaero's WorldMap/Minimap & JourneyMap), and **automatically reconnects** players in seconds.
  - **Dedicated Servers (`RESTART_SERVER` — fallback):** Deletes the world folder on shutdown, clears static `level-seed`, and exits with code `1` so hosting panels (AMP, Pterodactyl, etc.) auto-restart cleanly.
  - **Singleplayer / LAN:** Cleanly disconnects, deletes the old attempt save (optional), and generates a fresh Hardcore world with a new random seed.
- **Infinite Join Protection Until Movement:** Newly connected players receive invulnerability and mob aggro immunity until they move or attack, preventing unfair spawn/loading deaths.
- **Persistent Progress Outside the World Folder:** Attempts, player slots, and player stats are saved in `config/hardcoreduohud_state.json`, surviving every world reset automatically.

---

## Controls

- **`F8`** — Open / Close the Hardcore Guidebook
- **`F9`** — Toggle HUD visibility (saved automatically)
- **`F10`** — Cycle HUD screen corner (`TOP_LEFT`, `TOP_RIGHT`, `BOTTOM_RIGHT`, `BOTTOM_LEFT`)

---

## Commands (`/hardcorehud` or `/hdh`)

| Command | Description |
| --- | --- |
| `/hdh players swap` | Swaps player slots 1 and 2 |
| `/hdh players set <1-4> <player>` | Assigns a player to slot 1–4 |
| `/hdh players clear` | Clears player slots (auto-fills on join) |
| `/hdh attempts set <n>` / `add <n>` | Sets or adjusts the attempt counter |
| `/hdh timer start \| pause \| reset \| set <sec>` | Controls the run timer |
| `/hdh boss set <entity_id> <true\|false>` | Manually marks a boss defeated/undefeated |
| `/hdh boss reset` | Resets all bosses to undefeated |
| `/hdh resetworld` | Manually triggers a full world reset |
| `/hdh newattempt` | Increments attempt counter and resets timer & bosses |
| `/hdh resetall` | Resets everything back to Attempt #1 (`00:00`, 0 stats) |

---

## Installation

Install on **both Client and Server** (NeoForge `1.21.1`).
