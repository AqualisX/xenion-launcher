// The Discord bot. Discord calls this address for every command and button; there is no machine to keep on.
//   POST            what Discord sends; anything without Discord's signature gets 401
//   GET ?connect    connects the bot to Discord (see _shared/setup.ts)
//   GET ?news       posts the newest release if it is new (release.yml opens it after a release)
//   GET ?test       one test message in the news channel, only after `test` was set in discord_config
// Secret: DISCORD_BOT_TOKEN, set in Supabase. How to start: supabase/DISCORD-BOT.md

import { json, rest, verifyRequest } from "../_shared/discord.ts";
import { answer, type Deps } from "../_shared/bot.ts";
import { connect, news, star, testPost } from "../_shared/setup.ts";
import { db, latestRelease } from "../_shared/data.ts";
import { NAME } from "../_shared/brand.ts";

// deno-lint-ignore no-explicit-any
declare const EdgeRuntime: any;

const token = () => (Deno.env.get("DISCORD_BOT_TOKEN") ?? "").trim();
const deps: Deps = {
  latest: latestRelease,
  db,
  rest: (method, path, body, reason) => rest(path.startsWith("/webhooks/") ? "" : token(), method, path, body, reason),
  later: (work) => EdgeRuntime.waitUntil(work.catch((e) => console.error("later", e instanceof Error ? e.message : e))),
  wait: (ms) => new Promise((r) => setTimeout(r, ms)),
};

let key = "", keyAt = 0; // Discord's public key for this bot, kept by connect()
const say = (text: string, status = 200) => new Response(text, { status, headers: { "Content-Type": "text/plain; charset=utf-8" } });

// Discord gives up after 3 seconds. Past this, counted from when its call came in, it is told to wait.
const PATIENCE = 1500;

Deno.serve(async (req) => {
  const came = Date.now();
  if (req.method === "GET") {
    const q = new URL(req.url).searchParams;
    if (!q.has("connect") && !q.has("news") && !q.has("test")) return say(`${NAME} bot`);
    if (!token()) return say("ยังไม่ได้ใส่ DISCORD_BOT_TOKEN ใน Supabase (Edge Functions > Secrets)", 503);
    keyAt = 0; // connecting may bring a new key
    try {
      return say(q.has("test") ? await testPost(deps) : q.has("news") ? await news(deps) : await connect(deps, `${Deno.env.get("SUPABASE_URL")}/functions/v1/discord-bot`, star));
    } catch (e) {
      console.error("get", e instanceof Error ? e.message : e);
      return say("ไม่สำเร็จ รอ 1 นาทีแล้วลองใหม่ (wait: failed)", 502);
    }
  }
  if (req.method !== "POST") return say("no", 405);
  const sig = req.headers.get("X-Signature-Ed25519"), at = req.headers.get("X-Signature-Timestamp");
  if (!sig || !at || Number(req.headers.get("Content-Length") ?? 0) > 200_000) return say("invalid request signature", 401);
  const body = await req.text();
  let ok = await verifyRequest(key, sig, at, body);
  if (!ok && Date.now() - keyAt > 20_000) { // none yet, or the bot was made anew: look again, but not for every stranger
    keyAt = Date.now();
    // deno-lint-ignore no-explicit-any
    try { key = ((await db("discord_config_get")) as any)?.verify_key ?? key; } catch (e) { console.error("key", e instanceof Error ? e.message : e); }
    ok = await verifyRequest(key, sig, at, body);
  }
  if (!ok) return say("invalid request signature", 401);
  return json(await answer(JSON.parse(body), deps, Math.max(0, PATIENCE - (Date.now() - came))));
});
