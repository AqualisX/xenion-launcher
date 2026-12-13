// What the Aqualis bot answers. Pure logic: everything that talks to the network comes in `deps`,
// so tests can run it without Discord or Supabase.

import { APPLICATION_COMMAND, CHANNEL_MESSAGE, EPHEMERAL, MESSAGE_COMPONENT, MODAL, MODAL_SUBMIT, PING, PONG } from "./discord.ts";
import { FAQ_TOPICS, type FaqTopic, GROUP_CHOICES } from "./commands.ts";
import { MODS } from "./mods.ts";

import { AQUA } from "./release.ts";
export { AQUA };
const MANAGE_GUILD = 1n << 5n;
const NAME_RE = /^[A-Za-z0-9_]{1,16}$/;

import type { Release } from "./release.ts";
export { announcement, type Release, toRelease } from "./release.ts";

export type Deps = {
  appId: string;
  bugChannelId: string | null;
  latestRelease(): Promise<Release | null>;
  lookup(name: string): Promise<{ name: string; cape: string | null } | null>;
  stats(): Promise<{ day: number; week: number } | null>;
  /** Discord REST as the bot. */
  rest(method: string, path: string, body?: unknown, reason?: string): Promise<unknown>;
};

// deno-lint-ignore no-explicit-any
type Any = any;

export type Lang = "th" | "en";
export const langOf = (i: Any): Lang => (String(i?.locale ?? "").startsWith("th") ? "th" : "en");

const NO_PINGS = { parse: [] as string[] };

function reply(content: string, opts: { ephemeral?: boolean; embeds?: unknown[]; components?: unknown[] } = {}) {
  return {
    type: CHANNEL_MESSAGE,
    data: {
      content,
      embeds: opts.embeds,
      components: opts.components,
      flags: opts.ephemeral ? EPHEMERAL : undefined,
      allowed_mentions: NO_PINGS,
    },
  };
}

const t = (l: Lang, th: string, en: string) => (l === "th" ? th : en);


export function faqText(topic: FaqTopic, l: Lang): { title: string; body: string } {
  const F: Record<FaqTopic, [string, string, string, string]> = {
    install: [
      "วิธีติดตั้ง",
      "1. ใช้คำสั่ง `/download` แล้วกดดาวน์โหลดไฟล์ APK\n2. เปิดไฟล์ ถ้ามือถือถาม ให้อนุญาตการติดตั้งจากแหล่งนี้\n3. เปิด Aqualis แล้วล็อกอินด้วยบัญชี Microsoft ที่มี Minecraft Java\n\nต้องใช้ Android 12 ขึ้นไป",
      "How to install",
      "1. Use `/download` and download the APK.\n2. Open it. If your phone asks, allow installs from that app.\n3. Open Aqualis and sign in with the Microsoft account that owns Minecraft Java.\n\nNeeds Android 12 or newer.",
    ],
    update: [
      "การอัปเดต",
      "เมื่อมีเวอร์ชันใหม่ ตอนเปิดแอปจะมีการ์ดบอกว่ามีอะไรใหม่ พร้อมปุ่ม **Update now** แอปจะตรวจไฟล์กับ Release ทางการก่อนติดตั้ง\nกด Later เพื่อเก็บไว้ทีหลังได้ และในหน้า Settings จะมีจุดบอกว่ามีอัปเดตรออยู่",
      "Updates",
      "When a new version is out, a card shows up when you open the app with what's new and an **Update now** button. The download is checked against the official release before it installs.\nLater hides it, and Settings shows a dot while an update waits.",
    ],
    performance: [
      "เล่นลื่นขึ้น / FPS มากขึ้น",
      "• Aqualis เลือกหน่วยความจำ ขนาดภาพ และระยะมองให้เหมาะกับมือถือเอง ดูได้ที่ Settings > Graphics และกด **Tune again** เพื่อให้ปรับใหม่ได้\n• ลองเปลี่ยน Renderer (Auto, MobileGlues, Zink) ถ้าเกมกระตุก\n• ในเกม เปิด Client mods หมวด **Performance** มีม็อดช่วยเรื่อง FPS",
      "Smoother game / more FPS",
      "• Aqualis picks memory, picture size and view distance for your phone. See Settings > Graphics, and press **Tune again** to pick again.\n• Try another Renderer (Auto, MobileGlues, Zink) if the game stutters.\n• In game, Client mods > **Performance** has mods that help FPS.",
    ],
    mods: [
      "ม็อดในเกม",
      `Aqualis มีม็อดในตัว ${MODS.length} ตัว เปิดได้จากเมนู Client mods ในเกม แตะม็อดเพื่อดูคลิปตัวอย่างและตั้งค่า\nดูรายชื่อทั้งหมดด้วย \`/mods\``,
      "Client mods",
      `Aqualis has ${MODS.length} built-in mods. Open Client mods in game and tap a mod to watch a short clip and change its settings.\nSee the full list with \`/mods\`.`,
    ],
    playerlist: [
      "รายชื่อผู้เล่น Aqualis",
      "ถ้าเปิดไว้ ผู้เล่น Aqualis คนอื่นจะเห็นเครื่องหมาย Aqualis หน้าชื่อและเสื้อคลุมของคุณ ระบบปิดไว้จนกว่าคุณจะเปิดเอง\nเก็บแค่ชื่อในเกม, Minecraft UUID, เสื้อคลุมที่เลือก และเวลาที่เห็นล่าสุด รูปเสื้อคลุมที่อัปโหลดเองไม่ออกจากมือถือ\nเช็กชื่อด้วย `/player`",
      "Aqualis player list",
      "If you turn it on, other Aqualis players see the Aqualis mark before your name and your preset cape. It stays off until you turn it on.\nIt stores only your player name, Minecraft UUID, chosen cape and when you were last seen. A cape picture you upload never leaves your phone.\nCheck a name with `/player`.",
    ],
  };
  const f = F[topic];
  return l === "th" ? { title: f[0], body: f[1] } : { title: f[2], body: f[3] };
}

