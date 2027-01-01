// What the bot answers. Everything that talks to the network comes in `deps`, so the tests run it
// without Discord or the database.

import { APPLICATION_COMMAND, CHANNEL_MESSAGE, DEFERRED, DiscordError, EPHEMERAL, MESSAGE_COMPONENT, PING, PONG, UPDATE_MESSAGE } from "./discord.ts";
import { type Part, partOf, PARTS, type Question, QUESTIONS, TITLE } from "./faq.ts";
import { BLUE, GUILD, NAME, SHORT, SITE, VERSIONS } from "./brand.ts";
import { ROOM_COVERS } from "./news.ts";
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

const NO_PINGS = { parse: [] as string[] };
const DOWNLOAD = SITE + "#download";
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
const card = (title: string, description: string, more: Any = {}, o: { hidden?: boolean; components?: unknown[] } = {}) =>
  reply("", { ...o, embeds: [{ color: BLUE, title, description, ...more }] });

const option = (i: Any, name: string): Any => (i?.data?.options ?? []).find((o: Any) => o.name === name)?.value;
const isAdmin = (i: Any): boolean => {
  try { return (BigInt(i?.member?.permissions ?? "0") & (ADMIN | MANAGE_GUILD)) !== 0n; } catch { return false; }
};

// ---------------------------------------------------------------- the buttons in each room

export const ROOMS = ["download", "versions", "faq"] as const;
export type Room = typeof ROOMS[number];

const button = (label: string, custom_id: string) => ({ type: 2, style: 1, label, custom_id });

/** One part of the questions as a menu; [now] is the one being read. */
const menu = (p: Part, now?: Question) =>
  row({
    type: 3, custom_id: `ask:${p.id}`, placeholder: `${p.emoji} ${p.name}`,
    options: p.questions.map((q) => ({ label: q.ask, value: q.id, description: q.hint, emoji: { name: q.emoji }, default: q === now || undefined })),
  });

/** The message that stays in a room. */
export function panel(room: Room) {
  if (room === "faq") {
    return {
      embeds: [{
        color: BLUE, title: TITLE, image: { url: ROOM_COVERS.questions },
        description: `${QUESTIONS.length} answers. Pick your question below, only you see the answer.\n\nNot in the list? Write it in this channel.`,
      }],
      components: [...PARTS.map((p) => menu(p)), row(open("Download", DOWNLOAD), open("Website", SITE))],
      allowed_mentions: NO_PINGS,
    };
  }
  const rooms: Record<Exclude<Room, "faq">, [string, string, unknown[]]> = {
    download: [`Download ${NAME}`, "Free, from our website. Already have it? Install the new one over it.", [open("Download", DOWNLOAD)]],
    versions: ["Minecraft versions", `See which versions ${SHORT} can play.`, [button("Versions", "versions")]],
  };
  const [title, description, buttons] = rooms[room];
  return { embeds: [{ color: BLUE, title, description, image: { url: ROOM_COVERS[room] } }], components: [row(...buttons)], allowed_mentions: NO_PINGS };
}

/** What a message shows, without what Discord adds to it. */
const looks = (m: Any) => JSON.stringify([
  m?.embeds?.[0]?.title, m?.embeds?.[0]?.description, m?.embeds?.[0]?.image?.url,
  (m?.components ?? []).flatMap((r: Any) => r.components ?? []).map((c: Any) => [c.custom_id ?? c.url, c.label ?? c.placeholder, (c.options ?? []).map((o: Any) => [o.value, o.label, o.description])]),
]);

/** An older message of a room becomes today's when somebody uses it, so nobody has to put it up again. */
function renew(room: Room, i: Any, d: Deps) {
  const m = i.message;
  if (!m?.id || !i.channel_id || (m.flags ?? 0) & EPHEMERAL || looks(m) === looks(panel(room))) return;
  d.later(d.rest("PATCH", `/channels/${i.channel_id}/messages/${m.id}`, panel(room)));
}

/** Which room's message this is, by what can be pressed on it. */
const roomOf = (m: Any): Room | undefined => {
  const ids = (m?.components ?? []).flatMap((r: Any) => r.components ?? []).map((c: Any) => String(c.custom_id ?? c.url ?? ""));
  if (ids.some((x: string) => /^(ask|faq):/.test(x))) return "faq";
  return ids.includes("versions") ? "versions" : ids.length === 1 && ids[0] === DOWNLOAD ? "download" : undefined;
};

/** Puts a room's message up, or brings the one that is there up to date when the bot may read the channel. */
async function place(room: Room, channel: string, me: string, d: Deps) {
  const path = `/channels/${channel}/messages`;
  let old: Any;
  try { old = (await d.rest("GET", `${path}?limit=50`) ?? []).find((m: Any) => m.author?.id === me && roomOf(m) === room); } catch (e) {
    if (!(e instanceof DiscordError)) throw e; // not allowed to read: a new one, then
  }
  if (old) await d.rest("PATCH", `${path}/${old.id}`, panel(room)); else await d.rest("POST", path, panel(room));
}

