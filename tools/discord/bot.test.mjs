// Run: node --experimental-strip-types --test tools/discord/
import test from "node:test";
import assert from "node:assert/strict";
import { verifyRequest, sameSecret } from "../../supabase/functions/_shared/discord.ts";
import { handleInteraction, toRelease, announcement, rulesMessage } from "../../supabase/functions/_shared/bot.ts";
import { COMMANDS } from "../../supabase/functions/_shared/commands.ts";
import { MODS } from "../../supabase/functions/_shared/mods.ts";

const hex = (b) => Buffer.from(b).toString("hex");
const APP = "111111111111111111";

function deps(over = {}) {
  const calls = [];
  return {
    calls,
    appId: APP,
    bugChannelId: "222222222222222222",
    latestRelease: async () => ({ tag: "aqualis-build-82", version: "2.14.0 (build 82)", url: "https://github.com/x/r", apk: "https://github.com/x/a.apk", date: "2026-12-12T00:00:00Z" }),
    lookup: async (n) => (n.toLowerCase() === "steve" ? { name: "Steve", cape: "mark" } : null),
    stats: async () => ({ day: 3, week: 10 }),
    rest: async (...a) => { calls.push(a); return null; },
    ...over,
  };
}
const cmd = (name, options = [], extra = {}) => ({ type: 2, locale: "en-US", data: { name, options, ...extra.data }, ...extra });

test("signature: good passes, tampered, old or malformed fails", async () => {
  const kp = await crypto.subtle.generateKey({ name: "Ed25519" }, true, ["sign", "verify"]);
  const pub = hex(await crypto.subtle.exportKey("raw", kp.publicKey));
  const now = 1_800_000_000, ts = String(now), body = '{"type":1}';
  const sig = hex(await crypto.subtle.sign("Ed25519", kp.privateKey, new TextEncoder().encode(ts + body)));
  assert.equal(await verifyRequest(pub, sig, ts, body, now), true);
  assert.equal(await verifyRequest(pub, sig, ts, body + " ", now), false);
  assert.equal(await verifyRequest(pub, sig, ts, body, now + 1000), false);
  assert.equal(await verifyRequest(pub, "zz", ts, body, now), false);
  assert.equal(await verifyRequest(pub, null, ts, body, now), false);
  assert.equal(await verifyRequest("", sig, ts, body, now), false);
});

test("ping gets pong", async () => {
  assert.deepEqual(await handleInteraction({ type: 1 }, deps()), { type: 1 });
});

test("commands are valid for Discord", () => {
  for (const c of COMMANDS) {
    assert.match(c.name, /^[-_a-z0-9]{1,32}$/);
    assert.ok(c.description.length >= 1 && c.description.length <= 100);
    assert.ok(c.description_localizations.th.length <= 100);
    for (const o of c.options ?? []) for (const ch of o.choices ?? []) assert.ok(ch.name.length <= 100);
  }
});

test("mods list matches the app (59) and fits embeds", async () => {
  assert.equal(MODS.length, 59);
  const r = await handleInteraction(cmd("mods"), deps());
  const e = r.data.embeds[0];
  assert.equal(e.fields.length, 6);
  for (const f of e.fields) assert.ok(f.value.length <= 1024);
  const pvp = await handleInteraction(cmd("mods", [{ name: "group", value: "PVP" }]), deps());
  assert.match(pvp.data.embeds[0].title, /PvP \(8\)/);
  assert.ok(pvp.data.embeds[0].description.includes("Combo counter"));
});

test("thai locale answers in thai", async () => {
  const r = await handleInteraction({ ...cmd("faq", [{ name: "topic", value: "install" }]), locale: "th" }, deps());
  assert.equal(r.data.embeds[0].title, "วิธีติดตั้ง");
  const e = await handleInteraction(cmd("faq", [{ name: "topic", value: "install" }]), deps());
  assert.equal(e.data.embeds[0].title, "How to install");
});

test("player lookup: found, not found, bad name", async () => {
  const f = await handleInteraction(cmd("player", [{ name: "name", value: "steve" }]), deps());
  assert.match(f.data.embeds[0].description, /Uses Aqualis/);
  const n = await handleInteraction(cmd("player", [{ name: "name", value: "Alex" }]), deps());
  assert.match(n.data.content, /not on the Aqualis player list/);
  const b = await handleInteraction(cmd("player", [{ name: "name", value: "@everyone" }]), deps());
  assert.equal(b.data.flags, 64);
});