export function rulesMessage(roleId: string) {
  return {
    embeds: [{
      color: AQUA,
      title: "กฎของเซิร์ฟเวอร์ • Server rules",
      description:
        "1. สุภาพกับทุกคน ไม่ด่า ไม่เหยียด\n2. ห้ามสแปมหรือโฆษณา\n3. ห้ามแชร์โปรแกรมโกงหรือไฟล์ที่ไม่ปลอดภัย\n4. อย่าโพสต์ข้อมูลส่วนตัวของใครก็ตาม\n5. ทำตามกฎของ Discord\n\n" +
        "1. Be kind to everyone. No insults or hate.\n2. No spam or ads.\n3. Don't share cheats or unsafe files.\n4. Don't post anyone's personal info.\n5. Follow Discord's Terms.\n\n" +
        "กดปุ่มด้านล่างเพื่อยอมรับกฎและเข้าใช้เซิร์ฟ\nPress the button below to accept the rules and join in.",
    }],
    components: [{
      type: 1,
      components: [{ type: 2, style: 3, label: "ยอมรับกฎ • Accept rules", custom_id: `rules:${roleId}` }],
    }],
    allowed_mentions: NO_PINGS,
  };
}

export function bugModal(l: Lang) {
  const row = (custom_id: string, style: number, label: string, required: boolean, max: number, placeholder: string) => ({
    type: 1,
    components: [{ type: 4, custom_id, style, label, required, max_length: max, placeholder }],
  });
  return {
    type: MODAL,
    data: {
      custom_id: "bug",
      title: t(l, "แจ้งบั๊ก Aqualis", "Report an Aqualis bug"),
      components: [
        row("what", 2, t(l, "เกิดอะไรขึ้น?", "What went wrong?"), true, 1000, t(l, "เช่น เกมเด้งตอนเปิด Shulker Box Preview", "e.g. the game closes when I open Shulker Box Preview")),
        row("steps", 2, t(l, "ทำยังไงถึงเจอ? (ถ้ารู้)", "How can we see it? (if you know)"), false, 1000, t(l, "1. เปิดเกม 2. ...", "1. Start the game 2. ...")),
        row("device", 1, t(l, "รุ่นมือถือ และเวอร์ชัน Aqualis", "Phone model and Aqualis version"), false, 100, "Galaxy A54, 2.14.0"),
      ],
    },
  };
}

