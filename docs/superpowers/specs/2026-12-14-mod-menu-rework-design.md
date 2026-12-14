# In-game mod menu rework (short design)

## Why
On a phone the current menu is hard to use: the on/off switch on each card is small, and the
category rail takes a third of the width. The player wants a layout where a mod is turned on or
off with one big tap, in Liquid Glass and Aqualis colours.

## What the player sees
- Top bar: Aqualis mark, then big glass tabs: Mods (selected), Edit HUD, Buttons, Waypoints; Close (X) at the right.
- Panel: category chips in a row (All + each group), search box, a heart filter (favourites only) at the right.
- Cards in a grid (about 4 across on a phone in landscape):
  - name at top left, **heart at top right** (tap = favourite),
  - big coloured Aqualis icon in the middle (no clip still, lighter on weak phones),
  - bottom: gear button + a full-width Enabled/Disabled bar. On = glowing Aqualis blue, off = grey glass.
- Tap the bar: on/off at once. Tap the gear or the card: the mod's settings open (clip + choices, as today).

## Rules
- Layout idea only from the reference picture; logo, icons and colours are Aqualis's own.
- Favourites are kept on the phone (SharedPreferences "xenion", key "mod_favorites").
- Same settings, HUD editor, buttons editor and waypoints as today; nothing about the mods changes.

## Approaches
- A. Rework ClientMenu in place, reusing glassPanel, ModTile, ToolDetail, CineRail animations. **Picked**: least risk, same look system.
- B. New screen in the client mod (drawn by Minecraft). Rejected: the menu is Compose today and would lose Liquid Glass.
- Card centre: big icon (picked, lighter) vs clip still (heavier, smaller icon).

## Left to the builder
Exact sizes, spacing and animation timings; screenshot check before shipping.
