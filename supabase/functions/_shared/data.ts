// What the bot reads and keeps: releases on GitHub, and the Fenix database.

import { newest, type Release } from "./release.ts";
import { REPO } from "./brand.ts";

let cached: { at: number; value: Release } | null = null;

/** The newest release, kept for 10 minutes unless [fresh]. Null: GitHub didn't answer. */
export async function latestRelease(fresh = false): Promise<Release | null> {
  if (!fresh && cached && Date.now() - cached.at < 10 * 60_000) return cached.value;
  try {
    const res = await fetch(`https://api.github.com/repos/${REPO}/releases?per_page=20`, {
      headers: { Accept: "application/vnd.github+json", "User-Agent": "FenixClient/1.0" }, signal: AbortSignal.timeout(5000),
    });
    if (!res.ok) throw new Error(String(res.status));
    const value = newest(await res.json());
    if (value) cached = { at: Date.now(), value };
    return value;
  } catch (e) {
    console.error("releases", e instanceof Error ? e.message : e);
    return fresh ? null : cached?.value ?? null;
  }
}

/** Calls a database function with the bot's own key. Throws when it fails. */
export async function db(fn: string, args: Record<string, unknown> = {}): Promise<unknown> {
  const url = Deno.env.get("SUPABASE_URL"), key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !key) throw new Error("supabase env missing");
  const res = await fetch(`${url}/rest/v1/rpc/${fn}`, {
    method: "POST", headers: { apikey: key, Authorization: `Bearer ${key}`, "Content-Type": "application/json" },
    body: JSON.stringify(args), signal: AbortSignal.timeout(6000),
  });
  if (!res.ok) { await res.body?.cancel(); throw new Error(`${fn} -> ${res.status}`); }
  return res.status === 204 ? null : await res.json();
}
