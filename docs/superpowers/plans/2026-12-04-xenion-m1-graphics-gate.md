# Xenion Launcher — M1 "ด่านกราฟิก" Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** ทำให้ Minecraft Java (vanilla) แสดงหน้าเมนูหลักบน Samsung Galaxy A16 5G (Android 16) จากแอป Xenion ของเราเอง พร้อมตัวเลขวัดผล เพื่อตัดสินใจ go/no-go ของแนวทาง C

**Architecture:** แอป Android (Kotlin) เรียก Rust core (`core/`) ผ่าน JNI สำหรับงานจัดการทั้งหมด (ติดตั้ง JRE, ดาวน์โหลดเกมจาก Mojang, สร้างคำสั่งเปิดเกม, จำแนกสาเหตุที่เกมจบ) ส่วนเครื่องยนต์กราฟิก/input (`engine/`) คัดลอกจาก Amethyst-Android ที่ commit `9423d6054115767b56de7ed0b83ed18fc1eba3c2` (LGPLv3) มาไว้แยกโฟลเดอร์ เกมรันใน process แยก `:game`

**Tech Stack:** Kotlin + Android Gradle (compileSdk 34, minSdk 24, targetSdk 34, arm64-v8a เท่านั้น), Rust 1.97 + `jni 0.21` + `reqwest (rustls)` + `xz2` + `tar` + `sha1`/`sha2`, Android NDK r27, GitHub Actions

**Spec:** `docs/superpowers/specs/2026-12-04-xenion-launcher-design.md` (หัวข้อ 5 สถาปัตยกรรม, 6 ด่าน M1, 9 ความเสี่ยง, 10 การปรับแต่งความเร็ว)

## Global Constraints

- Android เท่านั้น, ABI `arm64-v8a` เท่านั้น, `minSdk 24`, `targetSdk 34` (ตรงกับ Amethyst และที่ทดสอบแล้วบน A16)
- โค้ดเนทีฟทุกไฟล์ `.so` ต้องมี LOAD segment alignment `0x4000` (16 KB) — ตรวจด้วย `tools/check-16kb.sh`
- เกมรันใน process แยก `android:process=":game"`; JVM เริ่มด้วยการ `dlopen` `libjli.so` แล้วเรียก `JLI_Launch` (วิธีที่พิสูจน์แล้วในแอปทดลองรอบ 2)
- **ห้ามแจกหรือฝังไฟล์เกมของ Mojang ใน APK** — ไฟล์เกมดาวน์โหลดจากเซิร์ฟเวอร์ Mojang ตอนใช้งานเท่านั้น และตรวจ SHA-1 ตามที่ Mojang ระบุ
- โค้ดจาก Amethyst อยู่ใน `engine/` เท่านั้น พร้อม `engine/LICENSE` (LGPLv3), `engine/NOTICE.md`, `engine/PROVENANCE.md` (commit + รายการไฟล์ที่คัดลอก + สิ่งที่แก้) — ห้ามปะปนกับโค้ด Xenion
- ไม่ใช้ client ID ของ launcher อื่น; M1 ไม่ทำล็อกอิน การเปิดเกมใน M1 ใช้เซสชันออฟไลน์ชื่อ `XenionTester` **สำหรับเจ้าของเกมที่ซื้อแล้วเท่านั้น** (ล็อกอินจริงอยู่ M2)
- ข้อความ UI/ข้อผิดพลาดที่ผู้ใช้เห็นเป็นภาษาไทย; ธีมตามสเปกหัวข้อ 7 (M1 ใช้หน้าจอเรียบๆ พอ ไม่ต้องทำ Liquid Glass เต็ม)
- คำสั่ง `git commit` ในแผนนี้ทำใน repo local `xenion-launcher` หลังผู้ใช้อนุมัติแผนนี้ การสร้าง repo บน GitHub และ `git push` **ต้องขออนุญาตผู้ใช้แยกต่างหาก** ผมไม่เก็บ keystore จริงใน repo
- ผู้สร้างทดสอบบนมือถือจริงไม่ได้ ทุกงานที่ต้องดูบนเครื่องจริงให้ build APK ส่งผู้ใช้ แล้วรอผู้ใช้รายงาน (แคปหน้าจอหรือไฟล์ log)

