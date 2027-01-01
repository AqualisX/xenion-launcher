// The bot, without Discord: node --experimental-strip-types --no-warnings --test tools/discord/bot.test.mjs
import test from "node:test";
import assert from "node:assert/strict";
import { readdirSync, readFileSync } from "node:fs";
import { webcrypto } from "node:crypto";
import { DiscordError, verifyRequest } from "../../supabase/functions/_shared/discord.ts";
import { answer, panel } from "../../supabase/functions/_shared/bot.ts";
import { COMMANDS } from "../../supabase/functions/_shared/commands.ts";
import { PARTS, QUESTIONS } from "../../supabase/functions/_shared/faq.ts";
import { announcement, newest, toRelease, whatsNew } from "../../supabase/functions/_shared/release.ts";
import { NEWS, ROOM_COVERS } from "../../supabase/functions/_shared/news.ts";
import { connect, news, PERMISSIONS } from "../../supabase/functions/_shared/setup.ts";
import { GUILD, VERSIONS } from "../../supabase/functions/_shared/brand.ts";

const gh = (build, over = {}) => ({ tag_name: `build-${build}`, name: "Fenix Client 3.0.0", html_url: "https://x/r", published_at: "2027-01-02T00:00:00Z", body: "New things\n\n### Check your download\nSHA-256: abc", assets: [{ name: "a.apk", size: 50 * 1048576, browser_download_url: "https://x/a.apk" }], ...over });

/** A pretend Discord and database; `calls` is everything the bot did. */
function world(over = {}) {
  const w = { calls: [], config: {}, later: [], fail: {}, release: toRelease(gh(120)), turns: true, ...over };
  w.deps = {
    latest: async () => w.release,
    wait: async () => {},
    later: (p) => w.later.push(p),
    db: async (fn, a = {}) => {
      w.calls.push([fn, a]);
      if (fn === "discord_config_get") return { ...w.config };
      if (fn === "discord_config_set") { const is = w.config[a.p_k] !== a.p_v; w.config[a.p_k] = a.p_v; return is; }
      if (fn === "discord_turn") return w.turns;
      throw new Error("no answer for " + fn);
    },
    rest: async (method, path, body) => {
      w.calls.push([method, path, body]);
      for (const [k, v] of Object.entries(w.fail)) if (`${method} ${path}`.startsWith(k)) throw new DiscordError(v, k);
      if (path === "/applications/@me") return { id: "444444444444444444", verify_key: "ab".repeat(32), icon: null, bot: { avatar: null } };
      if (method === "GET" && path.startsWith("/channels/")) return w.there ?? []; // as Discord: a list, empty when the bot may not read
      return {};
    },
  };
  w.did = (start) => w.calls.filter((c) => `${c[0]} ${c[1]}`.startsWith(start));
  w.idle = async () => { while (w.later.length) await w.later.shift(); };
  return w;
}
const cmd = (name, options = {}, over = {}) => ({ type: 2, guild_id: GUILD, locale: "en-US", application_id: "4", token: "tok", member: { user: { id: "555555555555123456" }, permissions: "0" }, data: { name, options: Object.entries(options).map(([name, value]) => ({ name, value })) }, ...over });
const admin = { member: { user: { id: "555555555555123456" }, permissions: String(1 << 5) } };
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

test("admins have the only commands; each room gets its buttons", () => {
  assert.deepEqual(COMMANDS.map((c) => c.name), ["setup", "announce"]);
  const ok = (c) => {
    assert.match(c.name, /^[a-z-]{1,32}$/);
    assert.ok(c.description.length >= 1 && c.description.length <= 100, c.name);
    (c.options ?? []).forEach(ok);
  };
  COMMANDS.forEach(ok);
  for (const c of COMMANDS) assert.equal(c.default_member_permissions, "32");
  assert.deepEqual(COMMANDS[0].options.map((o) => o.name), ["download", "versions", "faq", "news"]);
  const buttons = (room) => panel(room).components.flatMap((r) => r.components);
  assert.deepEqual(buttons("download").map((b) => b.url), ["https://aqualisx.github.io/xe-launcher/#download"]);
  assert.deepEqual(buttons("versions").map((b) => b.custom_id), ["versions"]);
  assert.deepEqual(buttons("faq").map((b) => b.custom_id ?? b.label), [...PARTS.map((p) => `ask:${p.id}`), "Download", "Website"]);
  for (const room of ["download", "versions", "faq"]) assert.deepEqual(panel(room).allowed_mentions, { parse: [] });
});

