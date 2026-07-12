# Changelog

## 0.1.1 — 2026-07-12

- Fixed drawing of item browser to not overlay container tooltips

## 0.1.0 — 2026-07-08

Initial release: a backport of JEI (Just Enough Items) to Minecraft
Beta 1.0_01, written from scratch against this version's internals with the
JEI 26.2 source as the design and UX reference.

Features in this release:

- Item list overlay with paging and live search on every container screen
  (inventory, workbench, furnace, chest)
- Recipe viewing: R (recipes) / U (uses) on any hovered item, clickable
  ingredient chaining, crafting + furnace support
- Cheat mode with the JEI-style wrench config button (red while enabled),
  persisted to config; singleplayer only
- Bookmarks (A key) with a left-side strip, persisted across sessions
- Rebindable keys via `config/jei-b101.properties`