## Review Focus

อินพุต/สถานการณ์ที่สเปกไม่ได้พูดถึงแต่คนใช้จริงจะเจอ (เรียงตามโอกาสเจอ) — แต่ละข้อมี test อยู่ในงานที่ระบุ

1. ดาวน์โหลด JRE/ไฟล์เกมไม่ครบ (เน็ตหลุด/ไฟล์เสีย): ต้องไม่ถือว่าติดตั้งแล้ว, ลบไฟล์เสีย, บอกผู้ใช้เป็นภาษาไทยว่าลองใหม่ (Task 3, Task 6)
2. พื้นที่เก็บข้อมูลไม่พอ (JRE แตกแล้ว ~133 MB + เกม + assets): ต้องแจ้งก่อนเริ่มดาวน์โหลด ไม่ใช่ล้มกลางทาง (Task 3)
3. เครื่องแรงต่ำ (4 GB): ค่า heap ของ Java ต้องไม่ทำให้ระบบฆ่าทั้งแอป (Task 4)
4. เกมล่ม (SIGSEGV ในไลบรารีกราฟิก, OutOfMemoryError): ต้องรู้ว่าล่มเพราะอะไร แสดงผลให้ผู้ใช้ และมี log ให้ส่ง ไม่ใช่หน้าจอดำเงียบๆ (Task 7)
5. สลับแอป/พับจอ/หมุนจอระหว่างเกมรัน: `:game` ต้องไม่ถูกสร้างซ้ำหรือค้างเป็น process ผี (Task 5)

---

## File Structure

```
xenion-launcher/                      (git init ใหม่ — local)
├── settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/wrapper/*
├── app/                              Android UI + JNI glue (Kotlin)
│   ├── build.gradle.kts              ผูก Rust core + engine เข้า APK, arm64 only
│   └── src/main/
│       ├── AndroidManifest.xml       MainActivity, GameActivity(:game)
│       ├── kotlin/com/xenoorigin/xenion/
│       │   ├── MainActivity.kt       หน้าหลัก: ปุ่มติดตั้ง/รัน/ส่ง log
│       │   ├── GameActivity.kt       SurfaceView + เปิดเกมใน :game
│       │   └── core/XenionCore.kt    การประกาศ native method ของ Rust core
│       └── res/...
├── core/                             Rust (cdylib `xenion_core`) — โค้ดของเราเอง
│   ├── Cargo.toml
│   └── src/{lib.rs, error.rs, jni_bridge.rs, jre.rs, mojang.rs, launch.rs, memory.rs, exit.rs}
│   └── tests/{jre_install.rs, download_verify.rs}
├── engine/                           คัดลอกจาก Amethyst-Android (LGPLv3) — แยกขาด
│   ├── LICENSE, NOTICE.md, PROVENANCE.md
│   └── jni/, lwjgl/, ...             (รายการไฟล์ที่ต้องใช้อยู่ใน PROVENANCE.md)
├── smoketest/GlSmoke.java            โปรแกรม Java ทดสอบ OpenGL (ไม่มีเนื้อหาของ Mojang)
├── tools/{check-licenses.sh, check-16kb.sh}
├── .github/workflows/android.yml
└── docs/m1-results.md                ผลวัดจากผู้ใช้ + คำตัดสิน go/no-go
```

---

