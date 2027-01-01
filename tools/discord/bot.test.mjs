// The bot, without Discord: node --experimental-strip-types --no-warnings --test tools/discord/bot.test.mjs
import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { webcrypto } from "node:crypto";
import { DiscordError, verifyRequest } from "../../supabase/functions/_shared/discord.ts";
import { answer, faqText, ROLES, rolesMessage } from "../../supabase/functions/_shared/bot.ts";
import { COMMANDS, FAQ_TOPICS, GROUP_CHOICES } from "../../supabase/functions/_shared/commands.ts";
import { announcement, newest, toRelease, whatsNew } from "../../supabase/functions/_shared/release.ts";
import { connect, news, PERMISSIONS, testPost } from "../../supabase/functions/_shared/setup.ts";
import { GUILD, VERSIONS } from "../../supabase/functions/_shared/brand.ts";
import { MODS } from "../../supabase/functions/_shared/mods.ts";

const ME = "555555555555123456", ROOM = "777777777777777777";
const gh = (build, over = {}) => ({ tag_name: `build-${build}`, name: "Fenix Client 3.0.0", html_url: "https://x/r", published_at: "2027-01-02T00:00:00Z", body: "New things\n\n### Check your download\nSHA-256: abc", assets: [{ name: "a.apk", size: 50 * 1048576, browser_download_url: "https://x/a.apk" }], ...over });

/** A pretend Discord and database; `calls` is everything the bot did. */
function world(over = {}) {
  const w = { calls: [], config: {}, later: [], roles: [{ id: GUILD, permissions: "0" }], threads: [], fail: {}, answers: {}, release: toRelease(gh(120)), turns: true, ...over };
  let n = 0;
  w.deps = {
    latest: async () => w.release,
    wait: async () => {},
    later: (p) => w.later.push(p),
    db: async (fn, a = {}) => {
      w.calls.push([fn, a]);
      if (fn === "discord_config_get") return { ...w.config };
      if (fn === "discord_config_set") { const is = w.config[a.p_k] !== a.p_v; w.config[a.p_k] = a.p_v; return is; }
      if (fn === "discord_turn") return w.turns;
      if (fn in w.answers) return w.answers[fn];
      throw new Error("no answer for " + fn);
    },
    rest: async (method, path, body) => {
      w.calls.push([method, path, body]);
      for (const [k, v] of Object.entries(w.fail)) if (`${method} ${path}`.startsWith(k)) throw new DiscordError(v, k);
      if (path.endsWith("/roles") && method === "GET") return w.roles;
      if (path.endsWith("/roles") && method === "POST") { const r = { id: String(900000 + n++), ...body }; w.roles.push(r); return r; }
      if (path.endsWith("/threads/active")) return { threads: w.threads };
      if (path.endsWith("/threads")) return { id: ROOM };
      if (path === `/guilds/${GUILD}`) return { owner_id: "888888888888888888" };
      if (path === "/applications/@me") return { id: "444444444444444444", verify_key: "ab".repeat(32), icon: null, bot: { avatar: null } };
      return {};
    },
  };
  w.did = (start) => w.calls.filter((c) => `${c[0]} ${c[1]}`.startsWith(start));
  w.idle = async () => { while (w.later.length) await w.later.shift(); };
  return w;
}
const base = (over = {}) => ({ guild_id: GUILD, channel_id: "333333333333333333", locale: "en-US", application_id: "4", token: "tok", member: { user: { id: ME, username: "steve" }, roles: [], permissions: "0" }, ...over });
const cmd = (name, options = {}, over = {}) => base({ type: 2, data: { name, options: Object.entries(options).map(([name, value]) => ({ name, value })) }, ...over });
const press = (custom_id, over = {}) => base({ type: 3, data: { custom_id }, ...over });
const report = (v, over = {}) => base({ type: 5, data: { custom_id: "bug", components: Object.entries(v).map(([custom_id, value]) => ({ components: [{ custom_id, value }] })) }, ...over });
const admin = { member: { user: { id: ME, username: "boss" }, roles: [], permissions: String(1 << 5) } };
const text = (r) => JSON.stringify(r);
const ask = async (w, i) => await answer(i, w.deps);