function pressed(i: Any, d: Deps): Any {
  const id = String(i.data?.custom_id ?? "");
  if (id === "versions") {
    renew("versions", i, d);
    return card(`What ${SHORT} can play`,
      VERSIONS.map((v) => `**${v.id}** ${v.name}${v.test ? " (testing)" : " (stable)"}`).join("\n") + "\n\nEach one keeps its own worlds, mods and options.",
      {}, { hidden: true });
  }
  const q = QUESTIONS.find((x) => id.startsWith("ask:") ? x.id === i.data.values?.[0] : id === `faq:${x.id}`); // faq: the buttons of before
  if (q) {
    const r = card(`${q.emoji} ${q.ask}`, q.answer, {}, { hidden: true, components: [...(q.link ? [row(open(...q.link))] : []), menu(partOf(q), q)] });
    // asked from an answer: that answer turns into this one
    if ((i.message?.flags ?? 0) & EPHEMERAL) return { ...r, type: UPDATE_MESSAGE };
    renew("faq", i, d);
    return r;
  }
  return hidden("This button no longer works.");
}

// ---------------------------------------------------------------- admin commands

async function setup(i: Any, d: Deps): Promise<Any> {
  const picked = (name: string) => {
    const id = String(option(i, name) ?? "");
    return /^\d{5,25}$/.test(id) ? id : null;
  };
  const lines: string[] = [];
  const names: Record<Room | "news", string> = { download: "Download", versions: "Versions", faq: "Questions", news: "News" };
  const step = async (name: Room | "news", id: string, work: () => Promise<unknown>) => {
    try { await work(); lines.push(`✅ ${names[name]}: <#${id}>`); } catch (e) {
      console.error("setup", e instanceof Error ? e.message : e);
      const why = e instanceof DiscordError && (e.status === 403 || e.status === 404) ? NO_ACCESS : "It didn't work, try again.";
      lines.push(`❌ ${names[name]}: <#${id}> ${why}`);
    }
  };
  for (const room of ROOMS) {
    const id = picked(room);
    if (id) await step(room, id, () => place(room, id, String(i.application_id ?? ""), d));
  }
  const news = picked("news");
  if (news) {
    await step("news", news, async () => {
      const c = await d.db("discord_config_get"), r = await d.latest(true);
      // what is out already isn't news
      if (r && !c.announced) await d.db("discord_config_set", { p_k: "announced", p_v: r.tag });
      await d.db("discord_config_set", { p_k: "news", p_v: news });
    });
  }
  return hidden(lines.join("\n") || "Pick at least one room: `download` `versions` `faq` `news`.");
}

async function command(i: Any, d: Deps): Promise<Any> {
  if (!["setup", "announce"].includes(i.data?.name)) return hidden("That command is no longer here.");
  if (!isAdmin(i)) return hidden("Only admins can use this.");
  if (i.data.name === "setup") return await setup(i, d);
  const c = await d.db("discord_config_get");
  if (!c.news) return hidden("No news channel yet. Use `/setup news:` first.");
  const r = await d.latest(true);
  if (!r) return hidden("GitHub didn't answer. Try again.");
  await d.rest("POST", `/channels/${c.news}/messages`, announcement(r));
  await d.db("discord_config_set", { p_k: "announced", p_v: r.tag });
  return hidden(`Posted ${r.name} in <#${c.news}>.`);
}

// ---------------------------------------------------------------- in and out

const NO_ACCESS = "I'm not allowed to post there. Add me to that channel's permissions.";

async function handle(i: Any, d: Deps): Promise<Any> {
  try {
    if (i?.guild_id !== GUILD || !i.member?.user?.id) return hidden(`This works only in the ${NAME} server.`);
    if (i.type === APPLICATION_COMMAND) return await command(i, d);
    if (i.type === MESSAGE_COMPONENT) return pressed(i, d);
  } catch (e) {
    console.error("interaction failed", e instanceof Error ? e.message : e);
    if (e instanceof DiscordError && e.status === 403) return hidden(NO_ACCESS);
  }
  return hidden("Something went wrong. Please try again.");
}

/**
 * Discord waits 3 seconds for an answer. When the work takes longer than [patience], it is told to wait
 * and the answer is filled in afterwards.
 */
export async function answer(i: Any, d: Deps, patience = 1700): Promise<Any> {
  if (i?.type === PING) return { type: PONG };
  const work = handle(i, d);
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
  return { type: DEFERRED, data: { flags: EPHEMERAL } };
}
