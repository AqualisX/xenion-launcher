# ตั้งค่าการสมัคร Fenix ID (Google และอีเมล)

ทำครั้งเดียว ถ้ายังไม่ตั้ง ปุ่ม Google จะไม่ขึ้นในแอป แต่ผู้เล่นยังสมัครด้วยอีเมลได้ตามปกติ

**กฎสำคัญ:** Client secret ใส่ได้ที่เดียวคือหน้า Supabase dashboard ห้ามใส่ในแอป ห้ามใส่ใน repo และห้ามส่งในแชต

## 1. Google Cloud Console

1. เข้า https://console.cloud.google.com/ แล้วสร้างหรือเลือกโปรเจกต์
2. ไปที่ **APIs & Services → OAuth consent screen** ตั้งค่าแอปแบบ **External** ตั้งชื่อแอปเป็น Fenix Client แล้วใส่อีเมลติดต่อ จากนั้นกด **Publish app** (ถ้ายังเป็น Testing จะเข้าได้เฉพาะคนที่ใส่ชื่อไว้)
3. ไปที่ **APIs & Services → Credentials → Create Credentials → OAuth client ID** แล้วสร้าง 3 ตัว (Web 1 ตัว, Android 2 ตัว)

### ก. Web application (ตัวนี้แอปใช้)

- Application type: **Web application**
- Authorized redirect URIs: `https://hweucdzrpkgndroslwrb.supabase.co/auth/v1/callback`
- กด Create จะได้ **Client ID** (ลงท้ายด้วย `.apps.googleusercontent.com`) และ **Client secret**

### ข. Android (ตัวนี้ให้ Google รู้ว่าแอปของเราเป็นของจริง)

- Application type: **Android**
- Package name: `com.xenoorigin.xenion` (ตัวจริง) และสร้างอีกตัวด้วย `com.xenoorigin.xenion.sandbox` (Fenix Test) ใช้ SHA-1 เดียวกัน
- SHA-1 certificate fingerprint ของคีย์ release:

  ```
  77:BA:6B:ED:A2:F9:F7:51:E8:D1:64:56:3C:9B:8F:2D:FA:22:BF:86
  ```

  (ได้จากคำสั่ง `apksigner verify --print-certs fenix.apk` ตรงบรรทัด SHA-1 ถ้าเปลี่ยนคีย์เมื่อไร ต้องมาแก้ตรงนี้ด้วย)

ตัว Android ไม่มี secret และแอปไม่ได้ใช้ ID ของมันโดยตรง แค่ต้องมีไว้

## 2. Supabase dashboard

1. เข้าโปรเจกต์ `hweucdzrpkgndroslwrb` แล้วไปที่ **Authentication → Sign In / Providers → Google**
2. เปิด **Enable Sign in with Google**
3. **Client IDs**: ใส่ Web client ID จากข้อ ก.
4. **Client Secret**: ใส่ Client secret จากข้อ ก. (ใส่ที่นี่ที่เดียว)
5. **Skip nonce check**: **ปล่อยปิดไว้** แอปส่ง nonce ให้ถูกต้องอยู่แล้ว ถ้าเปิดไว้จะป้องกันการขโมย token ได้น้อยลง
6. กด Save

## 3. GitHub (ตอน build แอป)

ไปที่ repo **XenoORIGIN/xenion-launcher → Settings → Secrets and variables → Actions → New repository secret**

- Name: `XENION_GOOGLE_CLIENT_ID`
- Value: Web client ID จากข้อ ก. (ตัวเดียวกับที่ใส่ใน Supabase ไม่ใช่ secret)

ไม่ตั้งก็ได้ เพราะ `app/build.gradle.kts` มี ID ของโปรเจกต์ใส่ไว้แล้ว ตอน workflow release สร้าง APK มันจะใส่ ID นี้เข้าไปเอง ถ้า build เองบนเครื่อง ให้ตั้ง environment variable ชื่อเดียวกันก่อนสั่ง build

## 4. ลองใช้

ติดตั้ง APK ที่ build หลังตั้งค่าแล้ว จากนั้นไปที่ **รูปโปรไฟล์มุมขวาบน → Fenix ID → Sign in → Continue with Google**

- ถ้าปุ่มไม่ขึ้น: APK นั้น build ตอนที่ยังไม่มี `XENION_GOOGLE_CLIENT_ID`
- ถ้ากดแล้วขึ้นว่าเข้าไม่ได้: เช็ก package name และ SHA-1 ในข้อ ข. ว่าตรงกับ APK ที่ลง และเช็กว่าใส่ Web client ID ใน Supabase แล้ว
- แอปทดสอบ (Fenix Test) ใช้ Fenix ID ได้เหมือนตัวจริง ต่างแค่เหรียญและของใน Shop เป็นของทดลองในเครื่อง

## 5. สมัครด้วยอีเมล

- **Authentication → URL Configuration → Site URL**: เปลี่ยนจาก `http://localhost:3000` เป็น `https://xenoorigin.github.io/xe-launcher/` ไม่อย่างนั้นลิงก์ยืนยันในเมลจะเปิดหน้าที่ไม่มีอยู่
- เมลของ Supabase เองส่งให้เฉพาะคนในทีมของโปรเจกต์ และจำกัดจำนวนต่อชั่วโมง ถ้าจะให้คนทั่วไปสมัครด้วยอีเมลได้ ต้องตั้ง **Custom SMTP** ก่อน ([เอกสาร](https://supabase.com/docs/guides/auth/auth-smtp))