test("only what Discord signed is believed", async () => {
  const k = await webcrypto.subtle.generateKey({ name: "Ed25519" }, true, ["sign", "verify"]);
  const hex = (b) => Buffer.from(b).toString("hex"), pub = hex(await webcrypto.subtle.exportKey("raw", k.publicKey));
  const at = "1700000000", sig = hex(await webcrypto.subtle.sign("Ed25519", k.privateKey, new TextEncoder().encode(at + "{}")));
  assert.equal(await verifyRequest(pub, sig, at, "{}", 1700000000), true);
  assert.equal(await verifyRequest(pub, sig, at, "{ }", 1700000000), false);
  assert.equal(await verifyRequest(pub, sig, at, "{}", 1700009999), false, "old");
  assert.equal(await verifyRequest("", sig, at, "{}", 1700000000), false, "no key yet");
  assert.equal(await verifyRequest(pub, null, at, "{}", 1700000000), false);
  assert.deepEqual(await answer({ type: 1 }, world().deps), { type: 1 });
});

test("the commands fit Discord's limits, in both languages", () => {
  const ok = (c) => {
    assert.match(c.name, /^[a-z-]{1,32}$/);
    for (const s of [c.description, c.description_localizations.th]) assert.ok(s.length >= 1 && s.length <= 100, c.name + ": " + s);
    (c.options ?? []).forEach(ok);
    let optional = false;
    for (const o of c.options ?? []) { assert.ok(!(optional && o.required), "required ones first"); optional ||= !o.required; }
  };
  COMMANDS.forEach(ok);
  assert.equal(new Set(COMMANDS.map((c) => c.name)).size, COMMANDS.length);
  for (const t of FAQ_TOPICS) for (const l of ["th", "en"]) assert.ok(faqText(t, l).body.length > 20);
  assert.equal(rolesMessage().components.flatMap((r) => r.components).length, ROLES.length, "a button for every role");
  for (const c of COMMANDS.filter((c) => ["setup", "announce", "event"].includes(c.name))) assert.equal(c.default_member_permissions, "32");
});

