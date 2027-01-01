// The name, links and colours the bot speaks with: change them here and nowhere else.

export const NAME = "Fenix Client";
export const SHORT = "Fenix";
export const SITE = "https://aqualisx.github.io/xe-launcher/";
export const ICON = SITE + "assets/fenix/icon-192.png";
export const REPO = "AqualisX/xenion-launcher";
export const RELEASES_PAGE = `https://github.com/${REPO}/releases`;
export const BLUE = 0x4aa8ff;
export const RED = 0xff6b6b;

/** Our own Discord server. The commands exist only there, and only there can the bot give roles or coins. */
export const GUILD = "1579530397812007065";

/** The last release under the old name; anything newer is Fenix 3.0 or later. */
export const LAST_OLD_BUILD = 94;

/** Newest first, as in the app's GameVersions.kt (the test compares them). */
export const VERSIONS = [
  { id: "26.4.1", name: "Deep Freeze", test: true },
  { id: "26.3", name: "Wilderness Bound", test: false },
  { id: "26.2", name: "Chaos Cubed", test: true },
  { id: "26.1.2", name: "Tiny Takeover", test: true },
  { id: "1.21.11", name: "Mounts of Mayhem", test: false },
];
