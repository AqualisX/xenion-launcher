// What the bot answers. Everything that talks to the network comes in `deps`, so the tests run it
// without Discord or the database.

import {
  APPLICATION_COMMAND, CHANNEL_MESSAGE, DEFERRED, DiscordError, EPHEMERAL, MESSAGE_COMPONENT, MODAL, MODAL_SUBMIT, PING, PONG,
} from "./discord.ts";
import { FAQ_TOPICS, type FaqTopic, GROUP_CHOICES } from "./commands.ts";
import { BLUE, GUILD, ICON, LAST_OLD_BUILD, NAME, RED, RELEASES_PAGE, SHORT, SITE, VERSIONS } from "./brand.ts";
import { MODS } from "./mods.ts";
import { announcement, type Release } from "./release.ts";

// deno-lint-ignore no-explicit-any
type Any = any;

export type Deps = {
  latest(fresh?: boolean): Promise<Release | null>;
  db(fn: string, args?: Record<string, unknown>): Promise<Any>;
  /** Discord REST as the bot. */
  rest(method: string, path: string, body?: unknown, reason?: string): Promise<Any>;
  /** Work that goes on after the answer is sent. */
  later(work: Promise<unknown>): void;
  wait(ms: number): Promise<void>;
};

export type Lang = "th" | "en";
export const langOf = (i: Any): Lang => (String(i?.locale ?? "").startsWith("th") ? "th" : "en");
const t = (l: Lang, th: string, en: string) => (l === "th" ? th : en);

const NO_PINGS = { parse: [] as string[] };
const P = {
  ADMIN: 1n << 3n, MANAGE_GUILD: 1n << 5n, MANAGE_THREADS: 1n << 34n,
  // never on a role anybody can get by pressing a button: kick, ban, admin, channels, server, messages,
  // mention everyone, nicknames, roles, webhooks, emoji, events, threads, timeouts
  POWER: [1, 2, 3, 4, 5, 13, 17, 27, 28, 29, 30, 33, 34, 40].reduce((a, n) => a | (1n << BigInt(n)), 0n),
};

const button = (style: number, label: string, custom_id: string) => ({ type: 2, style, label, custom_id });
const open = (label: string, url: string) => ({ type: 2, style: 5, label, url });
const row = (...components: unknown[]) => ({ type: 1, components });

function reply(content: string, o: { hidden?: boolean; embeds?: unknown[]; components?: unknown[] } = {}) {
  return {
    type: CHANNEL_MESSAGE,
    data: { content, embeds: o.embeds, components: o.components, flags: o.hidden ? EPHEMERAL : undefined, allowed_mentions: NO_PINGS },
  };
}
const hidden = (content: string) => reply(content, { hidden: true });
const card = (title: string, description: string, more: Any = {}, o: { hidden?: boolean; components?: unknown[] } = {}) =>
  reply("", { ...o, embeds: [{ color: BLUE, title, description, ...more }] });

const option = (i: Any, name: string): Any => (i?.data?.options ?? []).find((o: Any) => o.name === name)?.value;
const can = (i: Any, bits: bigint): boolean => {
  try { return (BigInt(i?.member?.permissions ?? "0") & (P.ADMIN | bits)) !== 0n; } catch { return false; }
};

// ---------------------------------------------------------------- texts

