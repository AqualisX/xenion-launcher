// The function itself, as Supabase runs it, with a pretend Discord and database:
//   deno run -A tools/discord/serve.test.mjs
import assert from "node:assert/strict";
const hex = (b) => [...new Uint8Array(b)].map((x) => x.toString(16).padStart(2, "0")).join("");
const k = await crypto.subtle.generateKey({ name: "Ed25519" }, true, ["sign", "verify"]);
const pub = hex(await crypto.subtle.exportKey("raw", k.publicKey));
let handler, looks = 0, slow = 0; const config = {}, later = [], auth = [];
const pause = (ms) => new Promise((r) => setTimeout(r, ms));
Deno.serve = (h) => { handler = h; };
globalThis.EdgeRuntime = { waitUntil: (p) => later.push(p) };
const answers = { "/applications/@me": { id: "4", verify_key: pub, bot: {} } };
globalThis.fetch = async (url, o = {}) => {
  const path = String(url).replace("https://discord.com/api/v10", ""), a = o.body ? JSON.parse(o.body) : {};
  if (path.startsWith("http://db/")) {
    assert.equal(o.headers.apikey, "service");
    const fn = path.split("/").pop();
    if (fn === "discord_config_get") { looks++; await pause(slow); return Response.json(config); }
    if (fn === "discord_config_set") { config[a.p_k] = a.p_v; return Response.json(true); }
    return Response.json(fn === "discord_turn");
  }
  if (path.startsWith("https://api.github.com/")) {
    await pause(slow * 2);
    return Response.json([{ tag_name: "build-120", name: "Fenix Client 3.0.0", assets: [{ name: "a.apk", browser_download_url: "https://x/a.apk" }] }]);
  }
  if (path.startsWith("https://")) return new Response(new Uint8Array([1, 2, 3]), { headers: { "Content-Type": "image/png" } });
  auth.push(o.headers.Authorization);
  return Response.json(answers[path] ?? {});
};
Deno.env.set("SUPABASE_URL", "http://db"); Deno.env.set("SUPABASE_SERVICE_ROLE_KEY", "service"); Deno.env.delete("DISCORD_BOT_TOKEN");
await import("../../supabase/functions/discord-bot/index.ts");
const get = (q) => handler(new Request("http://me/discord-bot" + q));
const post = async (o, good = true) => {
  const body = JSON.stringify(o), at = String(Math.floor(Date.now() / 1000));
  const sig = hex(await crypto.subtle.sign("Ed25519", k.privateKey, new TextEncoder().encode(at + body + (good ? "" : "x"))));
  return handler(new Request("http://me/discord-bot", { method: "POST", body, headers: { "X-Signature-Ed25519": sig, "X-Signature-Timestamp": at } }));
};
assert.equal((await get("")).status, 200);
assert.equal((await get("?connect")).status, 503, "no token yet");
assert.equal((await handler(new Request("http://me/", { method: "POST", body: "{}" }))).status, 401);
Deno.env.set("DISCORD_BOT_TOKEN", " secret-token\n");
const said = await (await get("?connect")).text();
assert.match(said, /เสร็จแล้ว/); assert.ok(!said.includes("secret-token"));
assert.ok(auth.every((x) => x === "Bot secret-token"), "trimmed");
// just woken, far from the database: Discord gives 3 seconds from when it asked, the key lookup included
slow = 1200;
const download = { type: 2, application_id: "4", token: "t", guild_id: "1579530397812007065", member: { user: { id: "1" } }, locale: "en-US", data: { name: "download" } };
const began = Date.now();
const first = await (await post(download)).json();
assert.ok(Date.now() - began < 2000, `answered after ${Date.now() - began} ms`);
assert.equal(first.type, 5, "told to wait");
await Promise.all(later); slow = 0;
assert.equal((await post({ type: 1 })).status, 200); assert.deepEqual(await (await post({ type: 1 })).json(), { type: 1 });
for (let n = 0; n < 5; n++) assert.equal((await post({ type: 1 }, false)).status, 401);
assert.ok(looks <= 2, "strangers don't make it ask the database: " + looks);
const r = await (await post({ ...download, data: { name: "versions" } })).json();
assert.match(r.data.embeds[0].description, /26\.3/);
assert.match(await (await get("?news")).text(), /^off/);
console.log("serve: ok");
