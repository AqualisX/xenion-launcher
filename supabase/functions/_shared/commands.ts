// The bot's slash commands; setup.ts hands this list to Discord.
// Names stay English (Discord shows the Thai description to Thai users).

import { NAME, SHORT } from "./brand.ts";

const STRING = 3, CHANNEL = 7;
const ADMINS = { default_member_permissions: String(1 << 5) }; // Manage Server

export const FAQ_TOPICS = ["install", "update", "performance"] as const;
export type FaqTopic = typeof FAQ_TOPICS[number];

const say = (en: string, th: string) => ({ description: en, description_localizations: { th } });

export const COMMANDS = [
  { name: "download", ...say(`Get the newest ${NAME} for Android`, `ดาวน์โหลด ${NAME} ตัวล่าสุดสำหรับ Android`) },
  { name: "versions", ...say(`The Minecraft versions ${SHORT} can play`, `${SHORT} เล่น Minecraft เวอร์ชันไหนได้บ้าง`) },
  {
    name: "faq", ...say("Answers to common questions", "คำตอบของคำถามที่ถามบ่อย"),
    options: [{
      type: STRING, name: "topic", ...say("What do you want to know?", "อยากรู้เรื่องอะไร?"), required: true,
      choices: [
        { name: "How to install", value: "install", name_localizations: { th: "วิธีติดตั้ง" } },
        { name: "Updates", value: "update", name_localizations: { th: "การอัปเดต" } },
        { name: "Smoother game / more FPS", value: "performance", name_localizations: { th: "เล่นลื่นขึ้น / FPS มากขึ้น" } },
      ],
    }],
  },
  {
    name: "setup", ...say("Choose where new versions are announced (admins)", "เลือกช่องประกาศเวอร์ชันใหม่ (แอดมิน)"), ...ADMINS,
    options: [{ type: CHANNEL, name: "news", ...say("Announce new versions here", "ประกาศเวอร์ชันใหม่ที่ช่องนี้"), required: true, channel_types: [0, 5] }],
  },
  { name: "announce", ...say("Post the newest version in the news channel now (admins)", "ประกาศเวอร์ชันล่าสุดตอนนี้เลย (แอดมิน)"), ...ADMINS },
];