### Task 1: โครงโปรเจกต์ Android + build ผ่าน

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/kotlin/com/xenoorigin/xenion/MainActivity.kt`, `.gitignore`, `.github/workflows/android.yml`, `tools/check-16kb.sh`
- Test: `tools/check-16kb.sh` (สคริปต์ตรวจ), `./gradlew assembleDebug`

**Interfaces:**
- Produces: `app` module package `com.xenoorigin.xenion`; `tools/check-16kb.sh <apk>` คืน exit 0 เมื่อทุก `.so` ใน APK มี LOAD alignment 0x4000 ไม่เช่นนั้น exit 1 พร้อมชื่อไฟล์ที่ผิด

- [ ] **Step 1: เขียน `tools/check-16kb.sh` (ทดสอบก่อน)** — แตก APK, ใช้ `llvm-readelf -lW` ตรวจทุก `lib/arm64-v8a/*.so`; รันกับ APK ทดลอง `/tmp/claude-0/s/993217508331/scratchpad/apk/build/xe-spike-v2.apk` ต้อง exit 0 และกับ `xe-spike.apk` รุ่นแรก (ไม่ได้ตั้ง 16 KB) ต้อง exit 1 (ยืนยันว่าสคริปต์จับของผิดได้จริง — ถ้าไฟล์ทดลองไม่อยู่แล้วให้สร้าง `.so` ตัวอย่างที่ align 4096 ด้วย clang)
- [ ] **Step 2: ตั้งค่า Gradle** — AGP + Kotlin ที่เข้ากับ compileSdk 34, `ndk { abiFilters += "arm64-v8a" }`, `MainActivity` แสดงข้อความ "Xenion Launcher" เท่านั้น; ใช้ Gradle wrapper 8.14.3
- [ ] **Step 3: รัน `./gradlew assembleDebug`** — คาดหวัง `BUILD SUCCESSFUL` และได้ `app/build/outputs/apk/debug/app-debug.apk`; ถ้าเครื่องนี้ดาวน์โหลด AGP จาก Google Maven ไม่ได้ ให้บันทึกในรายงานแล้วใช้ GitHub Actions เป็นตัว build แทน (workflow ในขั้นถัดไป)
- [ ] **Step 4: เขียน `.github/workflows/android.yml`** — ติดตั้ง JDK 17, Android SDK, NDK r27, Rust target `aarch64-linux-android`; รัน `assembleDebug` + `tools/check-16kb.sh`; อัปโหลด APK เป็น artifact (keystore ทดสอบสร้างใน CI เท่านั้น ไม่ commit)
- [ ] **Step 5: Commit** — `git init` แล้ว `git add -A && git commit -m "chore: android project skeleton"`

---

### Task 2: Rust core + JNI ต่อเข้าแอป

**Files:**
- Create: `core/Cargo.toml`, `core/src/lib.rs`, `core/src/error.rs`, `core/src/jni_bridge.rs`, `app/src/main/kotlin/com/xenoorigin/xenion/core/XenionCore.kt`
- Modify: `app/build.gradle.kts` (task คอมไพล์ Rust แล้วคัดลอก `libxenion_core.so` ไป `jniLibs/arm64-v8a`; ตั้ง `RUSTFLAGS=-C link-arg=-Wl,-z,max-page-size=16384`)
- Test: `core/src/lib.rs` (unit test), `tools/check-16kb.sh`

**Interfaces:**
- Produces (Rust): `pub fn core_version() -> &'static str` (คืน `env!("CARGO_PKG_VERSION")`); `pub enum CoreError { Network(String), Corrupt(String), Disk{needed_mb:u64,free_mb:u64}, Io(String), Unsupported(String) }` ที่ `impl Display` เป็นข้อความภาษาไทย
- Produces (Kotlin): `object XenionCore { external fun coreVersion(): String }`

- [ ] **Step 1: เขียน test** `core_version_is_semver` ใน `lib.rs`: `assert!(core_version().split('.').count() == 3)`; และ `core_error_messages_are_thai`: `format!("{}", CoreError::Corrupt("x".into()))` ต้องมีอักษรไทยอย่างน้อยหนึ่งตัว (`c.is_ascii() == false` ใดๆ)
- [ ] **Step 2: รัน `cargo test -p xenion-core`** — คาดหวัง FAIL (ยังไม่มีฟังก์ชัน)
- [ ] **Step 3: implement** `core_version`, `CoreError` และ JNI `Java_com_xenoorigin_xenion_core_XenionCore_coreVersion` ใน `jni_bridge.rs`
- [ ] **Step 4: รัน `cargo test`** — คาดหวัง PASS 2 tests
- [ ] **Step 5: ผูกเข้า Gradle และให้ `MainActivity` แสดง `XenionCore.coreVersion()`** — `./gradlew assembleDebug` แล้ว `tools/check-16kb.sh app-debug.apk` ต้อง exit 0
- [ ] **Step 6: Commit** — `feat(core): rust core with jni bridge`

---

### Task 3: ติดตั้ง JRE (ดาวน์โหลด + ตรวจ + แตกไฟล์) — Review Focus ข้อ 1, 2

**Files:**
- Create: `core/src/jre.rs`, `core/tests/jre_install.rs`
- Modify: `core/src/jni_bridge.rs` (เพิ่ม `ensureJre`), `XenionCore.kt`, `MainActivity.kt` (ปุ่ม "ติดตั้ง Java" + แถบสถานะ)

**Interfaces:**
- Consumes: `CoreError` (Task 2)
- Produces:
  ```rust
  pub struct JreSpec { pub major: u32, pub url: String, pub sha256: Option<String> }
  pub struct Progress { pub phase: Phase, pub done_bytes: u64, pub total_bytes: Option<u64> } // Phase::{Downloading,Verifying,Extracting,Done}
  pub fn ensure_jre(spec: &JreSpec, dest: &Path, free_mb: u64, on_progress: &dyn Fn(Progress)) -> Result<PathBuf, CoreError>
  pub fn default_jre_spec(major: u32) -> JreSpec   // url รูปแบบ https://github.com/AngelAuraMC/angelauramc-openjdk-build/releases/download/download_jre{major}/jre{major}-android-arm64.tar.xz
  ```
  คืนค่าเป็น path ของ JRE ที่พร้อมใช้ (`dest/lib/libjli.so` มีอยู่ + ไฟล์ `dest/.installed`)

- [ ] **Step 1: เขียน tests** ใน `core/tests/jre_install.rs` ใช้เซิร์ฟเวอร์ HTTP ในเครื่อง (dev-dep `tiny_http`) เสิร์ฟไฟล์ตัวอย่าง:
  - `ensure_jre_installs_and_marks`: เสิร์ฟ tar.xz เล็กที่มี `lib/libjli.so` → `Ok(path)`, `dest/.installed` มีอยู่
  - `ensure_jre_is_idempotent`: เรียกซ้ำหลังติดตั้งแล้ว → จำนวนคำขอเครือข่ายเพิ่ม 0
  - `ensure_jre_rejects_truncated_archive`: เสิร์ฟครึ่งไฟล์ → `Err(CoreError::Corrupt(_))`, และ `dest/.installed` **ไม่มี**
  - `ensure_jre_rejects_hash_mismatch`: `sha256: Some("00…")` ไม่ตรง → `Err(CoreError::Corrupt(_))`
  - `ensure_jre_refuses_when_disk_too_small`: `free_mb = 50`, ไฟล์ประกาศขนาดแตก 133 MB → `Err(CoreError::Disk{needed_mb, free_mb: 50})` โดย **ยังไม่มีคำขอ GET ของตัวไฟล์** (ตรวจจาก counter ของเซิร์ฟเวอร์; ใช้ HEAD/Content-Length และค่าประมาณขนาดแตก = 5 × ขนาดไฟล์บีบอัด)
  - `ensure_jre_rejects_path_traversal`: tar ที่มีรายการ `../evil` → ไม่สร้างไฟล์นอก `dest`
- [ ] **Step 2: รัน `cargo test -p xenion-core --test jre_install`** — คาดหวัง FAIL
- [ ] **Step 3: implement `ensure_jre`** — ดาวน์โหลดลงไฟล์ชั่วคราวใน `dest.parent()` แล้วค่อยแตกไปโฟลเดอร์ชั่วคราว ตรวจ `lib/libjli.so` แล้ว `rename` เป็น `dest` + เขียน `.installed` เป็นขั้นสุดท้าย (ไม่เคยทิ้งสถานะครึ่งๆ กลางๆ ที่ดูเหมือนติดตั้งแล้ว); ใช้ `xz2` + `tar` (`Archive::unpack` ข้ามพาธอันตรายให้)
- [ ] **Step 4: รัน tests** — คาดหวัง PASS ทั้ง 6
- [ ] **Step 5: ต่อ JNI + ปุ่มใน `MainActivity`** (ส่ง `free_mb` จาก `StatFs`; ข้อความผิดพลาดใช้ `CoreError` Display)
- [ ] **Step 6: Commit** — `feat(core): jre installer with verification`

---

### Task 4: คำนวณค่าหน่วยความจำของ Java — Review Focus ข้อ 3

**Files:**
- Create: `core/src/memory.rs`
- Test: `core/src/memory.rs` (unit tests)

**Interfaces:**
- Produces: `pub fn default_heap_mb(total_ram_mb: u64) -> u64`

ค่าตัวเลขจริงยังไม่ถูกกำหนดโดยสเปก (ต้องวัดบนเครื่อง) งานนี้กำหนด **ข้อจำกัดที่ต้องจริงเสมอ** ไม่ใช่ตัวเลขสุดท้าย

- [ ] **Step 1: เขียน tests**:
  - `heap_never_exceeds_half_of_ram`: สำหรับ `ram ∈ {2048,3072,4096,6144,8192,12288}` → `default_heap_mb(ram) <= ram / 2`
  - `heap_has_floor`: สำหรับ `ram >= 2048` → `>= 512`
  - `heap_is_monotonic`: ลำดับ ram ข้างบนให้ heap ไม่ลดลง
  - `heap_handles_tiny_or_zero_ram`: `default_heap_mb(0)` และ `default_heap_mb(512)` ไม่ panic และคืนค่า `<= ram` ถ้า `ram > 0`, คืน `256` ถ้า `ram == 0` (ค่าสำรองตอนอ่านแรมไม่ได้)
- [ ] **Step 2: รัน** `cargo test -p xenion-core memory` — คาดหวัง FAIL
- [ ] **Step 3: implement** เป็นสัดส่วนของแรม (เริ่มที่ 40%) ที่ถูกจำกัดด้วยเพดานครึ่งหนึ่งของแรมและพื้น 512 MB; เก็บตัวเลขเป็น `const` ชื่อชัดเจนเพื่อปรับตามผลวัด
- [ ] **Step 4: รัน** — คาดหวัง PASS
- [ ] **Step 5: Commit** — `feat(core): heap sizing rule`

---

### Task 5: คัดลอกเครื่องยนต์จาก Amethyst + ทดสอบ OpenGL ด้วยโปรแกรมที่ไม่มีเนื้อหา Mojang — Review Focus ข้อ 5

**Files:**
- Create: `engine/LICENSE`, `engine/NOTICE.md`, `engine/PROVENANCE.md`, `engine/jni/**`, `engine/lwjgl/**`, `smoketest/GlSmoke.java`, `tools/check-licenses.sh`, `app/src/main/kotlin/com/xenoorigin/xenion/GameActivity.kt`
- Modify: `app/build.gradle.kts` (ndk-build ของ `engine/jni`), `AndroidManifest.xml` (`GameActivity` ใช้ `android:process=":game"`, `launchMode="singleTask"`, `configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden"`)

**Interfaces:**
- Consumes: `ensure_jre` (Task 3), `default_heap_mb` (Task 4)
- Produces: `GameActivity` รับ extra `renderer: String` และ `mainClass: String` + `classpath: String` แล้วเปิด JVM ใน `:game`; `tools/check-licenses.sh` คืน exit 0 เมื่อมี `engine/LICENSE`, `engine/NOTICE.md`, `engine/PROVENANCE.md` และ `PROVENANCE.md` ระบุ commit `9423d6054115767b56de7ed0b83ed18fc1eba3c2`

หมายเหตุสำหรับผู้สร้าง: โค้ด JNI ของ Amethyst ผูกกับชื่อแพ็กเกจ `net.kdt.pojavlaunch` และคลาสอย่าง `CallbackBridge` ให้เก็บคลาส Java ขั้นต่ำเหล่านั้นไว้ใน `engine/` ตามชื่อเดิม **อย่าเปลี่ยนชื่อแพ็กเกจของโค้ดที่คัดลอก** (จะทำให้ JNI หาฟังก์ชันไม่เจอ) ส่วนรายชื่อ renderer ให้ดึงจากรีจิสทรีของ Amethyst ที่ commit ที่ pin ไว้ แล้วทำ `enum Renderer` ใน Kotlin จากรายชื่อนั้น (ผม**ยังไม่ยืนยัน**ชื่อทั้งหมด จากโค้ดที่เห็นมี `opengles3_ltw`, `opengles2` และตัวเลือก MobileGlues)

- [ ] **Step 1: เขียน `tools/check-licenses.sh` และรันให้ FAIL** (ยังไม่มีโฟลเดอร์ `engine/`)
- [ ] **Step 2: คัดลอกไฟล์ที่จำเป็นจาก `/home/user/angelaura/Amethyst-Android` เข้า `engine/`** บันทึกทุกไฟล์ที่คัดลอกและทุกการแก้ไขใน `PROVENANCE.md`; ใส่ `LICENSE` (LGPLv3 ต้นฉบับ) และ `NOTICE.md` (บอกว่ามาจากไหน ใครเป็นเจ้าของ ผู้ใช้แก้อะไร)
- [ ] **Step 3: รัน `tools/check-licenses.sh`** — คาดหวัง exit 0
- [ ] **Step 4: เขียน `smoketest/GlSmoke.java`** — ใช้ LWJGL GLFW สร้างหน้าต่าง ล้างพื้นหลังเป็นสีน้ำเงินเข้มและวาดสามเหลี่ยมหนึ่งรูป 600 เฟรม พิมพ์ `FRAME_MS avg=… p95=…` และ `GL_RENDERER=…` ลง stdout จบด้วย `SMOKE_OK` (ไม่มีไฟล์/ชื่อ/เนื้อหาของ Minecraft)
- [ ] **Step 5: ทำ `GameActivity`** — เรียก `ensure_jre`, ตั้ง env และ `-Xmx` จาก `default_heap_mb` (อ่านแรมจาก `ActivityManager.MemoryInfo.totalMem`), เปิด JVM ใน `:game` ด้วยวิธีเดียวกับแอปทดลองรอบ 2 (`dlopen` + `JLI_Launch`) แล้วรัน `GlSmoke`
- [ ] **Step 6: build และตรวจ** — `./gradlew assembleDebug` → `tools/check-16kb.sh app-debug.apk` ต้อง exit 0
- [ ] **Step 7: ทดสอบบนเครื่องจริง (ผู้ใช้)** — ผู้ใช้เปิดแอป กด "ทดสอบกราฟิก" แล้วสลับไปแอปอื่นและกลับมา, หมุนจอ; ผลที่ผ่านคือเห็นสามเหลี่ยม, log มี `SMOKE_OK`, และ `adb`-less ตรวจได้ว่าไม่มี process `:game` ซ้ำ (แอปแสดงจำนวน process ของตัวเองจาก `ActivityManager.runningAppProcesses` ในหน้า log) — ลอง renderer ทุกตัวในรายการ แล้วบันทึกค่า `FRAME_MS` ของแต่ละตัว
- [ ] **Step 8: Commit** — `feat(engine): vendor amethyst engine and gl smoke test`

---

### Task 6: ดาวน์โหลดไฟล์เกมจาก Mojang + ตรวจ SHA-1 — Review Focus ข้อ 1

**Files:**
- Create: `core/src/mojang.rs`, `core/tests/download_verify.rs`
- Modify: `core/src/jni_bridge.rs`, `XenionCore.kt`, `MainActivity.kt` (ช่องเลือกเวอร์ชัน + ปุ่ม "ดาวน์โหลดเกม")

**Interfaces:**
- Consumes: `CoreError`, `Progress` (Task 2, 3)
- Produces:
  ```rust
  pub struct VersionRef { pub id: String, pub url: String, pub sha1: String }
  pub struct VersionJson { /* ฟิลด์ที่ใช้: id, mainClass, assetIndex{id,url,sha1}, downloads.client{url,sha1}, libraries[], javaVersion.majorVersion, arguments */ }
  pub fn fetch_manifest(base: &str) -> Result<Vec<VersionRef>, CoreError>
  pub fn fetch_version(r: &VersionRef) -> Result<VersionJson, CoreError>
  pub fn download_game(v: &VersionJson, game_dir: &Path, free_mb: u64, on_progress: &dyn Fn(Progress)) -> Result<(), CoreError>
  pub fn required_java_major(v: &VersionJson) -> u32   // ใช้ javaVersion.majorVersion ตามที่ Mojang ระบุ (แก้ปัญหา "Java ที่ต้องใช้" ในสเปกหัวข้อ 3)
  ```
  กฎ library ต่อ OS/arch ให้ทำตามพฤติกรรมของ Amethyst (ดู `Tools.java` ใน commit ที่ pin) และบันทึกสิ่งที่ต่างใน `PROVENANCE.md` ถ้าเอามาตรงๆ

- [ ] **Step 1: เขียน tests** ด้วยเซิร์ฟเวอร์จำลอง:
  - `download_game_verifies_sha1`: ไฟล์ถูกต้อง → `Ok`
  - `download_game_deletes_and_errors_on_sha1_mismatch`: ไฟล์ผิด 1 ไฟล์ → `Err(CoreError::Corrupt(_))` และไฟล์นั้น **ไม่เหลืออยู่** บนดิสก์
  - `download_game_skips_files_already_valid`: รันซ้ำ → คำขอเครือข่ายเพิ่ม 0
  - `download_game_refuses_when_disk_too_small`
  - `required_java_major_reads_mojang_field`: JSON ตัวอย่างที่มี `"javaVersion":{"majorVersion":21}` → `21`
- [ ] **Step 2: รัน** `cargo test -p xenion-core --test download_verify` — คาดหวัง FAIL
- [ ] **Step 3: implement** ตามลายเซ็นข้างบน; ดาวน์โหลดไฟล์ละหนึ่ง ตรวจ SHA-1 ทันที เขียนผ่านไฟล์ชั่วคราวแล้ว rename
- [ ] **Step 4: รัน tests** — คาดหวัง PASS ทั้ง 5
- [ ] **Step 5: ทดสอบกับเซิร์ฟเวอร์จริงแบบเบา** — เขียน test ที่ถูกมาร์ก `#[ignore]` ชื่อ `live_manifest_has_latest_release` เรียก `fetch_manifest` จริง; ผมรันด้วย `cargo test -- --ignored` และคาดหวังได้รายการเวอร์ชัน > 900 (ตรงกับที่เห็นรอบทดลอง: 929)
- [ ] **Step 6: Commit** — `feat(core): mojang version download with sha1 verification`