test("versions and mods are the app's", () => {
  const src = readFileSync("app/src/main/kotlin/com/xenoorigin/xenion/ui/GameVersions.kt", "utf8");
  const app = [...src.matchAll(/GameVersion\("([\d.]+)", \d+, "[^"]+", "([^"]+)", "[^"]+", test = (\w+)/g)].map((m) => ({ id: m[1], name: m[2], test: m[3] === "true" })).reverse();
  assert.deepEqual(VERSIONS, app);
  const tools = readFileSync("app/src/main/kotlin/com/xenoorigin/xenion/engine/ClientTools.kt", "utf8");
  for (const m of MODS) assert.ok(tools.includes(`"${m.key}"`), m.key + ": run tools/discord/gen-mods.mjs");
  assert.equal(GROUP_CHOICES.reduce((n, g) => n + MODS.filter((m) => m.group === g.value).length, 0), MODS.length);
});

test("info for everyone, no pings, Thai for Thai people", async () => {
  const w = world({ answers: { fenix_online: 3, aqualis_stats: [{ day: 5, week: 9 }], lookup: [{ name: "Steve_1" }] } });
  for (const [c, o] of [["download", {}], ["versions", {}], ["mods", {}], ["mods", { group: "PVP" }], ["faq", { topic: "coins" }], ["player", { name: "Steve_1" }], ["online", {}]]) {
    for (const locale of ["en-US", "th"]) {
      const r = await ask(w, cmd(c, o, { locale }));
      assert.equal(r.type, 4); assert.equal(r.data.flags, undefined, c); assert.deepEqual(r.data.allowed_mentions, { parse: [] });
      if (!o.group) assert.equal(/[\u0e00-\u0e7f]/.test(text(r)), locale === "th", c + " " + locale); // the mods' own help is in English
      for (const e of r.data.embeds) { assert.ok(e.description.length <= 4096); for (const f of e.fields ?? []) assert.ok(f.value.length >= 1 && f.value.length <= 1024); }
    }
  }
  assert.match(text(await ask(w, cmd("online"))), /3 people have/);
  assert.ok(!/3\.0 is coming soon/.test(text(await ask(w, cmd("download")))));
  w.release = toRelease(gh(94)); assert.match(text(await ask(w, cmd("download"))), /coming soon/);
  w.release = null; assert.match(text(await ask(w, cmd("download"))), /releases/);
  w.answers.lookup = []; assert.match(text(await ask(w, cmd("player", { name: "Alex" }))), /Not on the player list/);
  assert.equal((await ask(w, cmd("player", { name: "@everyone" }))).data.flags, 64);
});

test("nothing works in somebody else's server or in private messages", async () => {
  for (const over of [{ guild_id: "1" }, { guild_id: undefined, member: undefined, user: { id: ME } }]) {
    const w = world();
    for (const i of [cmd("event", { coins: 500, people: 500 }, { ...admin, ...over }), press("rules", over), report({ what: "x" }, over)]) {
      assert.match((await ask(w, i)).data.content, /only in the/);
    }
    assert.equal(w.calls.length, 0);
  }
});

test("admin commands: not for everyone", async () => {
  for (const c of ["setup", "announce", "event"]) {
    const w = world();
    assert.match((await ask(w, cmd(c, { coins: 5, people: 5 }))).data.content, /Only admins/);
    assert.equal(w.calls.length, 0);
  }
});

test("setup: makes the roles, posts the buttons, remembers the channels", async () => {
  const w = world();
  const r = await ask(w, cmd("setup", { rules: "101", roles: "102", bugs: "103", news: "104" }, admin));
  assert.equal(r.data.flags, 64); assert.ok(!r.data.content.includes("❌"), r.data.content);
  assert.match(r.data.content, /Pick `team:`/);
  for (const c of ["101", "102", "103"]) assert.equal(w.did(`POST /channels/${c}/messages`).length, 1);
  assert.equal(w.did("POST /channels/104").length, 0, "the version that is out already isn't news");
  assert.equal(w.config.bugs, "103"); assert.equal(w.config.news, "104"); assert.equal(w.config.announced, "build-120");
  const made = w.did(`POST /guilds/${GUILD}/roles`);
  assert.equal(made.length, 1 + ROLES.length);
  for (const m of made) { assert.equal(m[2].permissions, "0"); assert.ok(m[2].name.length <= 100); }
  for (const k of Object.keys(w.config)) assert.match(k, /^[a-z0-9_]{1,24}$/);
  await ask(w, cmd("setup", { roles: "102" }, admin));
  assert.equal(w.did(`POST /guilds/${GUILD}/roles`).length, made.length, "not made twice");
  w.roles = w.roles.filter((x) => x.id !== w.config.role_updates);
  await ask(w, cmd("setup", { roles: "102" }, admin));
  assert.equal(w.did(`POST /guilds/${GUILD}/roles`).length, made.length + 1, "a deleted one comes back");
  assert.match(text(await ask(w, cmd("setup", {}, admin))), /<#103>/);
});

test("setup: a role with power is never handed out; a closed channel is explained", async () => {
  const w = world({ roles: [{ id: GUILD, permissions: "0" }, { id: "7", permissions: "8" }, { id: "8", permissions: "0", managed: true }, { id: "9", permissions: String(1 << 13) }, { id: "10", permissions: "1024" }] });
  for (const member of ["7", "8", "9", GUILD, "404"]) await ask(w, cmd("setup", { member, rules: "101" }, admin));
  assert.equal(w.config.member, undefined); assert.equal(w.did("POST").length, 0);
  await ask(w, cmd("setup", { team: GUILD }, admin)); assert.equal(w.config.team, undefined);
  await ask(w, cmd("setup", { member: "10", team: "7" }, admin));
  assert.deepEqual([w.config.member, w.config.team], ["10", "7"]);
  w.fail["POST /channels/103"] = 403;
  const r = await ask(w, cmd("setup", { bugs: "103" }, admin));
  assert.match(r.data.content, /❌.*not allowed/); assert.equal(w.config.bugs, undefined);
});

test("roles: rules once, the others on and off", async () => {
  const w = world({ config: { member: "10", role_updates: "11" } });
  assert.match((await ask(w, press("rules"))).data.content, /Welcome/);
  assert.equal(w.did(`PUT /guilds/${GUILD}/members/${ME}/roles/10`).length, 1);
  const has = { member: { user: { id: ME }, roles: ["10", "11"], permissions: "0" } };
  assert.match((await ask(w, press("rules", has))).data.content, /already/);
  assert.match((await ask(w, press("role_updates"))).data.content, /You got/);
  assert.match((await ask(w, press("role_updates", has))).data.content, /Removed/);
  assert.equal(w.did(`DELETE /guilds/${GUILD}/members/${ME}/roles/11`).length, 1);
  assert.match((await ask(w, press("role_26_3"))).data.content, /setup/, "not set up");
  w.fail["PUT"] = 403;
  assert.match((await ask(w, press("rules"))).data.content, /above/);
});

test("bug: a private room with the reporter and the team, and nobody else is called", async () => {
  const w = world({ config: { bugs: "103", team: "20" } });
  assert.equal((await ask(w, cmd("bug"))).type, 9);
  const m = await ask(w, press("bug")); assert.equal(m.type, 9);
  for (const r of m.data.components) assert.ok(r.components[0].label.length <= 45 && r.components[0].placeholder.length <= 100);
  const r = await ask(w, report({ what: "@everyone <@1> crash\nagain", steps: "", version: "26.3", device: "A54" }));
  assert.match(r.data.content, new RegExp(`<#${ROOM}>`)); assert.equal(r.data.flags, 64);
  const made = w.did("POST /channels/103/threads")[0][2];
  assert.equal(made.type, 12); assert.equal(made.invitable, false); assert.ok(made.name.length <= 100 && !/[@<>]/.test(made.name), made.name);
  assert.equal(w.did(`PUT /channels/${ROOM}/thread-members/${ME}`).length, 1);
  const first = w.did(`POST /channels/${ROOM}/messages`)[0][2];
  assert.deepEqual(first.allowed_mentions, { users: [ME], roles: ["20"] });
  assert.ok(!first.content.includes("@everyone"));
  // only two open at once
  w.threads = [1, 2].map((n) => ({ id: "60" + n, parent_id: "103", type: 12, name: `x #${ME.slice(-6)}` }));
  assert.match((await ask(w, report({ what: "more" }))).data.content, /still have open rooms/);
  assert.equal(w.did("POST /channels/103/threads").length, 1);
});

test("bug: no team role calls the owner; a room that can't be used is removed; not set up says so", async () => {
  const w = world({ config: { bugs: "103" } });
  await ask(w, report({ what: "x" })); await w.idle();
  assert.equal(w.did(`PUT /channels/${ROOM}/thread-members/888888888888888888`).length, 1);
  const bad = world({ config: { bugs: "103" }, fail: { [`POST /channels/${ROOM}/messages`]: 403 } });
  assert.match((await ask(bad, report({ what: "x" }))).data.content, /not allowed/); await bad.idle();
  assert.equal(bad.did(`DELETE /channels/${ROOM}`).length, 1);
  const shut = world({ config: { bugs: "103" }, fail: { "POST /channels/103/threads": 403 } });
  assert.match((await ask(shut, report({ what: "x" }))).data.content, /private threads/);
  assert.match((await ask(world(), report({ what: "x" }))).data.content, /aren't set up/);
  assert.match((await ask(w, report({ what: "  " }))).data.content, /what went wrong/);
});

test("bug: closed by the reporter or the team, not by others", async () => {
  const room = { channel_id: ROOM }, as = (id, roles = [], permissions = "0") => ({ ...room, member: { user: { id }, roles, permissions } });
  for (const who of [as(ME), as("1", ["20"]), as("1", [], String(1n << 34n)), as("1", [], "8")]) {
    const w = world({ config: { team: "20" } });
    assert.match((await ask(w, press(`close:${ME}`, who))).data.content, /Closed/); await w.idle();
    assert.deepEqual(w.did("PATCH")[0].slice(1), [`/channels/${ROOM}`, { archived: true, locked: true }]);
  }
  const w = world({ config: { team: "20" } });
  assert.equal((await ask(w, press(`close:${ME}`, as("1", ["5"])))).data.flags, 64); await w.idle();
  assert.equal(w.did("PATCH").length, 0);
});

test("linking, coins and gifts: for you alone to see, always with your own Discord id", async () => {
  const w = world();
  const hid = async (i, want) => { const r = await ask(w, i); assert.equal(r.data.flags, 64); assert.match(text(r), want); return r; };
  await hid(cmd("link"), /Link Discord/); assert.equal(w.calls.length, 0);
  w.answers.discord_link = { result: "ok", bonus: 100, name: "Me_1" };
  await hid(cmd("link", { code: "abcd2345" }), /100.*gift/);
  assert.deepEqual(w.did("discord_link")[0][1], { p_discord: ME, p_code: "abcd2345" });
  for (const result of ["bad_code", "slow_down", "new_discord", "already", "taken", "no_wallet"]) { w.answers.discord_link = { result }; await hid(cmd("link", { code: "abcd2345" }), /\w/); }
  w.answers.discord_daily = { result: "ok", coins: 30, streak: 2, next: 60, balance: 330 }; await hid(cmd("daily"), /\+30/); await hid(press("daily"), /330/);
  w.answers.discord_daily = { result: "today", next: 60 }; await hid(cmd("daily"), /already/);
  w.answers.discord_daily = { result: "not_linked" }; await hid(cmd("daily"), /isn't linked/);
  w.answers.discord_me = null; await hid(cmd("profile"), /isn't linked/);
  w.answers.discord_me = { name: null, balance: 5, unlimited: true, items: [], badges: 2, streak: 0, today: false };
  const p = await hid(cmd("profile"), /∞/); assert.ok(p.data.embeds[0].fields.every((f) => f.value.length));
  w.answers.discord_unlink = true; await hid(cmd("unlink"), /Unlinked/);
  const id = "0a0a0a0a-0000-4000-8000-000000000001";
  for (const [result, want] of [["ok", /50/], ["had", /already/], ["gone", /gone/], ["over", /ended/], ["not_linked", /isn't linked/]]) { w.answers.discord_gift_take = { result, coins: 50, balance: 60 }; await hid(press("gift:" + id), want); }
  assert.deepEqual(w.did("discord_gift_take")[0][1], { p_discord: ME, p_id: id });
  w.answers.discord_gift_new = { id, until: 1800000000 }; await hid(cmd("event", { coins: 50, people: 10 }, admin), /Posted/);
  assert.deepEqual(w.did("discord_gift_new")[0][1], { p_coins: 50, p_people: 10, p_hours: 24 });
  assert.match(text(w.did("POST /channels/333333333333333333/messages")[0]), new RegExp("gift:" + id));
  w.answers.discord_gift_new = null; await hid(cmd("event", { coins: 50, people: 10 }, admin), /At most/);
});

test("slow work: Discord is told to wait, then gets the answer", async () => {
  const w = world({ answers: { discord_unlink: true } });
  const slow = { ...w.deps, db: async (...a) => { await new Promise((r) => setTimeout(r, 60)); return w.deps.db(...a); } };
  const r = await answer(cmd("unlink"), slow, 10);
  assert.deepEqual(r, { type: 5, data: { flags: 64 } });
  await w.idle();
  const [, path, body] = w.did("PATCH")[0];
  assert.equal(path, "/webhooks/4/tok/messages/@original"); assert.match(body.content, /Unlinked/); assert.ok(!("flags" in body));
  assert.equal((await answer(cmd("unlink"), { ...w.deps, db: async () => { throw new Error("down"); } })).data.flags, 64, "an error is an answer too");
});

test("releases: the highest build with an APK; drafts and other tags don't count", () => {
  assert.equal(newest([gh(119), gh(121, { draft: true }), gh(122, { assets: [] }), gh(120), gh(9), { tag_name: "v3", assets: [] }]).build, 120);
  assert.equal(newest({ message: "rate limit" }), null);
  assert.equal(whatsNew(gh(1).body), "New things");
  const a = announcement(toRelease(gh(120, { body: "x".repeat(9000) })), "11");
  assert.ok(a.embeds[0].description.length <= 4096); assert.deepEqual(a.allowed_mentions, { roles: ["11"] });
  assert.deepEqual(announcement(toRelease(gh(120)), null).allowed_mentions, { parse: [] });
});

test("a new release is posted once; a failed post is tried again", async () => {
  const w = world({ config: { news: "104", announced: "build-119", role_updates: "11" } });
  assert.match(await news(w.deps), /^done: posted build-120/); assert.match(await news(w.deps), /^done: build-120/);
  assert.equal(w.did("POST /channels/104/messages").length, 1);
  const bad = world({ config: { news: "104", announced: "build-119" }, fail: { "POST /channels/104": 500 } });
  assert.match(await news(bad.deps), /^wait/); assert.equal(bad.config.announced, "build-119");
  assert.match(await news(world().deps), /^off/);
  assert.match(await news(world({ config: { news: "1", announced: "build-130" } }).deps), /^done/, "an older one is never news");
  assert.match(await news(world({ config: { news: "1" }, turns: false }).deps), /^wait/);
  await ask(w, cmd("announce", {}, admin)); assert.equal(w.did("POST /channels/104/messages").length, 2);
});

test("connecting: key first, then the address, then the commands; no server yet gives the invite", async () => {
  const w = world();
  assert.match(await connect(w.deps, "https://me", async () => "data:image/png;base64,AA"), /เสร็จแล้ว/);
  assert.equal(w.config.verify_key, "ab".repeat(32));
  const order = w.calls.map((c) => `${c[0]} ${typeof c[1] === "string" ? c[1] : c[1].p_k}`);
  assert.ok(order.indexOf("discord_config_set verify_key") < order.indexOf("PATCH /applications/@me"));
  assert.equal(w.did("PATCH /applications/@me")[0][2].interactions_endpoint_url, "https://me");
  assert.equal(w.did("PUT /applications/")[0][2].length, COMMANDS.length);
  const out = world({ fail: { "PUT /applications/": 403 } });
  const said = await connect(out.deps, "https://me", async () => null);
  assert.ok(said.includes(`permissions=${PERMISSIONS}`) && said.includes(GUILD));
  assert.match(await connect(world({ fail: { "GET /applications/@me": 401 } }).deps, "u", async () => null), /Token/);
  assert.match(await connect(world({ turns: false }).deps, "u", async () => null), /1 นาที/);
  assert.equal(BigInt(PERMISSIONS) & 8n, 0n, "never administrator");
});

test("a test message goes to the news channel once, only when asked for in the database", async () => {
  const off = world({ config: { news: "104" } });
  assert.match(await testPost(off.deps), /^off/); assert.equal(off.did("POST").length, 0, "the address alone does nothing");
  const w = world({ config: { news: "104", test: "1" } });
  assert.match(await testPost(w.deps), /^done: posted/); assert.match(await testPost(w.deps), /^off/);
  assert.equal(w.did("POST /channels/104").length, 1);
  assert.deepEqual(w.did("POST /channels/104")[0][2].allowed_mentions, { parse: [] }, "nobody is called");
  const no = world({ config: { news: "104", test: "1" }, fail: { "POST /channels/104": 403 } });
  assert.match(await testPost(no.deps), /^failed: 403/);
});
