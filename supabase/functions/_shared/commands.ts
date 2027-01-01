// The bot's slash commands; setup.ts hands this list to Discord.
// Names stay English (Discord shows the Thai description to Thai users).

import { NAME, SHORT } from "./brand.ts";

const STRING = 3, INTEGER = 4, CHANNEL = 7, ROLE = 8;
const ADMINS = { default_member_permissions: String(1 << 5) }; // Manage Server

export const GROUP_CHOICES = [
  { name: "HUD", value: "HUD" },
  { name: "PvP", value: "PVP" },
  { name: "Visual", value: "VISUAL" },
  { name: "Sky", value: "SKY" },
  { name: "Utility", value: "UTILITY" },
  { name: "Performance", value: "PERFORMANCE" },
];

export const FAQ_TOPICS = ["install", "update", "performance", "coins", "playerlist"] as const;
export type FaqTopic = typeof FAQ_TOPICS[number];

const say = (en: string, th: string) => ({ description: en, description_localizations: { th } });
const channel = (name: string, en: string, th: string, types: number[]) => ({ type: CHANNEL, name, ...say(en, th), required: false, channel_types: types });
const role = (name: string, en: string, th: string) => ({ type: ROLE, name, ...say(en, th), required: false });
const number = (name: string, en: string, th: string, max_value: number, required = true) => ({ type: INTEGER, name, ...say(en, th), required, min_value: 1, max_value });

export const COMMANDS = [
  { name: "download", ...say(`Get the newest ${NAME} for Android`, `ดาวน์โหลด ${NAME} ตัวล่าสุดสำหรับ Android`) },
  { name: "versions", ...say(`The Minecraft versions ${SHORT} can play`, `${SHORT} เล่น Minecraft เวอร์ชันไหนได้บ้าง`) },
  {
    name: "mods", ...say(`The mods built into ${SHORT}`, `ม็อดที่มีมาใน ${SHORT}`),
    options: [{ type: STRING, name: "group", ...say("Only this group", "ดูเฉพาะหมวดนี้"), required: false, choices: GROUP_CHOICES }],
  },
  {
    name: "faq", ...say("Answers to common questions", "คำตอบของคำถามที่ถามบ่อย"),
    options: [{
      type: STRING, name: "topic", ...say("What do you want to know?", "อยากรู้เรื่องอะไร?"), required: true,
      choices: [
        { name: "How to install", value: "install", name_localizations: { th: "วิธีติดตั้ง" } },
        { name: "Updates", value: "update", name_localizations: { th: "การอัปเดต" } },
        { name: "Smoother game / more FPS", value: "performance", name_localizations: { th: "เล่นลื่นขึ้น / FPS มากขึ้น" } },
        { name: "Coins and the Shop", value: "coins", name_localizations: { th: "เหรียญและ Shop" } },
        { name: "The player list", value: "playerlist", name_localizations: { th: "รายชื่อผู้เล่น" } },
      ],
    }],
  },
  {
    name: "player", ...say(`See if a Minecraft player uses ${SHORT}`, `เช็กว่าผู้เล่นคนนี้ใช้ ${SHORT} ไหม`),
    options: [{ type: STRING, name: "name", ...say("Minecraft name", "ชื่อในเกม Minecraft"), required: true, min_length: 1, max_length: 16 }],
  },
  { name: "online", ...say(`How many people have ${SHORT} open`, `ตอนนี้มีคนเปิด ${SHORT} อยู่กี่คน`) },
  { name: "bug", ...say("Report a bug in a private room with the team", "แจ้งบั๊กในห้องส่วนตัวกับทีม") },
  {
    name: "link", ...say("Link your Fenix ID, for coins every day", "ผูก Fenix ID แล้วรับเหรียญทุกวัน"),
    options: [{ type: STRING, name: "code", ...say("The code from your profile in the app", "รหัสจากหน้าโปรไฟล์ในแอป"), required: false, min_length: 8, max_length: 12 }],
  },
  { name: "daily", ...say("Get today's coins", "รับเหรียญของวันนี้") },
  { name: "profile", ...say("Your coins, items and achievements", "ดูเหรียญ ไอเทม และความสำเร็จของคุณ") },
  { name: "unlink", ...say("Undo the link with your Fenix ID", "เลิกผูก Fenix ID") },
  {
    name: "setup", ...say("Set the bot up in this server (admins)", "ตั้งค่าบอทในเซิร์ฟเวอร์นี้ (แอดมิน)"), ...ADMINS,
    options: [
      channel("rules", "Post the rules with an accept button here", "โพสต์กฎพร้อมปุ่มยอมรับที่ช่องนี้", [0, 5]),
      channel("roles", "Post the pick-your-roles buttons here", "โพสต์ปุ่มเลือกยศที่ช่องนี้", [0, 5]),
      channel("bugs", "Post the bug button here; private rooms open under it", "โพสต์ปุ่มแจ้งบั๊กที่ช่องนี้ (ห้องส่วนตัวจะอยู่ใต้ช่องนี้)", [0]),
      channel("news", "Announce new versions here", "ประกาศเวอร์ชันใหม่ที่ช่องนี้", [0, 5]),
      role("member", "Role for accepting the rules (default: I make one)", "ยศที่ได้หลังยอมรับกฎ (ไม่เลือก = บอทสร้างให้)"),
      role("team", "Role that is called into every bug room", "ยศของทีมที่จะถูกเรียกเข้าห้องแจ้งบั๊ก"),
    ],
  },
  { name: "announce", ...say("Post the newest version in the news channel now (admins)", "ประกาศเวอร์ชันล่าสุดตอนนี้เลย (แอดมิน)"), ...ADMINS },
  {
    name: "event", ...say("Give coins to the first people who press a button (admins)", "แจกเหรียญให้คนที่กดปุ่มก่อน (แอดมิน)"), ...ADMINS,
    options: [
      number("coins", "Coins for each person", "คนละกี่เหรียญ", 500),
      number("people", "How many people", "แจกกี่คน", 500),
      number("hours", "Open for how many hours (default: 24)", "เปิดกี่ชั่วโมง (ไม่ใส่ = 24)", 168, false),
    ],
  },
];
