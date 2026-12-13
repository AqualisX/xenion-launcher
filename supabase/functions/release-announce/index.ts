// Posts a new Aqualis release to the announcements channel.
// Called by the GitHub Action in xe-launcher when a release is published.
// Secrets: ANNOUNCE_SECRET, ANNOUNCE_CHANNEL_ID, DISCORD_BOT_TOKEN, ANNOUNCE_ROLE_ID (optional).

import { json, rest, sameSecret } from "../_shared/discord.ts";
import { announcement, toRelease } from "../_shared/release.ts";

Deno.serve(async (req) => {
  if (req.method !== "POST") return json({ error: "POST only" }, 405);
  const secret = Deno.env.get("ANNOUNCE_SECRET") ?? "";
  const auth = req.headers.get("Authorization") ?? "";
  if (!secret || !sameSecret(auth, `Bearer ${secret}`)) return json({ error: "unauthorized" }, 401);

  // deno-lint-ignore no-explicit-any
  let payload: any;
  try {
    payload = await req.json();
  } catch {
    return json({ error: "bad json" }, 400);
  }
  const release = toRelease(payload?.release ?? payload);
  if (!release) return json({ skipped: "not an Aqualis release" });

  const channel = Deno.env.get("ANNOUNCE_CHANNEL_ID") ?? "";
  if (!/^\d{5,25}$/.test(channel)) return json({ error: "ANNOUNCE_CHANNEL_ID not set" }, 500);
  const role = Deno.env.get("ANNOUNCE_ROLE_ID");
  try {
    await rest(Deno.env.get("DISCORD_BOT_TOKEN") ?? "", "POST", `/channels/${channel}/messages`,
      announcement(release, String(payload?.release?.body ?? payload?.body ?? ""), role && /^\d{5,25}$/.test(role) ? role : null));
  } catch (e) {
    return json({ error: e instanceof Error ? e.message : "discord error" }, 502);
  }
  return json({ posted: release.tag });
});
