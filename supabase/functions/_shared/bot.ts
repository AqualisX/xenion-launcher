// What the bot answers. Everything that talks to the network comes in `deps`, so the tests run it
// without Discord or the database.

import { APPLICATION_COMMAND, CHANNEL_MESSAGE, DEFERRED, DiscordError, EPHEMERAL, PING, PONG } from "./discord.ts";
import { FAQ_TOPICS, type FaqTopic } from "./commands.ts";
import { BLUE, GUILD, ICON, LAST_OLD_BUILD, NAME, RELEASES_PAGE, SHORT, SITE, VERSIONS } from "./brand.ts";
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
const ADMIN = 1n << 3n, MANAGE_GUILD = 1n << 5n;

const open = (label: string, url: string) => ({ type: 2, style: 5, label, url });
const row = (...components: unknown[]) => ({ type: 1, components });

function reply(content: string, o: { hidden?: boolean; embeds?: unknown[]; components?: unknown[] } = {}) {
  return {
    type: CHANNEL_MESSAGE,
    data: { content, embeds: o.embeds, components: o.components, flags: o.hidden ? EPHEMERAL : undefined, allowed_mentions: NO_PINGS },
  };
}
const hidden = (content: string) => reply(content, { hidden: true });
const card = (title: string, description: string, more: Any = {}, o: { components?: unknown[] } = {}) =>
  reply("", { ...o, embeds: [{ color: BLUE, title, description, ...more }] });

const option = (i: Any, name: string): Any => (i?.data?.options ?? []).find((o: Any) => o.name === name)?.value;
const isAdmin = (i: Any): boolean => {
  try { return (BigInt(i?.member?.permissions ?? "0") & (ADMIN | MANAGE_GUILD)) !== 0n; } catch { return false; }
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
      "เมื่อมีเวอร์ชันใหม่ แอปจะบอกตอนเปิดพร้อมปุ่มอัปเดต และตรวจไฟล์กับหน้า Release ทางการก่อนติดตั้งทุกครั้ง",
      "Updates",
      "When a new version is out, the app tells you when you open it and shows an update button. The file is checked against the official release before it installs.",
    ],
    performance: [
      "เล่นลื่นขึ้น / FPS มากขึ้น",
      `• ${SHORT} ตั้งหน่วยความจำ ขนาดภาพ และระยะมองให้เหมาะกับมือถือเอง กด **Tune again** ใน Settings เพื่อให้ตั้งใหม่ได้\n• ลด **Resolution** ใน Settings > Graphics ภาพจะหยาบลงนิดแต่ลื่นขึ้นและเครื่องเย็นลง\n• ภาพดำหรือภาพเพี้ยน ลองเปลี่ยน **Renderer**\n• ในเกม เปิดม็อดหมวด **Performance**`,
      "Smoother game / more FPS",
      `• ${SHORT} picks memory, picture size and view distance for your phone. Press **Tune again** in Settings to pick again.\n• Lower **Resolution** in Settings > Graphics: a little less sharp, but faster and cooler.\n• Black or broken picture? Try another **Renderer**.\n• In game, turn on the mods under **Performance**.`,
    ],
  };
  const f = F[topic];
  return l === "th" ? { title: f[0], body: f[1] } : { title: f[2], body: f[3] };
}

// ---------------------------------------------------------------- commands

/** These answers everybody in the channel sees; the rest only you do. */
const PUBLIC = ["download", "versions", "faq"];

async function command(i: Any, d: Deps, l: Lang): Promise<Any> {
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
    case "faq": {
      const topic = option(i, "topic") as FaqTopic;
      if (!FAQ_TOPICS.includes(topic)) return hidden(t(l, "ไม่รู้จักหัวข้อนี้", "I don't know that topic."));
      const f = faqText(topic, l);
      return card(f.title, f.body);
    }
  }
  if (!["setup", "announce"].includes(i.data?.name)) return hidden(t(l, "คำสั่งนี้ใช้ไม่ได้แล้ว", "That command is no longer here."));
  if (!isAdmin(i)) return hidden(t(l, "คำสั่งนี้ใช้ได้เฉพาะแอดมิน", "Only admins can use this."));
  const c = await d.db("discord_config_get");
  const keep = (k: string, v: string) => d.db("discord_config_set", { p_k: k, p_v: v });
  if (i.data.name === "setup") {
    const news = String(option(i, "news") ?? "");
    if (!/^\d{5,25}$/.test(news)) return hidden(t(l, "เลือกช่องใน `news:` ก่อนนะ", "Pick a channel in `news:`."));
    const r = await d.latest(true);
    if (r && !c.announced) await keep("announced", r.tag); // what is out already isn't news
    await keep("news", news);
    return hidden(t(l, `ตั้งช่องประกาศเป็น <#${news}> แล้ว`, `New versions will be announced in <#${news}>.`));
  }
  if (!c.news) return hidden(t(l, "ยังไม่ได้เลือกช่องประกาศ ใช้ `/setup news:` ก่อน", "No news channel yet. Use `/setup news:` first."));
  const r = await d.latest(true);
  if (!r) return hidden(t(l, "ดึงข้อมูลจาก GitHub ไม่ได้ ลองใหม่อีกครั้ง", "GitHub didn't answer. Try again."));
  await d.rest("POST", `/channels/${c.news}/messages`, announcement(r));
  await keep("announced", r.tag);
  return hidden(t(l, `ประกาศ ${r.name} แล้วที่ <#${c.news}>`, `Posted ${r.name} in <#${c.news}>.`));
}

// ---------------------------------------------------------------- in and out

const noAccess = (l: Lang) => t(l, "บอทไม่มีสิทธิ์ในช่องนั้น เพิ่มบอทในสิทธิ์ของช่องก่อนนะ", "I'm not allowed to post there. Add me to that channel's permissions.");

async function handle(i: Any, d: Deps, l: Lang): Promise<Any> {
  try {
    if (i?.guild_id !== GUILD || !i.member?.user?.id) return hidden(t(l, `ใช้ได้เฉพาะในเซิร์ฟเวอร์ของ ${NAME}`, `This works only in the ${NAME} server.`));
    if (i.type === APPLICATION_COMMAND) return await command(i, d, l);
    return hidden(t(l, "ปุ่มนี้ใช้ไม่ได้แล้ว", "This button no longer works."));
  } catch (e) {
    console.error("interaction failed", e instanceof Error ? e.message : e);
    if (e instanceof DiscordError && e.status === 403) return hidden(noAccess(l));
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