export function faqText(topic: FaqTopic, l: Lang): { title: string; body: string } {
  const F: Record<FaqTopic, [string, string, string, string]> = {
    install: [
      "วิธีติดตั้ง",
      `1. ใช้ \`/download\` แล้วกดดาวน์โหลด\n2. เปิดไฟล์ ถ้ามือถือถาม ให้อนุญาตการติดตั้งแอปจากแหล่งนี้\n3. เปิดแอปแล้วล็อกอินด้วยบัญชี Microsoft ที่มี Minecraft: Java Edition\n\nต้องใช้ Android 12 ขึ้นไป`,
      "How to install",
      "1. Use `/download` and press the download button.\n2. Open the file. If your phone asks, allow installing unknown apps.\n3. Open the app and sign in with the Microsoft account that owns Minecraft: Java Edition.\n\nNeeds Android 12 or newer.",
    ],
    update: [
      "การอัปเดต",
      "เมื่อมีเวอร์ชันใหม่ แอปจะบอกตอนเปิดพร้อมปุ่มอัปเดต และตรวจไฟล์กับหน้า Release ทางการก่อนติดตั้งทุกครั้ง\nอยากให้บอทเรียกตอนมีของใหม่ ให้กดรับยศอัปเดตในช่องเลือกยศ",
      "Updates",
      "When a new version is out, the app tells you when you open it and shows an update button. The file is checked against the official release before it installs.\nWant a ping here too? Pick the update role in the roles channel.",
    ],
    performance: [
      "เล่นลื่นขึ้น / FPS มากขึ้น",
      `• ${SHORT} ตั้งหน่วยความจำ ขนาดภาพ และระยะมองให้เหมาะกับมือถือเอง กด **Tune again** ใน Settings เพื่อให้ตั้งใหม่ได้\n• ลด **Resolution** ใน Settings > Graphics ภาพจะหยาบลงนิดแต่ลื่นขึ้นและเครื่องเย็นลง\n• ภาพดำหรือภาพเพี้ยน ลองเปลี่ยน **Renderer**\n• ในเกม เปิดม็อดหมวด **Performance**`,
      "Smoother game / more FPS",
      `• ${SHORT} picks memory, picture size and view distance for your phone. Press **Tune again** in Settings to pick again.\n• Lower **Resolution** in Settings > Graphics: a little less sharp, but faster and cooler.\n• Black or broken picture? Try another **Renderer**.\n• In game, turn on the mods under **Performance**.`,
    ],
    coins: [
      "เหรียญและ Shop",
      `เล่นเกมได้ 1 เหรียญทุกนาที สูงสุดวันละ 120 เหรียญ เอาไปแลกของแต่งตัวใน Shop ของแอป\nผูก Fenix ID กับ Discord ด้วย \`/link\` แล้วกด \`/daily\` รับเพิ่มได้ทุกวัน\nเหรียญซื้อด้วยเงินจริงไม่ได้ และโอนให้คนอื่นไม่ได้\n\nมีใน Fenix 3.0 ขึ้นไป`,
      "Coins and the Shop",
      "You earn 1 coin for each minute you play, up to 120 a day, and spend them on looks in the app's Shop.\nLink your Fenix ID with `/link`, then use `/daily` for more every day.\nCoins can't be bought with money or given to anyone else.\n\nIn Fenix 3.0 and newer.",
    ],
    playerlist: [
      "รายชื่อผู้เล่น",
      `ถ้าเปิดไว้ คนอื่นที่ใช้ ${SHORT} จะเห็นดาวหน้าชื่อและของแต่งตัวของคุณ ปิดไว้จนกว่าคุณจะเปิดเอง\nเก็บแค่ชื่อในเกม, Minecraft UUID, ของที่ใส่ และเวลาที่เห็นล่าสุด\nเช็กชื่อด้วย \`/player\``,
      "The player list",
      `If you turn it on, others who use ${SHORT} see the star by your name and what you wear. It stays off until you turn it on.\nIt keeps only your player name, Minecraft UUID, what you wear and when you were last seen.\nCheck a name with \`/player\`.`,
    ],
  };
  const f = F[topic];
  return l === "th" ? { title: f[0], body: f[1] } : { title: f[2], body: f[3] };
}

export const rulesMessage = () => ({
  embeds: [{
    color: BLUE,
    title: "กฎของเซิร์ฟเวอร์ • Server rules",
    description:
      "1. สุภาพกับทุกคน ไม่ด่า ไม่เหยียด\n2. ห้ามสแปมหรือโฆษณา\n3. ห้ามแชร์โปรแกรมโกงหรือไฟล์อันตราย\n4. อย่าโพสต์ข้อมูลส่วนตัวของใคร\n5. ทำตามกฎของ Discord\n\n" +
      "1. Be kind to everyone. No insults or hate.\n2. No spam or ads.\n3. No cheats or unsafe files.\n4. Don't post anyone's personal info.\n5. Follow Discord's rules.",
    thumbnail: { url: ICON },
  }],
  components: [row(button(3, "ยอมรับกฎ • Accept", "rules"))],
  allowed_mentions: NO_PINGS,
});

const roleKey = (id: string) => `role_${id.replaceAll(".", "_")}`;
export const ROLES = [
  { key: "role_updates", label: "แจ้งอัปเดต • Updates", role: "Updates" },
  ...VERSIONS.map((v) => ({ key: roleKey(v.id), label: v.id, role: `Minecraft ${v.id}` })),
];
export const rolesMessage = () => ({
  embeds: [{
    color: BLUE,
    title: "เลือกยศของคุณ • Pick your roles",
    description:
      "กดเพื่อรับ กดอีกครั้งเพื่อเอาออก\n**แจ้งอัปเดต** = เรียกคุณตอนมีเวอร์ชันใหม่ ที่เหลือคือเวอร์ชัน Minecraft ที่คุณเล่น\n\n" +
      "Press to get one, press again to remove it.\n**Updates** = a ping when a new version is out. The rest are the Minecraft versions you play.",
  }],
  components: [0, 3].map((n) => row(...ROLES.slice(n, n + 3).map((r) => button(r.key === "role_updates" ? 1 : 2, r.label, r.key)))),
  allowed_mentions: NO_PINGS,
});

export const bugsMessage = () => ({
  embeds: [{
    color: BLUE,
    title: "เจอบั๊ก? • Found a bug?",
    description:
      "กดปุ่มด้านล่าง บอทจะเปิดห้องที่มีแค่คุณกับทีม ส่งภาพ คลิป หรือไฟล์ log ในห้องนั้นได้เลย\n\n" +
      "Press the button and I open a room for just you and the team. Send pictures, clips or the log file there.",
  }],
  components: [row(button(1, "แจ้งบั๊ก • Report a bug", "bug"))],
  allowed_mentions: NO_PINGS,
});

