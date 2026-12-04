plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.xenoorigin.xenion"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.xenoorigin.xenion"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0-m1"
        ndk { abiFilters += "arm64-v8a" }
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging {
        jniLibs { useLegacyPackaging = true }
    }
}

// ---- Rust core: คอมไพล์ด้วย cargo แล้วใส่ .so เข้า APK (arm64, จัดตำแหน่ง 16 KB) ----
val ndkHome: String = System.getenv("ANDROID_NDK_HOME")
    ?: error("ตั้งค่า ANDROID_NDK_HOME ให้ชี้ไปที่ Android NDK r27 ก่อน build")
val ndkBin = "$ndkHome/toolchains/llvm/prebuilt/${if (System.getProperty("os.name").contains("Mac")) "darwin-x86_64" else "linux-x86_64"}/bin"

val buildRustCore = tasks.register<Exec>("buildRustCore") {
    workingDir = rootProject.projectDir
    environment("CC_aarch64_linux_android", "$ndkBin/aarch64-linux-android24-clang")
    environment("AR_aarch64_linux_android", "$ndkBin/llvm-ar")
    environment("CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER", "$ndkBin/aarch64-linux-android24-clang")
    environment("RUSTFLAGS", "-C link-arg=-Wl,-z,max-page-size=16384")
    commandLine("cargo", "build", "--release", "--target", "aarch64-linux-android", "-p", "xenion-core")
    inputs.dir(rootProject.file("core/src"))
    inputs.file(rootProject.file("core/Cargo.toml"))
    outputs.file(rootProject.file("target/aarch64-linux-android/release/libxenion_core.so"))
}

val copyRustCore = tasks.register<Copy>("copyRustCore") {
    dependsOn(buildRustCore)
    from(rootProject.file("target/aarch64-linux-android/release/libxenion_core.so"))
    into(layout.buildDirectory.dir("rustJniLibs/arm64-v8a"))
}

android.sourceSets.getByName("main").jniLibs.srcDir(layout.buildDirectory.dir("rustJniLibs"))
tasks.matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }
    .configureEach { dependsOn(copyRustCore) }
