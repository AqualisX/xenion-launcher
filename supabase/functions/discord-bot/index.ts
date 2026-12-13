// Discord interactions endpoint for the Aqualis bot.
// Set this function's URL as "Interactions Endpoint URL" in the Discord Developer Portal.
// Secrets: DISCORD_PUBLIC_KEY, DISCORD_APP_ID, DISCORD_BOT_TOKEN, BUG_CHANNEL_ID (optional).

import { json, rest, verifyRequest } from "../_shared/discord.ts";
import { handleInteraction } from "../_shared/bot.ts";
import { latestRelease, lookup, stats } from "../_shared/data.ts";

Deno.serve(async (req) => {
  if (req.method !== "POST") return new Response("Aqualis bot", { status: 200 });
  const publicKey = Deno.env.get("DISCORD_PUBLIC_KEY") ?? "";
  const body = await req.text();
  const ok = await verifyRequest(publicKey, req.headers.get("X-Signature-Ed25519"), req.headers.get("X-Signature-Timestamp"), body);
  if (!ok) return new Response("invalid request signature", { status: 401 });

  let interaction: unknown;
  try {
    interaction = JSON.parse(body);
  } catch {
    return new Response("bad json", { status: 400 });
  }
  const token = Deno.env.get("DISCORD_BOT_TOKEN") ?? "";
  const out = await handleInteraction(interaction, {
    appId: Deno.env.get("DISCORD_APP_ID") ?? "",
    bugChannelId: Deno.env.get("BUG_CHANNEL_ID") || null,
    latestRelease,
    lookup,
    stats,
    rest: (method, path, b, reason) => rest(token, method, path, b, reason),
  });
  return json(out);
});
