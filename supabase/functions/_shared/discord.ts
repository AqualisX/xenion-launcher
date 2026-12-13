// Small helpers for Discord HTTP interactions (no gateway).
// Docs: https://discord.com/developers/docs/interactions/overview

export const API = "https://discord.com/api/v10";

// Interaction types
export const PING = 1;
export const APPLICATION_COMMAND = 2;
export const MESSAGE_COMPONENT = 3;
export const MODAL_SUBMIT = 5;

// Response types
export const PONG = 1;
export const CHANNEL_MESSAGE = 4;
export const MODAL = 9;

// Message flags
export const EPHEMERAL = 1 << 6;

function hexToBytes(hex: string): Uint8Array | null {
  if (!/^(?:[0-9a-fA-F]{2})+$/.test(hex)) return null;
  const out = new Uint8Array(hex.length / 2);
  for (let i = 0; i < out.length; i++) out[i] = parseInt(hex.substr(i * 2, 2), 16);
  return out;
}

/**
 * Checks Discord's Ed25519 signature over timestamp + raw body, and that the timestamp is recent.
 * Discord rejects the endpoint if an invalid signature is ever accepted, so this must say no
 * to anything it cannot check.
 */
export async function verifyRequest(
  publicKeyHex: string,
  signatureHex: string | null,
  timestamp: string | null,
  body: string,
  nowSeconds = Math.floor(Date.now() / 1000),
): Promise<boolean> {
  if (!signatureHex || !timestamp || !/^\d{1,12}$/.test(timestamp)) return false;
  if (Math.abs(nowSeconds - Number(timestamp)) > 300) return false;
  const sig = hexToBytes(signatureHex);
  const key = hexToBytes(publicKeyHex);
  if (!sig || sig.length !== 64 || !key || key.length !== 32) return false;
  try {
    const k = await crypto.subtle.importKey("raw", key, { name: "Ed25519" }, false, ["verify"]);
    return await crypto.subtle.verify("Ed25519", k, sig, new TextEncoder().encode(timestamp + body));
  } catch {
    return false;
  }
}

/** Calls the Discord REST API as the bot. Throws with the status on failure. */
export async function rest(
  token: string,
  method: string,
  path: string,
  body?: unknown,
  reason?: string,
): Promise<unknown> {
  const headers: Record<string, string> = {
    Authorization: `Bot ${token}`,
    "User-Agent": "DiscordBot (https://github.com/XenoORIGIN/xenion-launcher, 1.0)",
  };
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (reason) headers["X-Audit-Log-Reason"] = encodeURIComponent(reason);
  const res = await fetch(API + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  if (!res.ok) throw new Error(`Discord ${method} ${path.split("?")[0]} -> ${res.status}`);
  return res.status === 204 ? null : await res.json();
}

/** Constant-time string compare for shared secrets. */
export function sameSecret(a: string, b: string): boolean {
  const x = new TextEncoder().encode(a);
  const y = new TextEncoder().encode(b);
  let diff = x.length ^ y.length;
  for (let i = 0; i < Math.max(x.length, y.length); i++) diff |= (x[i] ?? 0) ^ (y[i] ?? 0);
  return diff === 0 && x.length > 0;
}

export function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json" } });
}
