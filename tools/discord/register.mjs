// Sends the bot's slash commands to Discord (global, so every server the bot is in gets them).
// Run: DISCORD_APP_ID=... DISCORD_BOT_TOKEN=... node --experimental-strip-types tools/discord/register.mjs
// Or press "Run workflow" on the "Discord commands" GitHub Action.
import { COMMANDS } from "../../supabase/functions/_shared/commands.ts";

const app = process.env.DISCORD_APP_ID ?? "";
const token = process.env.DISCORD_BOT_TOKEN ?? "";
if (!/^\d{5,25}$/.test(app) || !token) {
  console.error("Set DISCORD_APP_ID and DISCORD_BOT_TOKEN first.");
  process.exit(1);
}
const res = await fetch(`https://discord.com/api/v10/applications/${app}/commands`, {
  method: "PUT",
  headers: { Authorization: `Bot ${token}`, "Content-Type": "application/json" },
  body: JSON.stringify(COMMANDS),
});
const text = await res.text();
if (!res.ok) {
  console.error(`Discord answered ${res.status}: ${text.slice(0, 500)}`);
  process.exit(1);
}
console.log(`Registered ${JSON.parse(text).length} commands: ${COMMANDS.map((c) => "/" + c.name).join(" ")}`);
