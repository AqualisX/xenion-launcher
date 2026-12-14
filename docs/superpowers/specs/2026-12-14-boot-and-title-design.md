# Boot screen + Aqualis title screen (short design)

Approved through a preview clip (boot) and preview pictures (title screen, A and B).

## Boot screen (launcher app)
- Replaces the black screen after Play until Minecraft starts loading resources (the Mojang screen), then fades out in 0.4 s.
- Clean: black background, small Aqualis mark breathing, thin white progress line, one grey word line:
  Starting Java -> Loading mods -> Starting Minecraft -> Opening the game.
- Stages come from the game's own log (engine Logger listener): "Loading Minecraft" (Fabric), "Setting user:",
  "Backend library:", done at "Reloading ResourceManager".
- Hides at once if the game exits; hides by itself after 120 s. Reduce motion: still mark.

## Title screen (client mod, only with Aqualis Client on)
- Background: "beach landscape panorama with shaders" by GAMING_SHORTS(RAMA), CC BY 4.0, from Modrinth
  (pinned file + SHA-512). Credit line at the bottom of the title screen.
- Buttons: white liquid glass, rounded, clean font (Inter, OFL). Two looks the player picks:
  Frosted (B, default: white frosted, dark text) and Clear (A: clear glass, white text). No live blur (weak phones).
- Under the Minecraft logo: Aqualis mark + "Aqualis" + app version, instead of "Java Edition". No splash text.
- A switch in the Client menu ("Aqualis menu", on by default) with the look choice; changes apply at the next game start.

## Approaches
- Background as a resource pack the mod adds itself from a folder the launcher fills (picked): the player's own
  panorama packs still win, nothing is bundled in the APK. Rejected: bundling the 15 MB pack; editing options.txt.
- Buttons drawn by the mod over vanilla buttons' sprite on the title screen only (picked) vs. replacing the screen (more risk).
