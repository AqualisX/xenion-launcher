// Slash commands of the Aqualis bot. tools/discord/register.mjs sends this list to Discord.
// Names stay English (Discord shows the Thai description to Thai users).

const STRING = 3;
const CHANNEL = 7;
const ROLE = 8;
const MANAGE_GUILD = String(1 << 5);

export const GROUP_CHOICES = [
  { name: "HUD", value: "HUD" },
  { name: "PvP", value: "PVP" },
  { name: "Visual", value: "VISUAL" },
  { name: "Sky", value: "SKY" },
  { name: "Utility", value: "UTILITY" },
  { name: "Performance", value: "PERFORMANCE" },
];

export const FAQ_TOPICS = ["install", "update", "performance", "mods", "playerlist"] as const;
export type FaqTopic = typeof FAQ_TOPICS[number];

const th = (s: string) => ({ th: s });

export const COMMANDS = [
  {
    name: "download",
    description: "Get the latest Aqualis Client for Android",
    description_localizations: th("ดาวน์โหลด Aqualis Client เวอร์ชันล่าสุดสำหรับ Android"),
  },
  {
    name: "mods",
    description: "See the mods built into Aqualis Client",
    description_localizations: th("ดูม็อดที่มีใน Aqualis Client"),
    options: [{
      type: STRING,
      name: "group",
      description: "Only this group",
      description_localizations: th("ดูเฉพาะหมวดนี้"),
      required: false,
      choices: GROUP_CHOICES,
    }],
  },
  {
    name: "faq",
    description: "Answers to common questions",
    description_localizations: th("คำตอบของคำถามที่ถามบ่อย"),
    options: [{
      type: STRING,
      name: "topic",
      description: "What do you want to know?",
      description_localizations: th("อยากรู้เรื่องอะไร?"),
      required: true,
      choices: [
        { name: "How to install", value: "install", name_localizations: th("วิธีติดตั้ง") },
        { name: "Updates", value: "update", name_localizations: th("การอัปเดต") },
        { name: "Smoother game / more FPS", value: "performance", name_localizations: th("เล่นลื่นขึ้น / FPS มากขึ้น") },
        { name: "Client mods", value: "mods", name_localizations: th("ม็อดในเกม") },
        { name: "Aqualis player list", value: "playerlist", name_localizations: th("รายชื่อผู้เล่น Aqualis") },
      ],
    }],
  },
  {
    name: "player",
    description: "Check if a Minecraft player uses Aqualis",
    description_localizations: th("เช็กว่าผู้เล่น Minecraft คนนี้ใช้ Aqualis ไหม"),
    options: [{
      type: STRING,
      name: "name",
      description: "Minecraft name",
      description_localizations: th("ชื่อในเกม Minecraft"),
      required: true,
      min_length: 1,
      max_length: 16,
    }],
  },
  {
    name: "online",
    description: "How many players use the Aqualis player list",
    description_localizations: th("มีผู้เล่นใช้รายชื่อผู้เล่น Aqualis กี่คน"),
  },
  {
    name: "bug",
    description: "Report a bug to the Aqualis team",
    description_localizations: th("แจ้งบั๊กให้ทีม Aqualis"),
  },
  {
    name: "setup-rules",
    description: "Post the rules with a button that gives a role (admins)",
    description_localizations: th("โพสต์กฎพร้อมปุ่มรับยศ (สำหรับแอดมิน)"),
    default_member_permissions: MANAGE_GUILD,
    contexts: [0],
    options: [
      {
        type: ROLE,
        name: "role",
        description: "Role to give after accepting",
        description_localizations: th("ยศที่จะได้หลังกดยอมรับ"),
        required: true,
      },
      {
        type: CHANNEL,
        name: "channel",
        description: "Where to post (default: here)",
        description_localizations: th("โพสต์ที่ช่องไหน (ถ้าไม่เลือกคือช่องนี้)"),
        required: false,
        channel_types: [0, 5],
      },
    ],
  },
];
