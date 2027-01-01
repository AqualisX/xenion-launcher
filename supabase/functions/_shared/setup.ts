// The bot connects itself to Discord, and posts new versions of the app. Both are started by opening a
// plain address: nothing secret goes in and doing it again changes nothing, so anyone may.

import { DiscordError } from "./discord.ts";
import { COMMANDS } from "./commands.ts";
import { GUILD, ICON, NAME } from "./brand.ts";
import { announcement } from "./release.ts";
import type { Deps } from "./bot.ts";

// See channels, send messages, embeds, files, history; call a role that can't be mentioned by everyone
// (the bot names who it calls in every message, never @everyone); give roles; private rooms.
export const PERMISSIONS = [10, 11, 14, 15, 16, 17, 28, 34, 36, 38].reduce((a, n) => a | (1n << BigInt(n)), 0n).toString();
export const inviteUrl = (app: string) =>
  `https://discord.com/oauth2/authorize?client_id=${app}&scope=bot+applications.commands&permissions=${PERMISSIONS}&guild_id=${GUILD}&disable_guild_select=true`;

/** Points Discord at [url], gives the bot its picture and its commands. Answers in words for a person. */
export async function connect(d: Deps, url: string, picture: () => Promise<string | null>): Promise<string> {
  if (!await d.db("discord_turn", { p_k: "setup_turn" })) return "เพิ่งกดไปเมื่อกี้ รอ 1 นาทีแล้วเปิดหน้านี้ใหม่";
  // deno-lint-ignore no-explicit-any
  let app: any;
  try {
    app = await d.rest("GET", "/applications/@me");
  } catch (e) {
    if (e instanceof DiscordError && e.status === 401) return "Token ไม่ถูกต้อง กด Reset Token ใน Discord แล้วใส่ DISCORD_BOT_TOKEN ใหม่";
    throw e;
  }
  await d.db("discord_config_set", { p_k: "verify_key", p_v: app.verify_key });
  const icon = app.icon && app.bot?.avatar ? null : await picture();
  // Discord calls [url] back before it says yes; that needs the key above
  await d.rest("PATCH", "/applications/@me", {
    interactions_endpoint_url: url,
    description: `${NAME}: Minecraft: Java Edition on Android.`,
    integration_types_config: { 0: { oauth2_install_params: { scopes: ["bot", "applications.commands"], permissions: PERMISSIONS } } },
    ...(icon && !app.icon ? { icon } : {}),
  });
  if (icon && !app.bot?.avatar) await d.rest("PATCH", "/users/@me", { avatar: icon }).catch(() => {});
  try {
    await d.rest("PUT", `/applications/${app.id}/guilds/${GUILD}/commands`, COMMANDS);
  } catch (e) {
    if (e instanceof DiscordError && (e.status === 403 || e.status === 404)) {
      return `ต่อกับ Discord แล้ว เหลือเชิญบอทเข้าเซิร์ฟเวอร์:\n\n${inviteUrl(app.id)}\n\nเชิญเสร็จแล้วรอ 1 นาที เปิดหน้านี้อีกครั้ง คำสั่งจะขึ้นในเซิร์ฟเวอร์`;
    }
    throw e;
  }
  return "เสร็จแล้ว บอทพร้อมใช้ พิมพ์ /setup ในเซิร์ฟเวอร์เพื่อเลือกช่อง";
}

/** The picture of the star, as Discord wants it. */
export async function star(): Promise<string | null> {
  try {
    const res = await fetch(ICON, { signal: AbortSignal.timeout(5000) });
    if (!res.ok || !res.headers.get("Content-Type")?.startsWith("image/png")) return null;
    return "data:image/png;base64," + btoa(String.fromCharCode(...new Uint8Array(await res.arrayBuffer())));
  } catch {
    return null;
  }
}

/** Posts the newest release if the news channel hasn't had it. The answer's first word is what happened. */
export async function news(d: Deps): Promise<string> {
  const c = await d.db("discord_config_get");
  if (!c.news) return "off: no news channel";
  if (!await d.db("discord_turn", { p_k: "news_turn" })) return "wait: asked less than a minute ago";
  const r = await d.latest(true);
  if (!r) return "wait: GitHub didn't answer";
  const last = Number(/\d+$/.exec(c.announced ?? "")?.[0] ?? 0);
  if (r.build <= last) return `done: ${c.announced} is the newest`;
  if (!await d.db("discord_config_set", { p_k: "announced", p_v: r.tag })) return `done: ${r.tag}`;
  try {
    await d.rest("POST", `/channels/${c.news}/messages`, announcement(r, c.role_updates ?? null));
  } catch (e) {
    await d.db("discord_config_set", { p_k: "announced", p_v: c.announced || "build-0" });
    console.error("news", e instanceof Error ? e.message : e);
    return "wait: couldn't post";
  }
  return `done: posted ${r.tag}`;
}


/** One message in the news channel to see that posting works, only when `test` was set in the database. */
export async function testPost(d: Deps): Promise<string> {
  const c = await d.db("discord_config_get");
  if (!c.test || !c.news || !await d.db("discord_config_set", { p_k: "test", p_v: "" })) return "off";
  try {
    await d.rest("POST", `/channels/${c.news}/messages`, {
      content: `🔧 ทดสอบระบบประกาศของ ${NAME} ไม่ใช่อัปเดตใหม่ ลบได้เลย\nTesting ${NAME} announcements. This is not a new update.`,
      allowed_mentions: { parse: [] },
    });
  } catch (e) {
    console.error("test", e instanceof Error ? e.message : e);
    return `failed: ${e instanceof DiscordError ? e.status : "no answer"}`;
  }
  return "done: posted the test message";
}