function option(i: Any, name: string): Any {
  return (i?.data?.options ?? []).find((o: Any) => o.name === name)?.value;
}

function hasManageGuild(i: Any): boolean {
  try {
    return (BigInt(i?.member?.permissions ?? "0") & MANAGE_GUILD) !== 0n;
  } catch {
    return false;
  }
}

async function command(i: Any, d: Deps, l: Lang): Promise<unknown> {
  switch (i.data?.name) {
    case "download": {
      const r = await d.latestRelease();
      if (!r) {
        return reply(t(l, "ตอนนี้ดึงข้อมูลเวอร์ชันล่าสุดไม่ได้ ลองดูที่หน้า Releases แทนนะครับ", "I couldn't get the latest version right now. Try the Releases page."), {
          components: [{ type: 1, components: [{ type: 2, style: 5, label: "Releases", url: "https://github.com/XenoORIGIN/xe-launcher/releases" }] }],
        });
      }
      const buttons: unknown[] = [];
      if (r.apk) buttons.push({ type: 2, style: 5, label: t(l, "ดาวน์โหลด APK", "Download APK"), url: r.apk });
      buttons.push({ type: 2, style: 5, label: t(l, "ดูรายละเอียด", "Release page"), url: r.url });
      return reply("", {
        embeds: [{
          color: AQUA,
          title: `Aqualis Client ${r.version}`,
          description: t(l, "เวอร์ชันล่าสุด สำหรับ Android 12 ขึ้นไป", "Latest version, for Android 12 or newer."),
          timestamp: r.date || undefined,
        }],
        components: [{ type: 1, components: buttons }],
      });
    }
    case "mods": {
      const group = option(i, "group") as string | undefined;
      if (group) {
        const list = MODS.filter((m) => m.group === group);
        const label = GROUP_CHOICES.find((g) => g.value === group)?.name ?? group;
        let desc = list.map((m) => `**${m.title}** — ${m.help.split(/(?<=\.)\s/)[0]}`).join("\n");
        if (desc.length > 4000) desc = desc.slice(0, 3990) + "…";
        return reply("", { embeds: [{ color: AQUA, title: `${label} (${list.length})`, description: desc }] });
      }
      const fields = GROUP_CHOICES.map((g) => {
        const list = MODS.filter((m) => m.group === g.value);
        return { name: `${g.name} (${list.length})`, value: list.map((m) => m.title).join(", ").slice(0, 1024) };
      });
      return reply("", {
        embeds: [{
          color: AQUA,
          title: t(l, `ม็อดใน Aqualis Client (${MODS.length})`, `Aqualis Client mods (${MODS.length})`),
          description: t(l, "ใช้ `/mods group:` เพื่อดูคำอธิบายของแต่ละหมวด", "Use `/mods group:` to see what each one does."),
          fields,
        }],
      });
    }
    case "faq": {
      const topic = option(i, "topic") as FaqTopic;
      if (!FAQ_TOPICS.includes(topic)) return reply(t(l, "ไม่รู้จักหัวข้อนี้", "Unknown topic."), { ephemeral: true });
      const f = faqText(topic, l);
      return reply("", { embeds: [{ color: AQUA, title: f.title, description: f.body }] });
    }
    case "player": {
      const name = String(option(i, "name") ?? "").trim();
      if (!NAME_RE.test(name)) {
        return reply(t(l, "ชื่อ Minecraft ใช้ได้แค่ A-Z, 0-9 และ _ ยาวไม่เกิน 16 ตัว", "Minecraft names use only A-Z, 0-9 and _, up to 16 characters."), { ephemeral: true });
      }
      const p = await d.lookup(name);
      if (!p) {
        return reply(t(
          l,
          `**${name}** ไม่อยู่ในรายชื่อผู้เล่น Aqualis\nจะเห็นเฉพาะคนที่เปิดรายชื่อผู้เล่นไว้เอง และเข้าเกมใน 30 วันที่ผ่านมา`,
          `**${name}** is not on the Aqualis player list.\nIt only shows players who turned the list on and played in the last 30 days.`,
        ));
      }
      // Every preset cape is the Aqualis cape now (older ids show the same one in game).
      const cape = p.cape ? "Aqualis" : null;
      return reply("", {
        embeds: [{
          color: AQUA,
          title: p.name,
          description: t(l, "✅ ใช้ Aqualis Client", "✅ Uses Aqualis Client") +
            (cape ? t(l, `\nเสื้อคลุม: **${cape}**`, `\nCape: **${cape}**`) : ""),
          thumbnail: { url: `https://mc-heads.net/avatar/${encodeURIComponent(p.name)}/64` },
        }],
      });
    }
    case "online": {
      const s = await d.stats();
      if (!s) return reply(t(l, "ตอนนี้ดึงข้อมูลไม่ได้ ลองใหม่อีกครั้งนะครับ", "I couldn't get the numbers right now. Try again soon."), { ephemeral: true });
      return reply("", {
        embeds: [{
          color: AQUA,
          title: t(l, "ผู้เล่น Aqualis", "Aqualis players"),
          description: t(
            l,
            `เข้าเกมใน 24 ชั่วโมงที่ผ่านมา: **${s.day}** คน\nเข้าเกมใน 7 วันที่ผ่านมา: **${s.week}** คน\n\nนับเฉพาะคนที่เปิดรายชื่อผู้เล่น Aqualis ไว้`,
            `Played in the last 24 hours: **${s.day}**\nPlayed in the last 7 days: **${s.week}**\n\nCounts only players who turned on the Aqualis player list.`,
          ),
        }],
      });
    }
    case "bug":
      if (!d.bugChannelId) return reply(t(l, "ยังไม่ได้ตั้งช่องรับแจ้งบั๊ก บอกแอดมินได้เลยครับ", "Bug reports aren't set up yet. Please tell an admin."), { ephemeral: true });
      return bugModal(l);
    case "setup-rules": {
      if (!i.guild_id || !hasManageGuild(i)) return reply(t(l, "ใช้ได้เฉพาะแอดมินในเซิร์ฟเวอร์", "Only server admins can use this."), { ephemeral: true });
      const roleId = String(option(i, "role") ?? "");
      const role = i.data?.resolved?.roles?.[roleId];
      if (!role || roleId === i.guild_id || role.managed) {
        return reply(t(l, "เลือกยศธรรมดา (ไม่ใช่ @everyone หรือยศของบอท)", "Pick a normal role (not @everyone or a bot's role)."), { ephemeral: true });
      }
      if ((BigInt(role.permissions ?? "0") & ((1n << 3n) | MANAGE_GUILD | (1n << 28n))) !== 0n) {
        return reply(t(l, "ยศนี้มีสิทธิ์แอดมินหรือจัดการ ไม่ควรแจกให้ทุกคน เลือกยศอื่นนะครับ", "That role has admin or manage permissions. Pick a role that is safe to give everyone."), { ephemeral: true });
      }
      const channelId = String(option(i, "channel") ?? i.channel_id);
      try {
        await d.rest("POST", `/channels/${channelId}/messages`, rulesMessage(roleId));
      } catch {
        return reply(t(l, "โพสต์ไม่ได้ ให้สิทธิ์บอทส่งข้อความในช่องนั้นก่อนนะครับ", "I couldn't post there. Let the bot send messages in that channel."), { ephemeral: true });
      }
      return reply(t(l, `โพสต์กฎแล้วที่ <#${channelId}> ✅\nอย่าลืม: ยศของบอทต้องอยู่สูงกว่ายศ <@&${roleId}> และบอทต้องมีสิทธิ์ Manage Roles`, `Posted the rules in <#${channelId}> ✅\nRemember: the bot's role must be above <@&${roleId}>, and the bot needs Manage Roles.`), { ephemeral: true });
    }
  }
  return reply(t(l, "ไม่รู้จักคำสั่งนี้", "Unknown command."), { ephemeral: true });
}