---

### Task 7: เปิด Minecraft ให้ถึงหน้าเมนูหลัก + จำแนกสาเหตุที่เกมจบ — Review Focus ข้อ 4

**Files:**
- Create: `core/src/launch.rs`, `core/src/exit.rs`
- Modify: `core/src/jni_bridge.rs`, `GameActivity.kt`, `MainActivity.kt` (ปุ่ม "เปิดเกม", ปุ่ม "ส่งออก log")

**Interfaces:**
- Consumes: `VersionJson`, `required_java_major` (Task 6), `ensure_jre`/`default_jre_spec` (Task 3), `default_heap_mb` (Task 4), `GameActivity` (Task 5)
- Produces:
  ```rust
  pub struct LaunchPlan { pub java_major: u32, pub jvm_args: Vec<String>, pub main_class: String, pub game_args: Vec<String>, pub classpath: Vec<PathBuf> }
  pub fn build_launch_plan(v: &VersionJson, game_dir: &Path, total_ram_mb: u64, username: &str) -> LaunchPlan
  pub enum ExitKind { Normal, OutOfMemory, NativeCrash, KilledBySystem, Unknown }
  pub fn classify_exit(log_tail: &str, exit_code: Option<i32>) -> ExitKind
  pub fn thai_message(kind: &ExitKind) -> &'static str
  ```

