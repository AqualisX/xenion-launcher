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
6. ใน Discord: Server Settings > Roles ลากยศของบอทให้อยู่สูงกว่ายศที่บอทต้องแจก
7. พิมพ์ `/setup` แล้วเลือกช่อง: `rules` (กฎ) `roles` (เลือกยศ) `bugs` (แจ้งบั๊ก) `news` (ประกาศ) และ `team` (ยศของทีมที่จะถูกเรียกเข้าห้องแจ้งบั๊ก)

ไม่ต้องใส่ Public Key หรือ Interactions Endpoint URL เอง ข้อ 4 ทำให้แล้ว
แก้คำสั่งในโค้ดแล้ว deploy ใหม่ ให้เปิดหน้าในข้อ 4 อีกครั้ง

## คำสั่ง

| คำสั่ง | ทำอะไร |
|---|---|
| `/download` `/versions` `/mods` `/faq` | ข้อมูลของ Client |
| `/player` `/online` | เช็กว่าผู้เล่นใช้ Fenix ไหม และตอนนี้มีคนเปิดอยู่กี่คน |
| `/bug` | กรอกฟอร์ม แล้วได้ห้องส่วนตัวกับทีม (เปิดพร้อมกันได้คนละ 2 ห้อง) |
| `/link` `/unlink` | ผูกหรือเลิกผูก Fenix ID ด้วยรหัสจากหน้าโปรไฟล์ในแอป |
| `/daily` `/profile` | รับเหรียญประจำวัน, ดูเหรียญและไอเทมของตัวเอง |
| `/setup` `/announce` `/event` | (แอดมิน) ตั้งค่า, ประกาศเวอร์ชันล่าสุดตอนนี้, แจกเหรียญให้คนที่กดก่อน |

คนที่ตั้ง Discord เป็นภาษาไทยได้คำตอบภาษาไทย นอกนั้นได้ภาษาอังกฤษ
เวอร์ชันใหม่ประกาศเองหลัง Release (`.github/workflows/release.yml`) และไม่ประกาศซ้ำ

## เหรียญกันโกงยังไง

- เหรียญทุกเหรียญเพิ่มในฐานข้อมูลเท่านั้น แอปและ Discord ส่งตัวเลขมาเองไม่ได้
- หนึ่ง Discord ผูกได้หนึ่ง Fenix ID บัญชี Discord ต้องมีอายุ 7 วันขึ้นไป
- รหัสใช้ได้ครั้งเดียว หมดอายุใน 10 นาที ใส่ผิดได้ 10 ครั้งต่อชั่วโมง
- ผูกครั้งแรก 100 เหรียญ, `/daily` 25 ถึง 50 เหรียญวันละครั้ง เลิกผูกแล้วผูกใหม่ก็ไม่ได้ซ้ำ
- `/event` ไม่เกินคนละ 500 เหรียญ, 500 คน, วันละ 10 ครั้ง

## โค้ด

- `functions/discord-bot/` รับทุกอย่างจาก Discord, `functions/_shared/` ส่วนที่เหลือ
- เปลี่ยนชื่อ ลิงก์ หรือสีของบอทที่ `functions/_shared/brand.ts` ที่เดียว
- `mods.ts` สร้างจากแอปด้วย `node tools/discord/gen-mods.mjs`
- ฐานข้อมูล: `migrations/20270102000000_discord.sql`
- เทสต์: `node --experimental-strip-types --test tools/discord/bot.test.mjs`, `deno run -A tools/discord/serve.test.mjs`, `sh supabase/tests/run.sh discord_test.sql`
