// What the announcement of a release says when it has words and a cover of its own; any other release shows its notes from GitHub.

export type News = { intro: string; parts: [string, string[]][]; cover: string };

/** A picture in this repository, from the commit it came with, so that an old announcement never changes. */
const art = (commit: string, file: string) => `https://raw.githubusercontent.com/AqualisX/xenion-launcher/${commit}/art/news/${file}`;

/** Over the questions in Discord (faq.ts). */
export const QUESTIONS_COVER = art("c72d4cd6c016d09f114f271c3b62abb2621953b3", "questions.jpg");

export const NEWS: Record<string, News> = {
  "build-130": {
    intro: "**New waypoints**, and blocks no longer break by themselves.",
    parts: [
      ["Fixed", ["26.3 and 26.4.1: the game kept breaking or placing blocks after you let go"]],
      ["Waypoints", ["14 icons to pick from", "A beam of light that stands in the world", "Names never cover each other", "New page with a round map and an arrow to each point", "Move a point to where you stand, hide or show them all"]],
      ["Versions", ["1.21.11 · 26.1.2 · 26.2 · 26.3 · 26.4.1"]],
    ],
    cover: art("39a1348a4a0a2605df4dffb71a8f0e5c52a030ec", "fenix-3.1.jpg"),
  },
  "build-129": {
    intro: "**This is Fenix.** A new name and a new look in blue.",
    parts: [
      ["Versions", ["1.21.11 · 26.1.2 · 26.2 · 26.3 · 26.4.1"]],
      ["New", ["New Home screen", "Friends, profiles, 16 achievements", "8 new capes and auras"]],
      ["In game", ["One menu and a new pause screen", "Move every button where you like", "Redrawn mods, lighter motion blur"]],
      ["Removed", ["Projectile trajectory, target HUD, sky colours, skybox"]],
    ],
    cover: art("45fb45fcbf6343b1caa069804987ce68bf7bf45a", "fenix-3.0.jpg"),
  },
};