export function bugModal(l: Lang) {
  const field = (custom_id: string, style: number, label: string, required: boolean, max_length: number, placeholder: string) =>
    row({ type: 4, custom_id, style, label, required, max_length, placeholder });
  return {
    type: MODAL,
    data: {
      custom_id: "bug",
      title: t(l, "แจ้งบั๊ก", "Report a bug"),
      components: [
        field("what", 2, t(l, "เกิดอะไรขึ้น?", "What went wrong?"), true, 1000, t(l, "เช่น เกมเด้งตอนเข้าเซิร์ฟเวอร์", "e.g. the game closes when I join a server")),
        field("steps", 2, t(l, "ทำยังไงถึงเจอ? (ถ้ารู้)", "How can we see it too? (if you know)"), false, 1000, t(l, "1. เปิดเกม 2. ...", "1. Start the game 2. ...")),
        field("version", 1, t(l, "เล่น Minecraft เวอร์ชันไหน?", "Which Minecraft version?"), false, 40, VERSIONS[1].id),
        field("device", 1, t(l, "รุ่นมือถือ", "Your phone"), false, 80, "Galaxy A54, Android 15"),
      ],
    },
  };
}

// ---------------------------------------------------------------- commands

/** These answers everybody in the channel sees; the rest only you do. */
const PUBLIC = ["download", "versions", "mods", "faq", "player", "online"];

const coins = (l: Lang, n: number) => t(l, `**${n}** เหรียญ`, `**${n}** ${n === 1 ? "coin" : "coins"}`);
const HOW_TO_LINK = (l: Lang) => t(l,
  `1. เปิดแอป ${SHORT} (3.0 ขึ้นไป) แล้วล็อกอิน Fenix ID\n2. ไปที่หน้าโปรไฟล์ กด **Link Discord** จะได้รหัส 8 ตัว\n3. กลับมาพิมพ์ \`/link code:รหัสของคุณ\`\n\nรหัสใช้ได้ 10 นาที ผูกครั้งแรกได้ 100 เหรียญ และรับเพิ่มได้ทุกวันด้วย \`/daily\``,
  `1. Open ${SHORT} (3.0 or newer) and sign in with your Fenix ID.\n2. On your profile, press **Link Discord** to get a code of 8 characters.\n3. Come back and type \`/link code:your code\`\n\nThe code works for 10 minutes. The first link gives 100 coins, and \`/daily\` gives more every day.`);
const notLinked = (l: Lang) => card(t(l, "ยังไม่ได้ผูก Fenix ID", "Your Fenix ID isn't linked yet"), HOW_TO_LINK(l), {}, { hidden: true });