- [ ] **Step 1: เขียน tests** ใน `launch.rs`/`exit.rs`:
  - `plan_uses_heap_rule`: `build_launch_plan(.., total_ram_mb=4096, ..).jvm_args` มี `format!("-Xmx{}M", default_heap_mb(4096))`
  - `plan_offline_session_uses_given_username`: `game_args` มี `--username XenionTester`
  - `plan_uses_mojang_main_class`: `main_class == v.mainClass`
  - `classify_exit("java.lang.OutOfMemoryError: Java heap space", Some(1)) == ExitKind::OutOfMemory`
  - `classify_exit("# A fatal error has been detected by the Java Runtime Environment:\n#  SIGSEGV", None) == ExitKind::NativeCrash`
  - `classify_exit("", Some(0)) == ExitKind::Normal`
  - `classify_exit("", None) == ExitKind::KilledBySystem` (ไม่มี exit code และไม่มีร่องรอยใน log = โดนระบบฆ่า เช่น แรมหมด)
  - `thai_message_is_nonempty_thai_for_every_kind`
- [ ] **Step 2: รัน** `cargo test -p xenion-core launch exit` — คาดหวัง FAIL
- [ ] **Step 3: implement** ทั้งสองไฟล์; `GameActivity` เมื่อ process `:game` จบ ให้เมนบอกผู้ใช้ข้อความจาก `thai_message` และชี้ไปที่ปุ่ม "ส่งออก log" (ไฟล์ log รวม stdout ของเกม + `hs_err` ถ้ามี)
- [ ] **Step 4: รัน tests** — คาดหวัง PASS ทั้ง 8
- [ ] **Step 5: ทดสอบบนเครื่องจริง (ผู้ใช้, เจ้าของเกมที่ซื้อแล้ว)** — ติดตั้ง JRE ตามที่ `required_java_major` ของเวอร์ชันที่เลือก → ดาวน์โหลดเกม → เปิดเกม ปล่อยทิ้งไว้ที่หน้าเมนูหลัก 60 วินาที; ผ่านเมื่อเห็นเมนูหลัก Minecraft และเกมไม่ล่ม; แคปหน้าจอ + ส่งออก log ให้ผม
- [ ] **Step 6: Commit** — `feat: launch minecraft to main menu with exit classification`

