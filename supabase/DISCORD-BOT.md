# บอท Discord ของ Aqualis Client

บอทรันบน Supabase (โปรเจกต์ `aqualis`) เป็น Edge Function ไม่ต้องเปิดคอมทิ้งไว้

| คำสั่ง | ทำอะไร |
|---|---|
| `/download` | ลิงก์ APK เวอร์ชันล่าสุด (ดึงจาก Release `aqualis-*` ใน xe-launcher) |
| `/mods [group]` | รายชื่อม็อดในเกมทั้งหมด หรือเฉพาะหมวด |
| `/faq topic` | วิธีติดตั้ง, การอัปเดต, FPS, ม็อด, รายชื่อผู้เล่น |
| `/player name` | ชื่อนี้ใช้ Aqualis ไหม (เฉพาะคนที่เปิดรายชื่อผู้เล่นไว้เอง) |
| `/online` | จำนวนผู้เล่นใน 24 ชม. และ 7 วัน (ตัวเลขเท่านั้น ไม่มีชื่อ) |
| `/bug` | เปิดฟอร์มแจ้งบั๊ก แล้วส่งไปที่ช่องแจ้งบั๊ก |
| `/setup-rules role [channel]` | (แอดมิน) โพสต์กฎพร้อมปุ่ม "ยอมรับกฎ" ที่ให้ยศ |

บอทตอบภาษาไทยถ้า Discord ของคนนั้นตั้งเป็นภาษาไทย นอกนั้นตอบอังกฤษ
ประกาศอัปเดตจะโพสต์เองเมื่อสร้าง Release ที่ tag ขึ้นต้นด้วย `aqualis-` ใน xe-launcher

> Token ของบอทและรหัสลับทั้งหมด ใส่ใน Supabase / GitHub Secrets เท่านั้น ห้ามใส่ในโค้ดหรือส่งในแชต

## ตั้งค่า (ทำครั้งเดียว)

### 1. สร้างบอท
1. เข้า https://discord.com/developers/applications แล้วกด **New Application** ตั้งชื่อ เช่น `Aqualis`
2. หน้า **General Information** จด **Application ID** และ **Public Key**
3. หน้า **Bot** กด **Reset Token** แล้วคัดลอก Token เก็บไว้ (เห็นได้ครั้งเดียว)

### 2. เชิญบอทเข้าเซิร์ฟ
เปิดลิงก์นี้ (เปลี่ยน `APP_ID` เป็น Application ID):

```
https://discord.com/oauth2/authorize?client_id=APP_ID&scope=bot+applications.commands&permissions=268454912
```

สิทธิ์ที่ขอ: View Channels, Send Messages, Embed Links, Manage Roles

### 3. ใส่ค่าใน Supabase
Supabase > โปรเจกต์ `aqualis` > **Edge Functions** > **Secrets** แล้วเพิ่ม:

| ชื่อ | ค่า |
|---|---|
| `DISCORD_PUBLIC_KEY` | Public Key จากข้อ 1 |
| `DISCORD_APP_ID` | Application ID |
| `DISCORD_BOT_TOKEN` | Token ของบอท |
| `BUG_CHANNEL_ID` | ID ช่องรับแจ้งบั๊ก |
| `ANNOUNCE_CHANNEL_ID` | ID ช่องประกาศ |
| `ANNOUNCE_SECRET` | รหัสลับยาว ๆ ที่สุ่มเอง (ใช้คู่กับ GitHub ข้อ 6) |
| `ANNOUNCE_ROLE_ID` | (ไม่ใส่ก็ได้) ID ยศที่จะถูกแท็กตอนประกาศ |

วิธีเอา ID: Discord > User Settings > Advanced > เปิด **Developer Mode** แล้วคลิกขวา (หรือกดค้าง) ที่ช่องหรือยศ > **Copy ID**

### 4. ต่อบอทกับ Supabase
Developer Portal > **General Information** > **Interactions Endpoint URL** ใส่:

```
https://hweucdzrpkgndroslwrb.supabase.co/functions/v1/discord-bot
```

กด Save ถ้าขึ้นว่าบันทึกได้ แปลว่าบอทเช็กลายเซ็นผ่านแล้ว (ต้องทำข้อ 3 ก่อน)

### 5. ลงทะเบียนคำสั่ง
GitHub > `xenion-launcher` > Settings > Secrets and variables > Actions เพิ่ม `DISCORD_APP_ID` และ `DISCORD_BOT_TOKEN`
แล้วไปที่แท็บ **Actions** > **Discord commands** > **Run workflow** (กดซ้ำได้ทุกครั้งที่แก้คำสั่ง)

### 6. ประกาศอัปเดตอัตโนมัติ
GitHub > `xe-launcher` > Settings > Secrets and variables > Actions เพิ่ม `AQUALIS_ANNOUNCE_SECRET` ค่าเดียวกับ `ANNOUNCE_SECRET`
ไฟล์ `.github/workflows/aqualis-discord.yml` ต้องอยู่ใน branch `main` ของ xe-launcher ถึงจะทำงาน

### 7. ในเซิร์ฟ Discord
- สร้างยศ เช่น `Member` แล้วลากยศของบอทให้อยู่ **สูงกว่า** ยศนี้ (Server Settings > Roles)
- ในช่องกฎ พิมพ์ `/setup-rules role:@Member`
- ข้อความต้อนรับคนใหม่: ใช้ของ Discord เอง ที่ Server Settings > Overview > System Messages หรือ Onboarding
  (บอทบน Supabase ไม่เห็นตอนมีคนเข้าเซิร์ฟ)

## โค้ด
- `functions/discord-bot/` ตัวรับคำสั่งจาก Discord
- `functions/release-announce/` ตัวโพสต์ประกาศ
- `functions/_shared/` โค้ดที่ใช้ร่วมกัน (`mods.ts` สร้างจากแอปด้วย `node tools/discord/gen-mods.mjs`)
- `migrations/20261212000000_aqualis_stats.sql` ตัวนับสำหรับ `/online`
- เทสต์: `node --experimental-strip-types --test tools/discord/bot.test.mjs`