async function command(i: Any, d: Deps, l: Lang): Promise<Any> {
  const user = i.member.user.id as string;
  switch (i.data?.name) {
    case "download": {
      const r = await d.latest();
      if (!r) {
        return reply(t(l, "ตอนนี้ดึงข้อมูลจาก GitHub ไม่ได้ กดดูที่หน้าดาวน์โหลดแทนได้เลย", "GitHub isn't answering right now. Try the download page."), {
          components: [row(open(t(l, "หน้าดาวน์โหลด", "Download page"), RELEASES_PAGE))],
        });
      }
      const soon = r.build <= LAST_OLD_BUILD
        ? t(l, `\n\nตัวนี้ยังใช้ชื่อเก่า (Aqualis) ${SHORT} 3.0 กำลังจะมา`, `\n\nThis one still has our old name, Aqualis. ${SHORT} 3.0 is coming soon.`) : "";
      return card(r.name, t(l, "เวอร์ชันล่าสุด สำหรับ Android 12 ขึ้นไป", "The newest version, for Android 12 or newer.") + (r.mb ? ` (${r.mb} MB)` : "") + soon,
        { thumbnail: { url: ICON }, timestamp: r.date || undefined },
        { components: [row(open(t(l, "ดาวน์โหลด", "Download"), r.apk ?? r.url), open(t(l, "มีอะไรใหม่", "What's new"), r.url), open(t(l, "เว็บไซต์", "Website"), SITE))] });
    }
    case "versions":
      return card(t(l, `${SHORT} 3.0 เล่นเวอร์ชันไหนได้บ้าง`, `What ${SHORT} 3.0 can play`),
        VERSIONS.map((v) => `**${v.id}** ${v.name}${v.test ? t(l, " (กำลังทดสอบ)", " (testing)") : t(l, " (เสถียร)", " (stable)")}`).join("\n") +
        t(l, "\n\nแต่ละเวอร์ชันมีโลก ม็อด และการตั้งค่าแยกกัน", "\n\nEach one keeps its own worlds, mods and options."));
    case "mods": {
      const group = GROUP_CHOICES.find((g) => g.value === option(i, "group"));
      if (group) {
        const list = MODS.filter((m) => m.group === group.value);
        const desc = list.map((m) => `**${m.title}**: ${m.help.split(/(?<=\.)\s/)[0]}`).join("\n");
        return card(`${group.name} (${list.length})`, desc.length > 4000 ? desc.slice(0, 3990) + "…" : desc);
      }
      return card(t(l, `ม็อดใน ${SHORT} 3.0 (${MODS.length})`, `Mods in ${SHORT} 3.0 (${MODS.length})`),
        t(l, "ใช้ `/mods group:` ดูว่าแต่ละตัวทำอะไร", "Use `/mods group:` to see what each one does."), {
          fields: GROUP_CHOICES.map((g) => {
            const list = MODS.filter((m) => m.group === g.value);
            return { name: `${g.name} (${list.length})`, value: list.map((m) => m.title).join(", ").slice(0, 1024) };
          }),
        });
    }
    case "faq": {
      const topic = option(i, "topic") as FaqTopic;
      if (!FAQ_TOPICS.includes(topic)) return hidden(t(l, "ไม่รู้จักหัวข้อนี้", "I don't know that topic."));
      const f = faqText(topic, l);
      return card(f.title, f.body);
    }
    case "player": {
      const name = String(option(i, "name") ?? "").trim();
      if (!/^[A-Za-z0-9_]{1,16}$/.test(name)) {
        return hidden(t(l, "ชื่อ Minecraft มีได้แค่ A-Z, 0-9 และ _ ไม่เกิน 16 ตัว", "Minecraft names have only A-Z, 0-9 and _, up to 16 characters."));
      }
      const p = (await d.db("lookup", { p_names: [name] }))?.[0];
      if (!p) {
        return card(name.replaceAll("_", "\\_"), t(l,
          "ไม่อยู่ในรายชื่อผู้เล่น จะเห็นเฉพาะคนที่เปิดรายชื่อไว้เองและเล่นใน 30 วันที่ผ่านมา",
          "Not on the player list. It only shows people who turned it on and played in the last 30 days."));
      }
      return card(String(p.name).replaceAll("_", "\\_"), t(l, `ใช้ ${NAME}`, `Uses ${NAME}`), { thumbnail: { url: `https://mc-heads.net/avatar/${encodeURIComponent(p.name)}/64` } });
    }
    case "online": {
      const [now, seen] = await Promise.all([d.db("fenix_online"), d.db("aqualis_stats")]);
      const s = Array.isArray(seen) ? seen[0] : seen;
      return card(t(l, `ตอนนี้มีคนเปิด ${SHORT} อยู่ ${now} คน`, `${now} ${now === 1 ? "person has" : "people have"} ${SHORT} open now`), t(l,
        `เล่นใน 24 ชั่วโมงที่ผ่านมา: **${s?.day ?? 0}**\nเล่นใน 7 วันที่ผ่านมา: **${s?.week ?? 0}**\n(สองบรรทัดนี้นับเฉพาะคนที่เปิดรายชื่อผู้เล่น)`,
        `Played in the last 24 hours: **${s?.day ?? 0}**\nPlayed in the last 7 days: **${s?.week ?? 0}**\n(These two count only people on the player list.)`));
    }
    case "bug":
      return bugModal(l);
    case "link": {
      const code = String(option(i, "code") ?? "");
      if (!code) return card(t(l, "ผูก Fenix ID กับ Discord", "Link your Fenix ID"), HOW_TO_LINK(l), {}, { hidden: true });
      const r = await d.db("discord_link", { p_discord: user, p_code: code });
      if (r.result === "ok") {
        return card(t(l, "ผูกเรียบร้อย", "Linked"), (r.name ? `**${String(r.name).replaceAll("_", "\\_")}**\n` : "") +
          (r.bonus ? t(l, `ได้ ${coins(l, r.bonus)} เป็นของขวัญ\n`, `You got ${coins(l, r.bonus)} as a gift.\n`) : "") +
          t(l, "ใช้ `/daily` รับเหรียญของวันนี้ได้เลย", "Use `/daily` for today's coins."), {}, { hidden: true });
      }
      const why: Record<string, [string, string]> = {
        bad_code: ["รหัสไม่ถูกหรือหมดอายุแล้ว กดเอารหัสใหม่ในแอปแล้วลองอีกครั้ง", "That code is wrong or too old. Get a new one in the app and try again."],
        slow_down: ["ลองผิดหลายครั้งแล้ว รอหนึ่งชั่วโมงค่อยลองใหม่นะ", "Too many wrong codes. Try again in an hour."],
        new_discord: ["บัญชี Discord นี้เพิ่งสร้าง ต้องมีอายุ 7 วันขึ้นไปถึงจะผูกได้", "This Discord account is new. It can be linked once it is 7 days old."],
        already: ["Discord นี้ผูก Fenix ID ไว้แล้ว ถ้าจะเปลี่ยน ใช้ `/unlink` ก่อน", "This Discord account already has a Fenix ID. Use `/unlink` first to change it."],
        taken: ["Fenix ID นี้ผูกกับ Discord อื่นอยู่ เลิกผูกในหน้าโปรไฟล์ของแอปก่อน", "That Fenix ID is linked to another Discord account. Unlink it on your profile in the app first."],
        no_wallet: ["เปิดหน้า Shop ในแอปสักครั้งก่อน แล้วลองใหม่", "Open the Shop in the app once, then try again."],
      };
      const w = why[r.result] ?? why.bad_code;
      return hidden(t(l, w[0], w[1]));
    }
    case "unlink":
      return hidden(await d.db("discord_unlink", { p_discord: user })
        ? t(l, "เลิกผูกแล้ว เหรียญและไอเทมใน Fenix ID ยังอยู่ครบ", "Unlinked. The coins and items in your Fenix ID are still there.")
        : t(l, "ยังไม่ได้ผูกไว้", "There was no link."));
    case "daily": {
      const r = await d.db("discord_daily", { p_discord: user });
      if (r.result === "not_linked") return notLinked(l);
      const next = `<t:${Math.floor(Date.now() / 1000) + Number(r.next ?? 0)}:R>`;
      if (r.result !== "ok") return hidden(t(l, `วันนี้รับไปแล้ว รับครั้งต่อไปได้ ${next}`, `You already got today's coins. The next are ready ${next}.`));
      return card(t(l, `+${r.coins} เหรียญ`, `+${r.coins} coins`), t(l,
        `มาติดกัน ${r.streak} วันแล้ว ตอนนี้มี ${coins(l, r.balance)}\nรับครั้งต่อไปได้ ${next} (มาทุกวันได้มากขึ้น สูงสุดวันละ 50)`,
        `${r.streak} ${r.streak === 1 ? "day" : "days"} in a row. You have ${coins(l, r.balance)}.\nThe next are ready ${next} (every day in a row gives more, up to 50).`), {}, { hidden: true });
    }
    case "profile": {
      const p = await d.db("discord_me", { p_discord: user });
      if (!p) return notLinked(l);
      const items = (p.items ?? []) as string[];
      return card(p.name ? String(p.name).replaceAll("_", "\\_") : t(l, "ยังไม่ได้ตั้งชื่อ", "No name yet"), "", {
        fields: [
          { name: t(l, "เหรียญ", "Coins"), value: p.unlimited ? "∞" : String(p.balance ?? 0), inline: true },
          { name: t(l, "ความสำเร็จ", "Achievements"), value: String(p.badges ?? 0), inline: true },
          { name: t(l, "รับเหรียญติดกัน", "Days in a row"), value: String(p.streak ?? 0), inline: true },
          { name: t(l, `ไอเทม (${items.length})`, `Items (${items.length})`), value: (items.join(", ") || t(l, "ยังไม่มี", "None yet")).slice(0, 1024) },
        ],
      }, { hidden: true, components: p.today ? undefined : [row(button(1, t(l, "รับเหรียญวันนี้", "Get today's coins"), "daily"))] });
    }
  }
  if (!can(i, P.MANAGE_GUILD)) return hidden(t(l, "คำสั่งนี้ใช้ได้เฉพาะแอดมิน", "Only admins can use this."));
  switch (i.data?.name) {
    case "setup": return await setup(i, d, l);
    case "announce": {
      const c = await d.db("discord_config_get");
      if (!c.news) return hidden(t(l, "ยังไม่ได้เลือกช่องประกาศ ใช้ `/setup news:` ก่อน", "No news channel yet. Use `/setup news:` first."));
      const r = await d.latest(true);
      if (!r) return hidden(t(l, "ดึงข้อมูลจาก GitHub ไม่ได้ ลองใหม่อีกครั้ง", "GitHub didn't answer. Try again."));
      await d.rest("POST", `/channels/${c.news}/messages`, announcement(r, c.role_updates ?? null));
      await d.db("discord_config_set", { p_k: "announced", p_v: r.tag });
      return hidden(t(l, `ประกาศ ${r.name} แล้วที่ <#${c.news}>`, `Posted ${r.name} in <#${c.news}>.`));
    }
    case "event": {
      const n = Number(option(i, "coins")), people = Number(option(i, "people")), hours = Number(option(i, "hours") ?? 24);
      const g = await d.db("discord_gift_new", { p_coins: n, p_people: people, p_hours: hours });
      if (!g) return hidden(t(l, "แจกได้ไม่เกินคนละ 500 เหรียญ ครั้งละ 500 คน วันละ 10 ครั้ง", "At most 500 coins each, 500 people, and 10 events a day."));
      await d.rest("POST", `/channels/${i.channel_id}/messages`, {
        embeds: [{
          color: BLUE,
          title: `แจก ${n} เหรียญ • ${n} coins each`,
          description: `${people} คนแรกที่กดปุ่ม หมดเวลา <t:${g.until}:R>\nผูก Fenix ID ก่อนด้วย \`/link\`\n\nFor the first ${people} to press the button. Ends <t:${g.until}:R>.\nLink your Fenix ID first with \`/link\`.`,
          thumbnail: { url: ICON },
        }],
        components: [row(button(3, "รับเหรียญ • Get the coins", `gift:${g.id}`))],
        allowed_mentions: NO_PINGS,
      });
      return hidden(t(l, "โพสต์แล้ว", "Posted."));
    }
  }
  return hidden(t(l, "ไม่รู้จักคำสั่งนี้", "I don't know that command."));
}