---

### Task 8: สรุปผล M1 และตัดสิน go/no-go

**Files:**
- Create: `docs/m1-results.md`

- [ ] **Step 1: กรอกตาราง** ผลต่อ renderer (ชื่อ renderer, ขึ้นภาพหรือไม่, `FRAME_MS avg/p95` จาก Task 5, ขึ้นเมนูหลัก Minecraft หรือไม่, สาเหตุล่มถ้ามี) จากข้อมูลที่ผู้ใช้ส่ง พร้อมสเปกเครื่อง (ชิป/แรมจากหน้าแรกของแอปทดลอง)
- [ ] **Step 2: เขียนข้อเสนอ** ตามเกณฑ์ในสเปกหัวข้อ 6: **ผ่าน** = เห็นเมนูหลัก Minecraft และวัด FPS ได้อย่างน้อยหนึ่ง renderer; **ไม่ผ่าน** = เสนอทางเลือก (ลอง renderer อื่น หรือเปลี่ยนเป็นแนวทาง A/B เก็บ Rust core ไว้ใช้ต่อ) และ **หยุดรอผู้ใช้ตัดสินใจ** ไม่เริ่ม M2
- [ ] **Step 3: Commit** — `docs: m1 results`

---

## Self-Review (ทำเองแล้ว)

