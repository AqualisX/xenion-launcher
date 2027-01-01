// The bot's slash commands; setup.ts hands this list to Discord.
// Everything the bot writes is in English.

const CHANNEL = 7;
const ADMINS = { default_member_permissions: String(1 << 5) }; // Manage Server

export const FAQ_TOPICS = ["install", "update", "performance"] as const;
export type FaqTopic = typeof FAQ_TOPICS[number];

const say = (description: string) => ({ description });
const room = (name: string, en: string) => ({ type: CHANNEL, name, ...say(en), required: false, channel_types: [0, 5] });

// Members have no commands: they press the buttons /setup puts in each room.
export const COMMANDS = [
  {
    name: "setup", ...say("Choose the rooms the bot serves (admins)"), ...ADMINS,
    options: [
      room("download", "Put the download button here"),
      room("versions", "Put the Minecraft versions button here"),
      room("faq", "Put the common questions buttons here"),
      room("news", "Announce new versions here"),
    ],
  },
  { name: "announce", ...say("Post the newest version in the news channel now (admins)"), ...ADMINS },
];
