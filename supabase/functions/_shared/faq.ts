// The common questions and their answers, by part. To add one, write it here: the menu in Discord follows.
// Names in **bold** are what the app calls them; the test looks them up in the app's own code.

import { NAME, SHORT, SITE, VERSIONS } from "./brand.ts";

export type Question = {
  id: string;
  emoji: string;
  /** What the menu says: short, a phone shows about 40 letters. */
  ask: string;
  /** The line under it. */
  hint: string;
  answer: string;
  /** A button under the answer. */
  link?: [string, string];
};
export type Part = { id: string; emoji: string; name: string; questions: Question[] };

const DOWNLOAD = SITE + "#download";
const steps = (...s: string[]) => s.map((x, i) => `${i + 1}. ${x}`).join("\n");
const list = (...s: string[]) => s.map((x) => `- ${x}`).join("\n");

export const PARTS: Part[] = [
  {
    id: "start", emoji: "🚀", name: "Getting started",
    questions: [
      { id: "install", emoji: "📥", ask: "How do I install it?", hint: "Download, open, sign in",
        answer: steps("Press **Download** below and get the .apk from our website.", "Open the file. If your phone asks, allow installing unknown apps.", "Open the app and sign in with your Minecraft: Java Edition account.", "In **Games**, pick a version, press **Download** and then **Play**."),
        link: ["Download", DOWNLOAD] },
      { id: "phone", emoji: "📱", ask: "Will it run on my phone?", hint: "What your phone needs",
        answer: list("Android 12 or newer", "A 64-bit ARM phone (almost every phone that has Android 12)", "There is no version for iPhone or PC") + `\n\n${SHORT} sets memory, picture size and view distance for your phone by itself.` },
      { id: "account", emoji: "🔑", ask: "Do I need to own Minecraft?", hint: "Which account to sign in with",
        answer: "Yes. Sign in with the Microsoft account that owns **Minecraft: Java Edition**. The Minecraft app from Google Play is Bedrock, a different game.\n\nA Fenix ID is something else: it is free, and for friends, your profile and your items." },
      { id: "update", emoji: "🔄", ask: "How do I update?", hint: "New versions of the app",
        answer: "The app tells you when a new version is out: press **Update**. To look yourself, open **Settings** > **About** > **Check now**.\n\nYou can also install the new file over the old one. Your worlds and settings stay. Don't uninstall first: that deletes them." },
      { id: "safe", emoji: "🛡️", ask: "Is it safe?", hint: "Why Android warns you, and how to check",
        answer: `Android warns about every app that isn't from the Play Store.\n\n${list("Get it only from our website", "To check your copy, open **Settings** > **About** > **Check this copy**", "No ads and no trackers")}`,
        link: ["Your data", SITE + "safety/"] },
    ],
  },
  {
    id: "play", emoji: "🎮", name: "Playing",
    questions: [
      { id: "versions", emoji: "🧊", ask: "Which Minecraft versions?", hint: "Every version you can play",
        answer: VERSIONS.map((v) => `**${v.id}** ${v.name}${v.test ? " (testing)" : " (stable)"}`).join("\n") + "\n\nEach one keeps its own worlds, mods and options." },
      { id: "mods", emoji: "🧩", ask: "How do I add mods?", hint: "Mods, shaders, packs",
        answer: steps("Open **Mods** and pick your game at the top.", "Search under **Get more** and press **Install**. It all comes from Modrinth.", "Have a file already? Press **Add files**.") + "\n\nTurn mods off or remove them under **Installed**. Shaders and resource packs are on the same page." },
      { id: "tools", emoji: "✨", ask: `What does ${SHORT} add in game?`, hint: "FPS, keystrokes, zoom, waypoints…",
        answer: "Over 50 features, each with its own switch: FPS, keystrokes, coordinates, zoom, freelook, waypoints, emotes and more.\n\nIn game, open the **Fenix menu** > **Mods**. **Move HUD** puts them where you like." },
      { id: "buttons", emoji: "🕹️", ask: "How do I change the buttons?", hint: "Move, resize, look",
        answer: "In game, open the **Fenix menu** > **Buttons**.\n\n" + list("**Move buttons**: drag each one to where your thumbs are, make it bigger or smaller", "**Change what a button does**: give it other keys", "**Look speed**: how fast the camera turns") + "\n\nLayouts from PojavLauncher, Zalith and FCL can be brought in under **Settings** > **Controls**." },
      { id: "servers", emoji: "🌍", ask: "How do I join a server?", hint: "Add one and play with others",
        answer: steps("Press **Play** on your game.", "Pick **Servers**, then **Add server**.", "Type its name and address, pick it and press **Play**.") + "\n\nIt must be a Java Edition server for the version you play." },
      { id: "import", emoji: "📦", ask: "Can I bring my old worlds?", hint: "From another launcher or phone",
        answer: "Yes. In **Games**, press **New game**, pick a version and then **From another launcher**. It takes PojavLauncher, Amethyst, Zalith, FCL or any .minecraft folder, or a .zip.\n\nTo take a game with you, open it in **Games** and press **Export**." },
      { id: "friends", emoji: "👥", ask: "How do I add friends?", hint: "Fenix ID and friend codes",
        answer: steps("Open **Friends** and sign in with a Fenix ID, or make one.", "Give a friend **Your code**, or type theirs.", "Invite them, and they stand beside you on Home.") },
      { id: "coins", emoji: "🪙", ask: "How do I get coins?", hint: "Coins, capes and wings",
        answer: "Play. You get 1 coin a minute, up to 120 a day. They can't be bought with money.\n\nSpend them in **Shop**. What's for sale changes, and what you own is under **Yours**. Sign in with a Fenix ID to keep it when you change phones." },
    ],
  },
  {
    id: "fix", emoji: "🛠️", name: "Something is wrong",
    questions: [
      { id: "crash", emoji: "💥", ask: "The game crashes or won't start", hint: "Try these in order",
        answer: steps("Update the app. It may be fixed already.", "In **Mods** > **Installed**, turn off the mods you added last.", "Set **Settings** > **Graphics** > **Renderer** to Auto and turn **Vulkan** off.", "Close other apps and make sure the phone has free space.") + "\n\nStill crashing? Send us the log: **Settings** > **About** > **Last crash report** > **Share**." },
      { id: "performance", emoji: "⚡", ask: "How do I get more FPS?", hint: "Smoother and cooler",
        answer: list("Lower **Resolution** in **Settings** > **Graphics**. It helps the most", "Press **Tune again** there to set everything for your phone", "Turn shaders off", "In game, turn on the mods under **Performance**", "On Minecraft 26.3 and newer, try **Vulkan**") },
      { id: "picture", emoji: "🖤", ask: "Black or broken picture", hint: "Wrong colours, missing blocks",
        answer: steps("Turn shaders and resource packs off.", "In **Settings** > **Graphics** > **Renderer**, try **Zink (Vulkan)**. If it was on that, go back to Auto.", "Start the game again. The first start takes longer.") },
      { id: "signin", emoji: "🚪", ask: "I can't sign in", hint: "Microsoft or Fenix ID",
        answer: "**Microsoft**\n" + list("Use the account that owns Java Edition", "Type the code exactly as the app shows it", "New account? Open Minecraft once on minecraft.net and pick a name") + "\n\n**Fenix ID**\n" + list("Press the link in the email we sent, then sign in. Look in spam too", "Lost it? Press **Forgot password?**") },
      { id: "closes", emoji: "🧠", ask: "The game closes by itself", hint: "Low memory, music stops",
        answer: "Your phone ran out of memory.\n\n" + list("Turn on **Settings** > **Memory** > **Low memory mode**", "Lower **Memory for Minecraft**. More is not better: too much makes Android close the game", "Close other apps, and use fewer mods") },
      { id: "heat", emoji: "🔥", ask: "My phone gets hot", hint: "Heat and battery",
        answer: list("Set **Frame rate limit** to 30 or 60 in **Settings** > **Graphics**", "Lower **Resolution**", "In game, turn on **Even speed** in the **Fenix menu** > **Video**", "Take the case off, and don't charge while you play") },
      { id: "report", emoji: "🐞", ask: "How do I report a bug?", hint: "What to send us",
        answer: "Write in this channel:\n" + list("What happened, and what you did just before", "Your phone and Minecraft version", "The log: **Settings** > **About** > **Last game log** > **Share**", "A picture or video if you can") + "\n\nNames, addresses and chat are hidden in the log." },
    ],
  },
];

export const QUESTIONS = PARTS.flatMap((p) => p.questions);
export const partOf = (q: Question) => PARTS.find((p) => p.questions.includes(q))!;
export const TITLE = `${NAME} questions`;