test("no message can ping everyone", async () => {
  for (const r of [await handleInteraction(cmd("online"), deps()), await handleInteraction(cmd("download"), deps())]) {
    assert.deepEqual(r.data.allowed_mentions, { parse: [] });
  }
});

test("bug: modal, then submit posts to the bug channel without pings", async () => {
  const m = await handleInteraction(cmd("bug"), deps());
  assert.equal(m.type, 9);
  for (const row of m.data.components) assert.ok(row.components[0].label.length <= 45);
  const d = deps();
  const s = await handleInteraction({ type: 5, locale: "en-US", member: { user: { id: "5", username: "u" } },
    data: { custom_id: "bug", components: [{ components: [{ custom_id: "what", value: "@everyone crash" }] }] } }, d);
  assert.equal(s.data.flags, 64);
  assert.equal(d.calls[0][1], "/channels/222222222222222222/messages");
  assert.deepEqual(d.calls[0][2].allowed_mentions, { parse: [] });
  const none = await handleInteraction(cmd("bug"), deps({ bugChannelId: null }));
  assert.equal(none.data.flags, 64);
});

test("setup-rules: admins only, safe roles only", async () => {
  const base = { guild_id: "9", channel_id: "33333", member: { permissions: String(1 << 5) } };
  const role = (perms) => ({ data: { name: "setup-rules", options: [{ name: "role", value: "44444" }], resolved: { roles: { "44444": { id: "44444", managed: false, permissions: perms } } } } });
  const d = deps();
  const ok = await handleInteraction({ type: 2, ...base, ...role("0") }, d);
  assert.match(ok.data.content, /Posted the rules/);
  assert.equal(d.calls[0][1], "/channels/33333/messages");
  const notAdmin = await handleInteraction({ type: 2, ...base, member: { permissions: "0" }, ...role("0") }, deps());
  assert.match(notAdmin.data.content, /Only server admins/);
  const adminRole = await handleInteraction({ type: 2, ...base, ...role("8") }, deps());
  assert.match(adminRole.data.content, /admin or manage/);
});

test("rules button gives the role only from our own message", async () => {
  const msg = { author: { id: APP }, components: rulesMessage("44444").components };
  const click = (over = {}) => ({ type: 3, guild_id: "9", member: { user: { id: "5" }, roles: [] }, data: { custom_id: "rules:44444" }, message: msg, ...over });
  const d = deps();
  const r = await handleInteraction(click(), d);
  assert.match(r.data.content, /Welcome/);
  assert.equal(d.calls[0][1], "/guilds/9/members/5/roles/44444");
  const d2 = deps();
  await handleInteraction(click({ message: { ...msg, author: { id: "999" } } }), d2);
  assert.equal(d2.calls.length, 0);
  const d3 = deps();
  await handleInteraction(click({ data: { custom_id: "rules:55555" } }), d3);
  assert.equal(d3.calls.length, 0);
  const d4 = deps();
  const again = await handleInteraction(click({ member: { user: { id: "5" }, roles: ["44444"] } }), d4);
  assert.match(again.data.content, /already/);
  assert.equal(d4.calls.length, 0);
});

test("releases: only aqualis tags, version from apk name", () => {
  const r = toRelease({ tag_name: "aqualis-build-68", html_url: "u", published_at: "d", assets: [{ name: "aqualis-2.4.0-build-68.1.apk", browser_download_url: "a" }] });
  assert.equal(r.version, "2.4.0 (build 68)");
  assert.equal(r.apk, "a");
  assert.equal(toRelease({ tag_name: "v3.0.0", assets: [] }), null);
  assert.equal(toRelease({ tag_name: "aqualis-build-90", draft: true }), null);
  const a = announcement(r, "x".repeat(5000), null);
  assert.ok(a.embeds[0].description.length <= 4096);
  assert.deepEqual(a.allowed_mentions, { parse: [] });
  assert.deepEqual(announcement(r, "", "77777").allowed_mentions, { roles: ["77777"] });
});

test("shared secret compare", () => {
  assert.equal(sameSecret("Bearer abc", "Bearer abc"), true);
  assert.equal(sameSecret("Bearer abd", "Bearer abc"), false);
  assert.equal(sameSecret("", ""), false);
});
