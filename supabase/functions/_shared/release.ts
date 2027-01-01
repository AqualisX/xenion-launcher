// A release of the app on GitHub: what /download shows and what the announcement posts.

import { BLUE, ICON, NAME } from "./brand.ts";

export type Release = { tag: string; build: number; name: string; url: string; apk: string | null; mb: number; date: string; notes: string };

// deno-lint-ignore no-explicit-any
type Any = any;

/** Only published releases tagged build-<number> with an APK. */
export function toRelease(r: Any): Release | null {
  const build = /^build-(\d{1,6})$/.exec(r?.tag_name ?? "")?.[1];
  if (!build || r.draft || r.prerelease) return null;
  const apk = (r.assets ?? []).find((a: Any) => /\.apk$/i.test(a.name ?? "") && (a.state ?? "uploaded") === "uploaded");
  if (!apk) return null;
  return {
    tag: r.tag_name, build: Number(build), name: String(r.name || r.tag_name).slice(0, 100), url: r.html_url,
    apk: apk.browser_download_url, mb: Math.round((apk.size ?? 0) / 1048576), date: r.published_at ?? "", notes: String(r.body ?? ""),
  };
}

export const newest = (list: unknown): Release | null =>
  (Array.isArray(list) ? list : []).map(toRelease).filter((r) => r !== null).sort((a, b) => b!.build - a!.build)[0] ?? null;

/** What's new, without the part about checksums that the release page ends with. */
export function whatsNew(notes: string): string {
  const s = notes.split(/\n#+ Check your download/)[0].trim();
  return s.length > 3000 ? s.slice(0, 2990) + "…" : s;
}

export function announcement(r: Release, pingRole: string | null) {
  const news = whatsNew(r.notes);
  return {
    content: pingRole ? `<@&${pingRole}>` : "",
    embeds: [{
      color: BLUE,
      title: r.name.startsWith(NAME) ? r.name : `${NAME}: ${r.name}`,
      url: r.url,
      description: `**มีอัปเดตใหม่แล้ว • A new update is out**\n\n${news ? news + "\n\n" : ""}แอปจะบอกให้อัปเดตเอง หรือกดดาวน์โหลดด้านล่าง\nThe app offers the update by itself, or download it below.`,
      thumbnail: { url: ICON },
      timestamp: r.date || undefined,
    }],
    components: [{
      type: 1,
      components: [
        { type: 2, style: 5, label: "ดาวน์โหลด • Download", url: r.apk ?? r.url },
        { type: 2, style: 5, label: "รายละเอียด • Details", url: r.url },
      ],
    }],
    allowed_mentions: pingRole ? { roles: [pingRole] } : { parse: [] },
  };
}
