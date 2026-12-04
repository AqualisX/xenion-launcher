# Third-party notices

## Amethyst-Android (game engine)

Xenion runs Minecraft: Java Edition with the game engine from
[Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android) (a PojavLauncher fork),
licensed under the **GNU Lesser General Public License v3.0**. See
`third_party/amethyst/LICENSE` for the full text.

- Source used: commit `9423d6054115767b56de7ed0b83ed18fc1eba3c2`, kept unmodified as the
  git submodule `third_party/amethyst`.
- How Xenion builds it: `engine/build.gradle` compiles the upstream sources as an Android
  library with its own manifest (`engine/src/main/AndroidManifest.xml`) that leaves out
  Amethyst's launcher screens.
- Modified file: `JavaGUILauncherActivity.java`. A copy in `engine/src/patched/java/xenion_patches/`
  replaces a `switch` on resource ids with `if`/`else` so it compiles in a library module. Nothing
  else changes.

The engine bundles more libraries under their own licenses (LWJGL, MobileGlues, Mesa/Zink,
ANGLE, SDL, OpenAL Soft, bytehook, and others). Their notices are in the upstream repository.

To rebuild Xenion with a changed engine, point the submodule at your own commit and run
`./gradlew :app:assembleDebug`.

Minecraft is a trademark of Mojang Studios. Xenion is not affiliated with Mojang or Microsoft
and does not include any game files. Each player downloads them from Mojang.