async function component(i: Any, d: Deps, l: Lang): Promise<unknown> {
  const id = String(i.data?.custom_id ?? "");
  const m = /^rules:(\d{5,25})$/.exec(id);
  if (!m) return reply(t(l, "ปุ่มนี้ใช้ไม่ได้แล้ว", "This button no longer works."), { ephemeral: true });
  const roleId = m[1];
  // Only buttons on our own rules message count, and the role must be the one on that button.
  const fromUs = i.message?.author?.id === d.appId;
  const onMessage = (i.message?.components ?? []).some((row: Any) => (row.components ?? []).some((c: Any) => c.custom_id === id));
  const userId = i.member?.user?.id;
  if (!i.guild_id || !userId || !fromUs || !onMessage) return reply(t(l, "ปุ่มนี้ใช้ไม่ได้", "This button doesn't work here."), { ephemeral: true });
  if ((i.member?.roles ?? []).includes(roleId)) return reply(t(l, "คุณยอมรับกฎไปแล้ว ✅", "You already accepted the rules ✅"), { ephemeral: true });
  try {
    await d.rest("PUT", `/guilds/${i.guild_id}/members/${userId}/roles/${roleId}`, undefined, "Accepted the rules");
  } catch {
    return reply(t(l, "ให้ยศไม่ได้ ช่วยบอกแอดมินว่าบอทต้องมีสิทธิ์ Manage Roles และยศบอทต้องอยู่สูงกว่า", "I couldn't give the role. Please tell an admin the bot needs Manage Roles and a higher role."), { ephemeral: true });
  }
  return reply(t(l, "ยินดีต้อนรับสู่ Aqualis! ได้รับยศแล้ว ✅", "Welcome to Aqualis! You got the role ✅"), { ephemeral: true });
}