// ---------------------------------------------------------------- setting the server up

const why = (l: Lang, e: unknown) => e instanceof DiscordError && (e.status === 403 || e.status === 404)
  ? t(l, "บอทไม่มีสิทธิ์ในช่องนั้น หรือยศของบอทอยู่ต่ำเกินไป", "I'm not allowed to do that there, or my role is too low")
  : t(l, "ไม่สำเร็จ ลองใหม่อีกครั้ง", "It didn't work, try again");

/** The id of our role kept as [key], made again when it is gone. It has no permissions of its own. */
async function ensureRole(d: Deps, c: Any, have: Any[], key: string, name: string): Promise<string> {
  if (c[key] && have.some((r) => r.id === c[key])) return c[key];
  const made = await d.rest("POST", `/guilds/${GUILD}/roles`, { name, permissions: "0", mentionable: false, hoist: false }, "Made by /setup");
  have.push(made);
  await d.db("discord_config_set", { p_k: key, p_v: made.id });
  return c[key] = made.id;
}

async function setup(i: Any, d: Deps, l: Lang): Promise<Any> {
  const o = (name: string) => option(i, name) as string | undefined;
  const c = await d.db("discord_config_get");
  const have = await d.rest("GET", `/guilds/${GUILD}/roles`) as Any[];
  const keep = (k: string, v: string) => d.db("discord_config_set", { p_k: k, p_v: v });
  const lines: string[] = [];
  const step = async (what: string, work: () => Promise<unknown>) => {
    try { await work(); lines.push(`✅ ${what}`); } catch (e) {
      console.error("setup", e instanceof Error ? e.message : e);
      lines.push(`❌ ${what}: ${why(l, e)}`);
    }
  };

  const member = o("member"), team = o("team");
  if (member) {
    const r = have.find((x) => x.id === member);
    if (!r || r.managed || member === GUILD) return hidden(t(l, "`member`: เลือกยศธรรมดา ไม่ใช่ @everyone หรือยศของบอท", "`member`: pick a normal role, not @everyone or a bot's role."));
    if ((BigInt(r.permissions ?? "0") & P.POWER) !== 0n) {
      return hidden(t(l, "`member`: ยศนี้มีสิทธิ์จัดการเซิร์ฟเวอร์ ไม่ควรแจกให้ทุกคน เลือกยศอื่นนะ", "`member`: that role can manage things, so it isn't safe to give to everyone. Pick another."));
    }
    await keep("member", member); c.member = member;
  }
  if (team) {
    if (team === GUILD) return hidden(t(l, "`team`: เลือกยศของทีม ไม่ใช่ @everyone", "`team`: pick your team's role, not @everyone."));
    await keep("team", team); c.team = team;
    lines.push(`✅ ${t(l, "ทีม", "Team")}: <@&${team}>`);
  }
  if (o("rules")) {
    await step(`${t(l, "กฎ", "Rules")}: <#${o("rules")}>`, async () => {
      await ensureRole(d, c, have, "member", "Member");
      await d.rest("POST", `/channels/${o("rules")}/messages`, rulesMessage());
    });
  }
  if (o("roles")) {
    await step(`${t(l, "เลือกยศ", "Roles")}: <#${o("roles")}>`, async () => {
      for (const r of ROLES) await ensureRole(d, c, have, r.key, r.role);
      await d.rest("POST", `/channels/${o("roles")}/messages`, rolesMessage());
    });
  }
  if (o("bugs")) {
    await step(`${t(l, "แจ้งบั๊ก", "Bugs")}: <#${o("bugs")}>`, async () => {
      await d.rest("POST", `/channels/${o("bugs")}/messages`, bugsMessage());
      await keep("bugs", o("bugs")!); c.bugs = o("bugs");
    });
  }
  if (o("news")) {
    await step(`${t(l, "ประกาศ", "News")}: <#${o("news")}>`, async () => {
      await ensureRole(d, c, have, "role_updates", "Updates");
      const r = await d.latest(true);
      if (r && !c.announced) await keep("announced", r.tag); // what is out already isn't news
      await keep("news", o("news")!); c.news = o("news");
    });
  }
  if (!lines.length && !member) {
    const now = (k: string, mark: string) => c[k] ? `<${mark}${c[k]}>` : t(l, "ยังไม่ได้ตั้ง", "not set");
    return card(t(l, "ตั้งค่าบอท", "Set the bot up"), t(l,
      "พิมพ์ `/setup` แล้วเลือกช่องที่ต้องการ เลือกทีเดียวหลายอันได้ เช่น `rules`, `roles`, `bugs`, `news`\n\n",
      "Type `/setup` and pick your channels; several at once is fine: `rules`, `roles`, `bugs`, `news`.\n\n") +
      `${t(l, "ยศหลังรับกฎ", "Role for the rules")}: ${now("member", "@&")}\n${t(l, "ทีม", "Team")}: ${now("team", "@&")}\n${t(l, "แจ้งบั๊ก", "Bugs")}: ${now("bugs", "#")}\n${t(l, "ประกาศ", "News")}: ${now("news", "#")}`, {}, { hidden: true });
  }
  if (member) lines.unshift(`✅ ${t(l, "ยศหลังรับกฎ", "Role for the rules")}: <@&${member}>`);
  if (c.bugs && !c.team) lines.push(t(l, "เลือก `team:` ด้วยนะ ไม่งั้นห้องแจ้งบั๊กจะเรียกแค่เจ้าของเซิร์ฟเวอร์", "Pick `team:` too, or bug rooms call only the server's owner."));
  return hidden(lines.join("\n"));
}

