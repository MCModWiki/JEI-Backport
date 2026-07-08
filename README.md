# JEI for Minecraft Beta 1.0_01

A Just Enough Items-style mod for Beta 1.0_01 (December 2010): item list
overlay with search, recipe viewing, cheat mode, and bookmarks. Uses JEI 26.2
as the UX reference; the code is written from scratch against MCP-style
mappings bootstrapped from MCPHackers b1.1_01 data.

![The JEI overlay on the inventory screen: item grid filtered by the search box, with the cheat-mode wrench button enabled](doc/screenshot.png)

## Building

1. Place the vanilla b1.0_01 client jar at `~/versions/b1.0_01.jar`
   (BetaCraft launcher can download it), or pass `-PvanillaB101Jar=/path`.
2. `./gradlew reobfJar`
3. Output: `build/libs/jei-b101-<version>.jar`

## Installing

1. Install Risugami's ModLoader for b1.0_01 (https://mcarchive.net/mods/modloader) — the archive is a RAR, so an extraction tool is needed:
   extract its class files into minecraft.jar, delete META-INF.
2. Extract this mod's jar contents into minecraft.jar as well (this ModLoader
   generation predates mods-folder loading).

## Usage

Open any inventory/crafting/furnace/chest screen. The vanilla inventory key on Beta 1.0_01 is I. The item list appears on
the right; bookmarks on the left.

- Click the search box and type to filter (era names apply — e.g. the crafting table is called "Workbench"). Esc unfocuses.
- **R** (hovered item, anywhere): show its recipes. **U**: show its uses.
  In the grid: left-click = recipes, right-click = uses. Inside the recipe
  panel, clicking ingredients chains further; Esc returns to the container.
- **A**: bookmark/unbookmark the hovered item (persisted).
- **O**: hide/show the overlay.
- Cheat mode: click the wrench button right of the search box to toggle
  (icon turns red while enabled, JEI-style; persisted to
  `config/jei-b101.properties` as `cheatMode`). While enabled, left-click a
  grid item to receive 1 (shift: a full stack). Singleplayer only.

Keybinds are LWJGL keycodes in `config/jei-b101.properties`.

## Known era limitations

All recipes are shaped (shapeless didn't exist yet); furnace recipes mirror
the game's hardcoded smelting chain; no metadata variants exist in b1.0_01.

## Credits

JEI (Just Enough Items) was created by mezz and the JEI contributors — all
credit for the original mod, its design, and its artwork goes to them.
Official JEI repository: https://github.com/mezz/JustEnoughItems

## Disclaimer

This backport was developed using
[Claude Code](https://claude.com/claude-code), Anthropic's AI coding agent.
