# บอท Discord ของ Fenix Client

บอทรันบน Supabase (โปรเจกต์ `aqualis`) ไม่ต้องเปิดคอมทิ้งไว้ ใช้ได้เฉพาะในเซิร์ฟเวอร์ของเรา

## เปิดบอท (ทำครั้งเดียว)

> Token คือกุญแจของบอท ใส่ใน Supabase ที่เดียว ห้ามส่งในแชตหรือใส่ในโค้ด ถ้าหลุดให้กด Reset Token ใหม่ทันที

1. เข้า https://discord.com/developers/applications กด **New Application** ตั้งชื่อ `Fenix Client`
   (รูปดาวไม่ต้องใส่ บอทใส่ให้เองในข้อ 4)
2. เมนู **Bot** กด **Reset Token** แล้วคัดลอก Token
3. เข้า Supabase > โปรเจกต์ `aqualis` > **Edge Functions** > **Secrets** เพิ่มชื่อ `DISCORD_BOT_TOKEN` วาง Token แล้วกดบันทึก
4. เปิด https://hweucdzrpkgndroslwrb.supabase.co/functions/v1/discord-bot?connect
   หน้านั้นจะให้ลิงก์เชิญบอท กดลิงก์แล้วเชิญเข้าเซิร์ฟเวอร์
5. รอ 1 นาที แล้วเปิดหน้าในข้อ 4 อีกครั้ง ต้องขึ้นว่า "เสร็จแล้ว"
6. พิมพ์ `/setup` แล้วเลือกห้อง: `download` `versions` `faq` (บอทวางปุ่มไว้ในห้องนั้น) และ `news` (ประกาศเวอร์ชันใหม่) ถ้าห้องล็อกไว้ ต้องเพิ่มบอทในสิทธิ์ของห้อง (View Channel, Send Messages, Embed Links)

ไม่ต้องใส่ Public Key หรือ Interactions Endpoint URL เอง ข้อ 4 ทำให้แล้ว
แก้คำสั่งในโค้ดแล้ว deploy ใหม่ ให้เปิดหน้าในข้อ 4 อีกครั้ง

## คำสั่ง

สมาชิกไม่ต้องพิมพ์คำสั่ง แค่กดปุ่มในห้อง (คำตอบเห็นคนเดียว)

| คำสั่งของแอดมิน | ทำอะไร |
|---|---|
| `/setup` | วางปุ่มในห้องที่เลือก และเลือกห้องประกาศ พิมพ์ซ้ำจะเปลี่ยนข้อความเดิมเป็นแบบล่าสุด (ถ้าบอทอ่านห้องนั้นไม่ได้ จะวางอันใหม่ ลบอันเก่าได้) |
| `/announce` | ประกาศเวอร์ชันล่าสุดตอนนี้ |

ข้อความทั้งหมดของบอทใน Discord เป็นภาษาอังกฤษ
เวอร์ชันใหม่ประกาศเองหลัง Release (`.github/workflows/release.yml`) ไม่ประกาศซ้ำ และไม่แท็กใคร

## ห้องคำถาม

คำถามและคำตอบทั้งหมดอยู่ที่ `functions/_shared/faq.ts` แบ่งเป็น 3 หมวด เพิ่มข้อใหม่ในไฟล์นั้น เมนูใน Discord เพิ่มตามเอง (หมวดละไม่เกิน 25 ข้อ)
ข้อความเก่าในห้อง `faq` และ `versions` เปลี่ยนเป็นแบบล่าสุดเองเมื่อมีคนกดครั้งแรก ไม่ต้อง `/setup` ใหม่

## โค้ด

- `functions/discord-bot/` รับทุกอย่างจาก Discord, `functions/_shared/` ส่วนที่เหลือ
- เปลี่ยนชื่อ ลิงก์ หรือสีของบอทที่ `functions/_shared/brand.ts` ที่เดียว
- ฟังก์ชันบน Supabase เป็นไฟล์บรรทัดเดียวที่ดึงโค้ดจาก commit ที่ระบุใน repo นี้ จะอัปเดตให้เปลี่ยนเลข commit แล้ว deploy
- ฐานข้อมูล: `migrations/20270102000000_discord.sql` และ `20270103000000_discord_news_only.sql`
- เทสต์: `node --experimental-strip-types --test tools/discord/bot.test.mjs`, `deno run -A tools/discord/serve.test.mjs`, `sh supabase/tests/run.sh discord_test.sql`