// ---------------------------------------------------------------- buttons

async function toggle(i: Any, d: Deps, l: Lang, key: string, name: string): Promise<Any> {
  const c = await d.db("discord_config_get"), id = c[key];
  const broken = hidden(t(l, "ให้ยศไม่ได้ ช่วยบอกแอดมินให้ใช้ `/setup` อีกครั้ง และวางยศของบอทไว้สูงกว่ายศนี้", "I couldn't change that role. Please tell an admin to use `/setup` again and to keep my role above it."));
  if (!id) return broken;
  const rules = key === "member", has = (i.member.roles ?? []).includes(id);
  if (rules && has) return hidden(t(l, "คุณยอมรับกฎไปแล้ว", "You already accepted the rules."));
  try {
    await d.rest(has ? "DELETE" : "PUT", `/guilds/${GUILD}/members/${i.member.user.id}/roles/${id}`, undefined, rules ? "Accepted the rules" : "Picked by the member");
  } catch (e) {
    if (e instanceof DiscordError && (e.status === 403 || e.status === 404)) return broken;
    throw e;
  }
  if (rules) return hidden(t(l, `ยินดีต้อนรับสู่ ${NAME} ได้รับยศแล้ว`, `Welcome to ${NAME}. You got the role.`));
  return hidden(has ? t(l, `เอายศ **${name}** ออกแล้ว`, `Removed **${name}**.`) : t(l, `ได้ยศ **${name}** แล้ว`, `You got **${name}**.`));
}

