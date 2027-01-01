// What the bot answers. Everything that talks to the network comes in `deps`, so the tests run it
// without Discord or the database.

import { APPLICATION_COMMAND, CHANNEL_MESSAGE, DEFERRED, DiscordError, EPHEMERAL, MESSAGE_COMPONENT, PING, PONG } from "./discord.ts";
import { FAQ_TOPICS, type FaqTopic } from "./commands.ts";
import { BLUE, GUILD, ICON, NAME, SHORT, SITE, VERSIONS } from "./brand.ts";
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

// ---------------------------------------------------------------- texts

export function faqText(topic: FaqTopic): { title: string; body: string } {
  const F: Record<FaqTopic, [string, string]> = {
    install: [
      "How to install",
      `1. Open ${DOWNLOAD} and press Download.\n2. Open the file. If your phone asks, allow installing unknown apps.\n3. Open the app and sign in with the Microsoft account that owns Minecraft: Java Edition.\n\nNeeds Android 12 or newer.`,
    ],
    update: [
      "Updates",
      "When a new version is out, the app tells you when you open it and shows an update button. The file is checked against the official release before it installs.",
    ],
    performance: [
      "Smoother game / more FPS",
      `• ${SHORT} picks memory, picture size and view distance for your phone. Press **Tune again** in Settings to pick again.\n• Lower **Resolution** in Settings > Graphics: a little less sharp, but faster and cooler.\n• Black or broken picture? Try another **Renderer**.\n• In game, turn on the mods under **Performance**.`,
    ],
  };
  const [title, body] = F[topic];
  return { title, body };
}

// ---------------------------------------------------------------- the buttons in each room

export const ROOMS = ["download", "versions", "faq"] as const;
export type Room = typeof ROOMS[number];

const button = (label: string, custom_id: string) => ({ type: 2, style: 1, label, custom_id });

/** The message that stays in a room. */
export function panel(room: Room) {
  const [title, description, buttons] = {
    download: [`Download ${NAME}`, "Get it from our website. For Android 12 or newer.", [open("Download", DOWNLOAD)]],
    versions: ["Minecraft versions", `See which versions ${SHORT} can play.`, [button("Versions", "versions")]],
    faq: ["Common questions", "Press one. Only you see the answer.",
      [button("Install", "faq:install"), button("Updates", "faq:update"), button("More FPS", "faq:performance")]],
  }[room] as [string, string, unknown[]];
  return { embeds: [{ color: BLUE, title, description, thumbnail: { url: ICON } }], components: [row(...buttons)], allowed_mentions: NO_PINGS };
}

function pressed(i: Any): Any {
  const id = String(i.data?.custom_id ?? "");
  if (id === "versions") {
    return card(`What ${SHORT} 3.0 can play`,
      VERSIONS.map((v) => `**${v.id}** ${v.name}${v.test ? " (testing)" : " (stable)"}`).join("\n") + "\n\nEach one keeps its own worlds, mods and options.",
      {}, { hidden: true });
  }
  const topic = FAQ_TOPICS.find((x) => id === `faq:${x}`);
  if (topic) {
    const f = faqText(topic);
    return card(f.title, f.body, {}, { hidden: true });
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
    if (id) await step(room, id, () => d.rest("POST", `/channels/${id}/messages`, panel(room)));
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
    if (i.type === MESSAGE_COMPONENT) return pressed(i);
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
