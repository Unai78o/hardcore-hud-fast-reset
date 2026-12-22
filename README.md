# Hardcore HUD & Fast Reset

**Author:** Unai780  
**Minecraft:** 1.21.1 (NeoForge)  
**License:** MIT

A lightweight, classic Minecraft-style **Hardcore HUD** and **Fast Automatic World Reset** mod built for solo, duo, or squad (up to 4 players) hardcore challenges — with **full support for modded bosses**.

> *Inspired by the Hardcore Minecraft series by **Peereira7** & **Agustin51**.*

---

## Features

### 1. Classic Minecraft Hardcore HUD
- **Adaptive Player Heads & Names (1 to 4 Players, Zero HUD Growth):**
  - **1 player:** Single head on the left with Timer & Tries expanded across the right side.
  - **2 players:** Classic layout with one large head & name on each side of the panel.
  - **3–4 players:** Automatically switches to 2 compact stacked heads per side inside the exact same panel footprint.
- **Live Timer & Attempt Counter:** Tracks elapsed run time (`MM:SS` / `H:MM:SS`) and total attempts (`TRY: X`), synced to all players.
- **4 Vanilla 3D Boss Slots + In-Game Boss Checklist (`F8`):**
  - The 4 bottom HUD slots render real 3D models of the **Wither**, **Warden**, **Elder Guardian**, and **Ender Dragon** — muted/monochrome while undefeated, full color once defeated.
  - Press **`F8`** anytime in-game to open the scrollable **Boss Checklist**, with full support for modded bosses (automatically detects installed modded bosses, auto-checks on kill, and lets you manually check/uncheck any boss).
- **Health Below Nameplates & Tab Hearts:** Automatically displays player health below nameplates (`20 ❤`) and hardcore hearts in the Tab player list (configurable).
- **Responsive In-Game Customization:**
  - Automatically scales to smaller window sizes so it never overlaps the hotbar.
  - Press **`F10`** to cycle screen corners, **`F9`** to toggle HUD visibility, or open **Mods → Hardcore HUD & Fast Reset → Config** to tweak HUD scale, timer/tries font sizes, margins, and styles in-game.

### 2. Fast Automatic World Reset on Death
- When **any player dies**, the timer pauses immediately, everyone switches to **Spectator mode** with an on-screen title announcing who died (default 5s countdown so you can see what happened), and then:
  - **Dedicated Servers (`FAST_INPLACE` — default):** Unloads and wipes all dimensions (Overworld, Nether, End, and modded dimensions), `playerdata`, `advancements`, and `stats` (preserving `datapacks/` and `serverconfig/`), assigns a fresh random seed, regenerates levels **without restarting the JVM**, and **automatically reconnects** players in seconds.
  - **Dedicated Servers (`RESTART_SERVER` — fallback):** Deletes the world folder on shutdown, clears static `level-seed`, and exits with code `1` so hosting panels (AMP, Pterodactyl, etc.) auto-restart cleanly.
  - **Singleplayer / LAN:** Cleanly disconnects, deletes the old attempt save (optional), and generates a fresh Hardcore world with a new random seed.
- **Persistent Progress Outside the World Folder:** Attempt count and player slots are saved in `config/hardcoreduohud_state.json`, so your attempt counter automatically increments (`1 → 2 → 3...`) across every world reset while preserving progress when you save & quit normally.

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
| `/hdh resetall` | Resets everything back to Attempt #1 (`00:00`) |

---

## Configuration

- **`config/hardcoreduohud-common.toml`**: Tracked HUD bosses, extra modded checklist bosses, auto-reset toggle, death countdown seconds (default `5`), `dedicatedResetMode` (`FAST_INPLACE` / `RESTART_SERVER`), health below nameplates & Tab hearts toggle, and LAN auto-open port.
- **`config/hardcoreduohud-client.toml`**: HUD visibility, corner anchor, overall scale, auto-scale to window size, timer/tries font sizes, compact single-line style, tries prefix, and X/Y offsets.