async function component(i: Any, d: Deps, l: Lang): Promise<Any> {
  const id = String(i.data?.custom_id ?? ""), user = i.member.user.id as string;
  if (id === "rules") return await toggle(i, d, l, "member", "");
  const r = ROLES.find((x) => x.key === id);
  if (r) return await toggle(i, d, l, r.key, r.role);
  if (id === "bug") return bugModal(l);
  if (id === "daily") return await command({ ...i, data: { name: "daily" } }, d, l);
  const gift = /^gift:([0-9a-f-]{36})$/.exec(id)?.[1];
  if (gift) {
    const g = await d.db("discord_gift_take", { p_discord: user, p_id: gift });
    switch (g.result) {
      case "ok": return hidden(t(l, `ได้ ${coins(l, g.coins)} แล้ว ตอนนี้มี ${coins(l, g.balance)}`, `You got ${coins(l, g.coins)}. Now you have ${coins(l, g.balance)}.`));
      case "had": return hidden(t(l, "คุณรับไปแล้ว", "You already got yours."));
      case "gone": return hidden(t(l, "หมดแล้ว ไว้รอบหน้านะ", "They are all gone. Better luck next time."));
      case "over": return hidden(t(l, "หมดเวลาแล้ว", "This has ended."));
      default: return notLinked(l);
    }
  }
  const who = /^close:(\d{5,25})$/.exec(id)?.[1];
  if (who) {
    if (user !== who && !can(i, P.MANAGE_THREADS)) {
      const c = await d.db("discord_config_get");
      if (!c.team || !(i.member.roles ?? []).includes(c.team)) return hidden(t(l, "ปิดได้เฉพาะคนที่แจ้งกับทีม", "Only the person who reported it and the team can close it."));
    }
    // a little later: a message in an archived room opens it again
    d.later(d.wait(1500).then(() => d.rest("PATCH", `/channels/${i.channel_id}`, { archived: true, locked: true }, "Closed with the button")));
    return reply(`ปิดห้องแล้วโดย <@${user}> ขอบคุณที่ช่วยแจ้ง • Closed by <@${user}>. Thank you for telling us.`);
  }
  return hidden(t(l, "ปุ่มนี้ใช้ไม่ได้แล้ว", "This button no longer works."));
}

// ---------------------------------------------------------------- a bug's private room

const ROOMS = 2; // open at once for one person

