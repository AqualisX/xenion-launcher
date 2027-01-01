// The bot's slash commands; setup.ts hands this list to Discord.
// Names stay English (Discord shows the Thai description to Thai users).

const CHANNEL = 7;
const ADMINS = { default_member_permissions: String(1 << 5) }; // Manage Server

export const FAQ_TOPICS = ["install", "update", "performance"] as const;
export type FaqTopic = typeof FAQ_TOPICS[number];

const say = (en: string, th: string) => ({ description: en, description_localizations: { th } });
const room = (name: string, en: string, th: string) => ({ type: CHANNEL, name, ...say(en, th), required: false, channel_types: [0, 5] });

// Members have no commands: they press the buttons /setup puts in each room.
export const COMMANDS = [
  {
    name: "setup", ...say("Choose the rooms the bot serves (admins)", "เลือกห้องที่จะให้บอทใช้งาน (แอดมิน)"), ...ADMINS,
    options: [
      room("download", "Put the download button here", "วางปุ่มดาวน์โหลดที่ห้องนี้"),
      room("versions", "Put the Minecraft versions button here", "วางปุ่มดูเวอร์ชัน Minecraft ที่ห้องนี้"),
      room("faq", "Put the common questions buttons here", "วางปุ่มคำถามที่ถามบ่อยที่ห้องนี้"),
      room("news", "Announce new versions here", "ประกาศเวอร์ชันใหม่ที่ห้องนี้"),
    ],
  },
  { name: "announce", ...say("Post the newest version in the news channel now (admins)", "ประกาศเวอร์ชันล่าสุดตอนนี้เลย (แอดมิน)"), ...ADMINS },
];