async function modal(i: Any, d: Deps, l: Lang): Promise<unknown> {
  if (i.data?.custom_id !== "bug" || !d.bugChannelId) return reply(t(l, "ส่งไม่ได้", "Couldn't send that."), { ephemeral: true });
  const v: Record<string, string> = {};
  for (const row of i.data?.components ?? []) for (const c of row.components ?? []) v[c.custom_id] = String(c.value ?? "").slice(0, 1000);
  if (!v.what?.trim()) return reply(t(l, "บอกหน่อยว่าเกิดอะไรขึ้น", "Please say what went wrong."), { ephemeral: true });
  const user = i.member?.user ?? i.user;
  const fields = [{ name: "What went wrong", value: v.what }];
  if (v.steps?.trim()) fields.push({ name: "Steps", value: v.steps });
  if (v.device?.trim()) fields.push({ name: "Phone / version", value: v.device.slice(0, 100) });
  try {
    await d.rest("POST", `/channels/${d.bugChannelId}/messages`, {
      content: user?.id ? `<@${user.id}>` : "",
      embeds: [{ color: 0xff6b6b, title: "🐞 Bug report", fields, footer: { text: `${user?.username ?? "unknown"} • ${l}` } }],
      allowed_mentions: NO_PINGS,
    });
  } catch {
    return reply(t(l, "ส่งไม่สำเร็จ ลองใหม่อีกครั้งนะครับ", "Couldn't send it. Please try again."), { ephemeral: true });
  }
  return reply(t(l, "ส่งแล้ว ขอบคุณที่แจ้งครับ 🙏", "Sent. Thanks for the report 🙏"), { ephemeral: true });
}

export async function handleInteraction(i: Any, d: Deps): Promise<unknown> {
  if (i?.type === PING) return { type: PONG };
  const l = langOf(i);
  try {
    if (i?.type === APPLICATION_COMMAND) return await command(i, d, l);
    if (i?.type === MESSAGE_COMPONENT) return await component(i, d, l);
    if (i?.type === MODAL_SUBMIT) return await modal(i, d, l);
  } catch (e) {
    console.error("interaction failed", e instanceof Error ? e.message : e);
    return reply(t(l, "มีอะไรผิดพลาด ลองใหม่อีกครั้งนะครับ", "Something went wrong. Please try again."), { ephemeral: true });
  }
  return reply("?", { ephemeral: true });
}