async function bugRoom(i: Any, d: Deps, l: Lang): Promise<Any> {
  const v: Record<string, string> = {};
  for (const r of i.data?.components ?? []) for (const c of r.components ?? []) v[c.custom_id] = String(c.value ?? "").trim().slice(0, 1000);
  if (!v.what) return hidden(t(l, "บอกหน่อยว่าเกิดอะไรขึ้น", "Please say what went wrong."));
  const c = await d.db("discord_config_get");
  if (!c.bugs) return hidden(t(l, "ยังไม่ได้ตั้งช่องแจ้งบั๊ก บอกแอดมินให้ใช้ `/setup bugs:`", "Bug reports aren't set up yet. Please tell an admin to use `/setup bugs:`."));
  const user = i.member.user, mark = `#${user.id.slice(-6)}`;
  const active = (await d.rest("GET", `/guilds/${GUILD}/threads/active`))?.threads ?? [];
  const mine = active.filter((x: Any) => x.parent_id === c.bugs && x.type === 12 && String(x.name).endsWith(mark));
  if (mine.length >= ROOMS) return hidden(t(l, `คุณมีห้องที่ยังเปิดอยู่: ${mine.map((x: Any) => `<#${x.id}>`).join(" ")} เล่าต่อในนั้นได้เลย`, `You still have open rooms: ${mine.map((x: Any) => `<#${x.id}>`).join(" ")}. Please go on there.`));

  const about = v.what.replace(/\s+/g, " ").replace(/[`*_~|<>@#]/g, "").slice(0, 60);
  let room: Any;
  try {
    room = await d.rest("POST", `/channels/${c.bugs}/threads`, { name: `${about || "bug"} ${mark}`, type: 12, invitable: false, auto_archive_duration: 10080 });
  } catch (e) {
    if (e instanceof DiscordError && (e.status === 403 || e.status === 404)) return hidden(t(l, "เปิดห้องไม่ได้ ช่วยบอกแอดมินว่าบอทไม่มีสิทธิ์สร้างห้องส่วนตัวในช่องแจ้งบั๊ก", "I couldn't open a room. Please tell an admin that I may not create private threads in the bug channel."));
    throw e;
  }
  const fields = [{ name: t(l, "เกิดอะไรขึ้น", "What went wrong"), value: v.what }];
  if (v.steps) fields.push({ name: t(l, "ทำยังไงถึงเจอ", "How to see it"), value: v.steps });
  if (v.version) fields.push({ name: "Minecraft", value: v.version.slice(0, 40) });
  if (v.device) fields.push({ name: t(l, "มือถือ", "Phone"), value: v.device.slice(0, 80) });
  try {
    await d.rest("PUT", `/channels/${room.id}/thread-members/${user.id}`);
    await d.rest("POST", `/channels/${room.id}/messages`, {
      content: `<@${user.id}>${c.team ? ` <@&${c.team}>` : ""}\n` + t(l,
        "ส่งภาพ คลิป หรือไฟล์ log ในห้องนี้ได้เลย (ในแอป: Settings > About > Last crash report) มีแค่คุณกับทีมที่เห็น",
        "Send pictures, clips or the log here (in the app: Settings > About > Last crash report). Only you and the team can see it."),
      embeds: [{ color: RED, fields, footer: { text: `${user.username}` } }],
      components: [row(button(2, "ปิดห้อง • Close", `close:${user.id}`))],
      allowed_mentions: { users: [user.id], roles: c.team ? [c.team] : [] },
    });
  } catch (e) {
    d.later(d.rest("DELETE", `/channels/${room.id}`).catch(() => {})); // not a room nobody can use
    throw e;
  }
  if (!c.team) { // nobody to call: at least the server's owner comes in
    d.later(d.rest("GET", `/guilds/${GUILD}`).then((g: Any) => d.rest("PUT", `/channels/${room.id}/thread-members/${g.owner_id}`)).catch(() => {}));
  }
  return hidden(t(l, `เปิดห้องให้แล้ว: <#${room.id}>`, `Your room is open: <#${room.id}>`));
}

// ---------------------------------------------------------------- in and out

async function handle(i: Any, d: Deps, l: Lang): Promise<Any> {
  try {
    if (i?.guild_id !== GUILD || !i.member?.user?.id) return hidden(t(l, `ใช้ได้เฉพาะในเซิร์ฟเวอร์ของ ${NAME}`, `This works only in the ${NAME} server.`));
    if (i.type === APPLICATION_COMMAND) return await command(i, d, l);
    if (i.type === MESSAGE_COMPONENT) return await component(i, d, l);
    if (i.type === MODAL_SUBMIT && i.data?.custom_id === "bug") return await bugRoom(i, d, l);
  } catch (e) {
    console.error("interaction failed", e instanceof Error ? e.message : e);
    if (e instanceof DiscordError && e.status === 403) return hidden(why(l, e));
  }
  return hidden(t(l, "มีอะไรผิดพลาด ลองใหม่อีกครั้งนะ", "Something went wrong. Please try again."));
}

/**
 * Discord waits 3 seconds for an answer. When the work takes longer than [patience], it is told to wait
 * and the answer is filled in afterwards.
 */
export async function answer(i: Any, d: Deps, patience = 1700): Promise<Any> {
  if (i?.type === PING) return { type: PONG };
  const work = handle(i, d, langOf(i));
  const late = Symbol();
  let timer: ReturnType<typeof setTimeout> | undefined;
  const first = await Promise.race([work, new Promise<symbol>((r) => { timer = setTimeout(() => r(late), patience); })]);
  clearTimeout(timer);
  if (first !== late) return first;
  d.later(work.then(async ({ data: { flags: _, ...data } }) => {
    const fill = () => d.rest("PATCH", `/webhooks/${i.application_id}/${i.token}/messages/@original`, data);
    try { await fill(); } catch (e) {
      if (!(e instanceof DiscordError && e.status === 404)) throw e;
      await d.wait(1000); // the answer was quicker than our "wait" reached Discord
      await fill();
    }
  }));
  return { type: DEFERRED, data: { flags: i.type === APPLICATION_COMMAND && PUBLIC.includes(i.data?.name) ? undefined : EPHEMERAL } };
}