- **Spec coverage:** M1 (สเปกหัวข้อ 6) → Task 5–8; Rust core/ชั้นสถาปัตยกรรม (หัวข้อ 5) → Task 2–4, 6–7; ความเสี่ยงเรื่องแรม/ความร้อน (หัวข้อ 9–10) → Task 4 (กฎ heap) และ Task 5 (วัด FRAME_MS ต่อ renderer); เรื่อง "Java ที่ต้องใช้" (หัวข้อ 3 ที่ยังไม่ยืนยัน) → `required_java_major` ใน Task 6; 16 KB alignment → Task 1–2 + `check-16kb.sh`; license (หัวข้อ 3, 9) → `engine/` แยก + `check-licenses.sh`. ส่วนที่ **จงใจไม่อยู่ในแผนนี้**: ล็อกอิน (M2), ปุ่มควบคุม (M3), มอด (M4), ธีมเต็ม + หน้าตั้งค่า (M5), เว็บ (M6), iOS (M7) — ใช้ M1 ตัดสินก่อน
- **Type consistency:** `CoreError`, `Progress`, `default_heap_mb`, `ensure_jre`, `VersionJson`, `required_java_major`, `LaunchPlan`, `ExitKind` ใช้ชื่อเดียวกันทุกงาน
- **ที่ผมยังไม่ยืนยัน (ผู้สร้างต้องตรวจเอง):** รายชื่อ renderer ที่แน่นอนใน Amethyst, เวอร์ชัน AGP/Kotlin ที่เข้ากัน, ว่าเครื่องนี้ดาวน์โหลด Gradle/AGP ได้ไหม (ถ้าไม่ได้ใช้ GitHub Actions), และ license ของไลบรารีสำเร็จรูปแต่ละตัวใน `engine/` ที่อาจไม่ใช่ LGPLv3 ล้วน (ต้องบันทึกใน `NOTICE.md` ตามจริง)
