// Network data the bot reads: the latest Aqualis release on GitHub and the Aqualis player list.

import { type Release, toRelease } from "./release.ts";

const RELEASES = "https://api.github.com/repos/XenoORIGIN/xe-launcher/releases?per_page=20";
let cached: { at: number; value: Release | null } | null = null;

async function getJson(url: string, init: RequestInit = {}, ms = 2000): Promise<unknown> {
  const ctl = new AbortController();
  const timer = setTimeout(() => ctl.abort(), ms);
  try {
    const res = await fetch(url, { ...init, signal: ctl.signal });
    if (!res.ok) throw new Error(`${res.status}`);
    return await res.json();
  } finally {
    clearTimeout(timer);
  }
}

/** Newest published Aqualis release (tags aqualis-*), cached for 10 minutes. */
export async function latestRelease(): Promise<Release | null> {
  if (cached && Date.now() - cached.at < 10 * 60_000) return cached.value;
  try {
    const list = await getJson(RELEASES, { headers: { Accept: "application/vnd.github+json", "User-Agent": "aqualis-discord-bot" } });
    const value = (Array.isArray(list) ? list : []).map(toRelease).find((r) => r !== null) ?? null;
    cached = { at: Date.now(), value };
    return value;
  } catch {
    return cached?.value ?? null;
  }
}

function rpc(name: string, args: unknown, key: string): Promise<unknown> {
  const url = Deno.env.get("SUPABASE_URL");
  if (!url || !key) throw new Error("supabase env missing");
  return getJson(`${url}/rest/v1/rpc/${name}`, {
    method: "POST",
    headers: { apikey: key, Authorization: `Bearer ${key}`, "Content-Type": "application/json" },
    body: JSON.stringify(args),
  });
}

/** Same public lookup the app uses: only players who opted in and were seen in 30 days. */
export async function lookup(name: string): Promise<{ name: string; cape: string | null } | null> {
  const rows = await rpc("lookup", { p_names: [name] }, Deno.env.get("SUPABASE_ANON_KEY") ?? "");
  const row = Array.isArray(rows) ? rows[0] : null;
  return row ? { name: String(row.name), cape: row.cape ?? null } : null;
}

/** Counts only, no names. aqualis_stats() can be called by the service role alone. */
export async function stats(): Promise<{ day: number; week: number } | null> {
  try {
    const rows = await rpc("aqualis_stats", {}, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "");
    const row = Array.isArray(rows) ? rows[0] : rows;
    // deno-lint-ignore no-explicit-any
    const r = row as any;
    return r ? { day: Number(r.day ?? 0), week: Number(r.week ?? 0) } : null;
  } catch {
    return null;
  }
}
