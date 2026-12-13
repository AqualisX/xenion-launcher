// Aqualis releases on GitHub: what /download shows and what the announcement posts.
// Kept apart from bot.ts so release-announce ships only this.

export const AQUA = 0x40d8ff;

export type Release = { tag: string; version: string; url: string; apk: string | null; date: string };

// deno-lint-ignore no-explicit-any
type Any = any;

/** Turns a GitHub release into what /download and the announcement show. Only Aqualis releases. */
export function toRelease(r: Any): Release | null {
  if (!r || r.draft || typeof r.tag_name !== "string" || !r.tag_name.startsWith("aqualis-")) return null;
  const apk = (r.assets ?? []).find((a: Any) => typeof a.name === "string" && a.name.endsWith(".apk"));
  const fromName = /aqualis-(\d+\.\d+\.\d+)/.exec(apk?.name ?? "")?.[1];
  const fromTag = /build-(\d+)/.exec(r.tag_name)?.[1];
  const version = fromName ? (fromTag ? `${fromName} (build ${fromTag})` : fromName) : (r.name || r.tag_name);
  return { tag: r.tag_name, version, url: r.html_url, apk: apk?.browser_download_url ?? null, date: r.published_at ?? "" };
}

export function announcement(r: Release, notes: string, pingRoleId: string | null) {
  let body = (notes || "").trim();
  if (body.length > 3500) body = body.slice(0, 3490) + "…";
  const buttons: unknown[] = [];
  if (r.apk) buttons.push({ type: 2, style: 5, label: "ดาวน์โหลด • Download", url: r.apk });
  buttons.push({ type: 2, style: 5, label: "รายละเอียด • Details", url: r.url });
  return {
    content: pingRoleId ? `<@&${pingRoleId}>` : "",
    embeds: [{
      color: AQUA,
      title: `🚀 Aqualis Client ${r.version}`,
      description: `**มีอัปเดตใหม่แล้ว! • A new update is out!**\n\n${body}\n\nแอปจะเด้งการ์ดอัปเดตให้เอง หรือกดดาวน์โหลดด้านล่าง\nThe app will show an update card, or download below.`,
      timestamp: r.date || undefined,
    }],
    components: [{ type: 1, components: buttons }],
    allowed_mentions: pingRoleId ? { roles: [pingRoleId] } : { parse: [] },
  };
}