test("versions are the app's", () => {
  const src = readFileSync("app/src/main/kotlin/com/xenoorigin/xenion/ui/GameVersions.kt", "utf8");
  const app = [...src.matchAll(/GameVersion\("([\d.]+)", \d+, "[^"]+", "([^"]+)", "[^"]+", test = (\w+)/g)].map((m) => ({ id: m[1], name: m[2], test: m[3] === "true" })).reverse();
  assert.deepEqual(VERSIONS, app);
});

test("questions: within what Discord takes, and the app's own names", () => {
  assert.equal(new Set(QUESTIONS.map((q) => q.id)).size, QUESTIONS.length);
  assert.ok(PARTS.length <= 4, "a message has five rows, one is links");
  for (const p of PARTS) assert.ok(p.questions.length <= 25);
  for (const q of QUESTIONS) {
    assert.ok(q.ask.length <= 40 && q.hint.length <= 50 && q.answer.length > 20 && q.answer.length < 2000, q.id);
  }
  // what an answer tells you to press is there to press
  const app = [], walk = (dir) => readdirSync(dir, { withFileTypes: true }).forEach((f) => f.isDirectory() ? walk(`${dir}/${f.name}`) : f.name !== "News.kt" && app.push(readFileSync(`${dir}/${f.name}`, "utf8")));
  walk("app/src/main/kotlin/com/xenoorigin/xenion");
  const src = app.join("\n"), elsewhere = ["Microsoft", "Fenix ID", "Minecraft: Java Edition", ...VERSIONS.map((v) => v.id)];
  for (const q of QUESTIONS) for (const [, name] of q.answer.matchAll(/\*\*(.+?)\*\*/g)) assert.ok(elsewhere.includes(name) || src.includes(`"${name}"`), `${q.id}: ${name}`);
  for (const [room, file] of [["faq", "questions"], ["download", "download"], ["versions", "versions"]]) {
    assert.equal(panel(room).embeds[0].image.url, ROOM_COVERS[file]);
    assert.match(ROOM_COVERS[file], new RegExp(`/[0-9a-f]{40}/art/news/${file}\\.jpg$`));
    assert.ok(readFileSync(`art/news/${file}.jpg`).length < 8e6);
  }
});

test("an old message with the questions turns into the new one; an answer turns into the next", async () => {
  const w = world(), at = { channel_id: "700000" };
  const old = { id: "800000", flags: 0, embeds: [{ title: "Common questions", description: "Press one." }], components: [{ type: 1, components: [{ type: 2, style: 1, label: "Install", custom_id: "faq:install" }] }] };
  assert.equal((await ask(w, press("faq:install", { ...at, message: old }))).type, 4);
  await w.idle();
  const [, , body] = w.did("PATCH /channels/700000/messages/800000")[0];
  assert.deepEqual(body, panel("faq"));
  // as Discord gives it back: more fields, no empty ones
  const now = JSON.parse(JSON.stringify({ id: "800000", flags: 0, ...panel("faq") })); now.components.forEach((r, n) => { r.id = n; }); now.embeds[0].image.proxy_url = "x";
  const pick = { data: { custom_id: "ask:fix", values: ["crash"] } };
  assert.equal((await ask(w, press("", { ...at, message: now, ...pick }))).type, 4);
  await w.idle();
  assert.equal(w.did("PATCH").length, 1, "already today's");
  const next = await ask(w, press("", { ...at, message: { id: "9", flags: 64 }, ...pick }));
  assert.equal(next.type, 7); assert.match(next.data.embeds[0].title, /crashes/);
  assert.deepEqual(next.data.components.at(-1).components[0].options.filter((o) => o.default).map((o) => o.value), ["crash"]);
  await w.idle(); assert.equal(w.did("PATCH").length, 1);
});

const thai = /[\u0e00-\u0e7f]/;
const press = (custom_id, over = {}) => cmd("x", {}, { type: 3, data: { custom_id }, ...over });

test("a button answers only the one who pressed, in English", async () => {
  const w = world();
  for (const [id, values] of [["versions"], ["faq:install"], ["faq:update"], ["faq:performance"], ...PARTS.flatMap((p) => p.questions.map((q) => [`ask:${p.id}`, [q.id]]))]) {
    for (const locale of ["en-US", "th"]) {
      const r = await ask(w, press(id, { locale, data: { custom_id: id, values } }));
      assert.equal(r.type, 4); assert.equal(r.data.flags, 64, id);
      assert.ok(!thai.test(text(r)), id + " " + locale);
    }
  }
  assert.equal(w.calls.length, 0, "no database or Discord needed");
});

test("nothing works in somebody else's server; removed commands and buttons say so", async () => {
  const w = world();
  assert.match((await ask(w, cmd("announce", {}, { ...admin, guild_id: "1" }))).data.content, /only in the/);
  assert.match((await ask(w, cmd("download"))).data.content, /no longer here/);
  assert.match((await ask(w, press("bug"))).data.content, /no longer works/);
  assert.match((await ask(w, press("faq:nothing"))).data.content, /no longer works/);
  assert.equal(w.calls.length, 0);
});

test("admin commands: not for everyone", async () => {
  for (const c of ["setup", "announce"]) {
    const w = world();
    assert.match((await ask(w, cmd(c, { news: "104000" }))).data.content, /Only admins/);
    assert.equal(w.calls.length, 0);
  }
});

test("setup remembers the channel and posts nothing; announce posts the newest", async () => {
  const w = world();
  assert.match((await ask(w, cmd("announce", {}, admin))).data.content, /setup news/);
  assert.match((await ask(w, cmd("setup", {}, admin))).data.content, /download/, "nothing picked: says what can be");
  assert.match((await ask(w, cmd("setup", { news: "104000" }, admin))).data.content, /<#104000>/);
  assert.equal(w.config.news, "104000"); assert.equal(w.config.announced, "build-120");
  assert.equal(w.did("POST").length, 0, "the version that is out already isn't news");
  assert.match((await ask(w, cmd("announce", {}, admin))).data.content, /Posted/);
  assert.deepEqual(w.did("POST /channels/104000")[0][2].allowed_mentions, { parse: [] });
  w.fail["POST /channels/104000"] = 403;
  assert.match((await ask(w, cmd("announce", {}, admin))).data.content, /not allowed/);
});

test("setup puts each room's buttons in that room", async () => {
  const w = world({ fail: { "POST /channels/300000": 403 } });
  const r = await ask(w, cmd("setup", { download: "100000", versions: "200000", faq: "300000" }, admin));
  assert.equal(r.data.flags, 64);
  assert.match(r.data.content, /✅.*<#100000>/); assert.match(r.data.content, /✅.*<#200000>/); assert.match(r.data.content, /❌.*<#300000>.*permissions/);
  assert.equal(w.did("POST /channels/100000/messages").length, 1);
  assert.equal(w.did("POST /channels/200000/messages")[0][2].components[0].components[0].custom_id, "versions");
  assert.equal(w.config.news, undefined, "news only when asked");
});

test("setup again brings the message that is there up to date", async () => {
  const mine = { author: { id: "4" } }, link = (url) => [{ type: 1, components: [{ type: 2, style: 5, url }] }];
  const there = [{ id: "1", author: { id: "9" }, ...panel("download") }, { id: "2", ...mine, components: link("https://x/a.apk") }, { id: "3", ...mine, ...panel("faq") }, { id: "5", ...mine, components: link(panel("download").components[0].components[0].url) }];
  const w = world({ there });
  assert.match((await ask(w, cmd("setup", { download: "100000", versions: "200000" }, admin))).data.content, /✅.*\n✅/);
  assert.deepEqual(w.did("PATCH").map((c) => c[1]), ["/channels/100000/messages/5"]); assert.deepEqual(w.did("PATCH")[0][2], panel("download"));
  assert.deepEqual(w.did("POST").map((c) => c[1]), ["/channels/200000/messages"], "none there yet");
  const blind = world({ fail: { "GET /channels": 403 } });
  assert.match((await ask(blind, cmd("setup", { download: "100000" }, admin))).data.content, /✅/); assert.equal(blind.did("POST").length, 1);
  const press1 = world(); await ask(press1, press("versions", { channel_id: "700000", message: { id: "6", flags: 0, embeds: [{ title: "Minecraft versions" }], components: [] } })); await press1.idle();
  assert.deepEqual(press1.did("PATCH /channels/700000/messages/6")[0][2], panel("versions"));
});

test("everything the bot writes is English, whatever the user's Discord speaks", async () => {
  const said = [COMMANDS, ["download", "versions", "faq"].map(panel), announcement(toRelease(gh(5)))];
  const w = world({ fail: { "POST /channels/300000": 403 } });
  const th = { ...admin, locale: "th" };
  for (const i of [cmd("announce", {}, th), cmd("setup", {}, th), cmd("setup", { download: "100000", faq: "300000", news: "104000" }, th),
    cmd("announce", {}, th), cmd("announce", {}, { locale: "th" }), cmd("daily", {}, th), cmd("announce", {}, { ...th, guild_id: "1" }), press("bug", th)]) said.push(await ask(w, i));
  assert.ok(!thai.test(text(said)), text(said).match(/.{0,40}[\u0e00-\u0e7f].{0,40}/)?.[0]);
});

test("releases: only ours with an app file, without the checksum part", () => {
  assert.equal(newest([gh(3), gh(12), gh(130, { draft: true }), gh(131, { assets: [] }), { tag_name: "v9" }]).build, 12);
  assert.equal(newest(null), null);
  assert.equal(whatsNew(gh(1).body), "New things");
  assert.match(announcement(toRelease(gh(5))).embeds[0].description, /New things/);
  assert.equal(announcement(toRelease(gh(5))).embeds[0].image, undefined);
  for (const [tag, n] of Object.entries(NEWS)) {
    const m = announcement(toRelease(gh(Number(tag.slice(6))))), e = m.embeds[0];
    assert.equal(e.image.url, n.cover); assert.equal(e.thumbnail, undefined, "nothing beside the text");
    assert.ok(!/New things/.test(e.description) && e.description.length <= 4096 && !thai.test(e.description));
    for (const [head, lines] of n.parts) assert.ok(e.description.includes(`**${head}**\n- ${lines[0]}`));
    const [, commit, file] = /^https:\/\/raw\.githubusercontent\.com\/AqualisX\/xenion-launcher\/([0-9a-f]{40})\/(art\/news\/[\w.-]+)$/.exec(n.cover);
    assert.ok(commit && readFileSync(file).length < 8e6, "the cover is in the repository");
  }
});

test("news: once per release, tried again when Discord says no", async () => {
  const w = world({ config: { news: "104", announced: "build-119" } });
  assert.match(await news(w.deps), /^done: posted build-120/); assert.match(await news(w.deps), /^done: build-120/);
  assert.equal(w.did("POST /channels/104").length, 1);
  const bad = world({ config: { news: "104", announced: "build-119" }, fail: { "POST /channels/104": 500 } });
  assert.match(await news(bad.deps), /^wait/); assert.equal(bad.config.announced, "build-119");
  assert.match(await news(world().deps), /^off/);
  assert.match(await news(world({ config: { news: "1", announced: "build-130" } }).deps), /^done/, "an older one is never news");
  assert.match(await news(world({ config: { news: "1" }, turns: false }).deps), /^wait/);
});

test("connecting: the key, the endpoint and only these commands", async () => {
  const w = world();
  assert.match(await connect(w.deps, "https://me/bot", async () => null), /\/setup/);
  assert.equal(w.config.verify_key, "ab".repeat(32));
  assert.equal(w.did("PATCH /applications/@me")[0][2].interactions_endpoint_url, "https://me/bot");
  assert.equal(w.did("PUT /applications/444444444444444444/guilds/")[0][2], COMMANDS);
  assert.equal(PERMISSIONS, "19456");
  const out = world({ fail: { "PUT /applications": 403 } });
  assert.match(await connect(out.deps, "https://me/bot", async () => null), /oauth2\/authorize/);
  assert.match(await connect(world({ turns: false }).deps, "x", async () => null), /1 นาที/);
  assert.match(await connect(world({ fail: { "GET /applications/@me": 401 } }).deps, "x", async () => null), /Token/);
});

test("a slow answer comes after one moment", async () => {
  const w = world({ config: { news: "104000" } });
  const slow = { ...w.deps, latest: () => new Promise((r) => setTimeout(() => r(w.release), 60)) };
  const r = await answer(cmd("announce", {}, admin), slow, 10);
  assert.deepEqual(r, { type: 5, data: { flags: 64 } });
  await w.idle();
  assert.equal(w.did("PATCH /webhooks/4/tok/messages/@original").length, 1);
  assert.equal((await answer(cmd("announce", {}, admin), { ...w.deps, db: async () => { throw new Error("down"); } })).data.flags, 64, "an error is an answer too")
});
