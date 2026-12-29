plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.xenoorigin.xenion"
    testOptions { unitTests.isIncludeAndroidResources = true }
    compileSdk = 37

    defaultConfig {
        applicationId = "com.xenoorigin.xenion"
        minSdk = 31
        targetSdk = 34
        versionCode = 128
        versionName = "2.30.5"
        ndk { abiFilters += "arm64-v8a" }
        // Client ID ของแอปบน Azure (ไม่ใช่ความลับ) — ใส่ผ่าน env XENION_MS_CLIENT_ID หรือ gradle property xenion.msClientId
        val msClientId = System.getenv("XENION_MS_CLIENT_ID") ?: (project.findProperty("xenion.msClientId") as String?) ?: ""
        buildConfigField("String", "MS_CLIENT_ID", "\"$msClientId\"")
        // Fenix player list (Supabase). The publishable key is meant to be public: the table is only
        // reachable through its claim/lookup/forget functions (see supabase/).
        val listUrl = System.getenv("XENION_AQUALIS_URL") ?: "https://hweucdzrpkgndroslwrb.supabase.co"
        val listKey = System.getenv("XENION_AQUALIS_KEY") ?: "sb_publishable_j2VdeZcP8dcyltFBSZ0neQ_iW2XPVw9"
        buildConfigField("String", "AQUALIS_URL", "\"$listUrl\"")
        buildConfigField("String", "AQUALIS_KEY", "\"$listKey\"")
        buildConfigField("boolean", "SANDBOX", "false")
        // Google sign-in: the public *Web* OAuth client ID (not a secret). Empty = the Google button is hidden.
        val googleClientId = System.getenv("XENION_GOOGLE_CLIENT_ID") ?: ""
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleClientId\"")
        manifestPlaceholders["appLabel"] = "Fenix Client"
    }

    // กุญแจเซ็นถาวร: อ่านจากตัวแปรแวดล้อม (ในเครื่อง build หรือ GitHub Actions secrets) ไม่เก็บใน repo
    val ks = System.getenv("XENION_KEYSTORE")
    signingConfigs {
        if (ks != null) create("release") {
            storeFile = file(ks)
            storePassword = System.getenv("XENION_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("XENION_KEY_ALIAS") ?: "xenion"
            keyPassword = System.getenv("XENION_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (ks != null) signingConfig = signingConfigs.getByName("release")
        }
        // "Fenix Test": a separate app (its own id and game folder, installs next to Fenix Client) for trying
        // the Shop: unlimited Aqua Coins and free buys, kept on the phone only. It never touches the
        // server wallet, so nothing bought here is real or shown to other players.
        create("sandbox") {
            initWith(getByName("release"))
            applicationIdSuffix = ".sandbox"
            versionNameSuffix = "-test"
            matchingFallbacks += listOf("release")
            buildConfigField("boolean", "SANDBOX", "true")
            manifestPlaceholders["appLabel"] = "Fenix Test"
            resValue("string", "storageProviderAuthorities", "com.xenoorigin.xenion.sandbox.scoped.gamefolder")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true; resValues = true }
    // The app runs on arm64 phones only (abiFilters above), so leave out the engine's LWJGL natives
    // for other CPUs (x86, x86_64, 32-bit arm): about 25 MB of the APK. The engine unpacks only the
    // folder for the phone's own CPU. The first part is the build tools' default list.
    androidResources {
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:<dir>_*:!CVS:!thumbs.db:!picasa.ini:!*~:!x86:!x86_64:!armeabi-v7a"
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
            pickFirsts += listOf("**/libbytehook.so", "**/libc++_shared.so", "**/libglxshim.so")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("com.squareup.okhttp3:okhttp:4.12.0") // WebSocket for the Fenix emote channel (Supabase Realtime)
    // Sign in with Google (Credential Manager); the ID token goes to Supabase Auth
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation(project(":engine")) // เครื่องยนต์เกม (Amethyst, LGPLv3)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // org.json จริงสำหรับเทสต์ (ของ Android ใน unit test เป็นแค่ stub)
    // screen pictures of the app in unit tests (Robolectric draws Compose on the JVM); only run with AQUALIS_SHOTS=dir
    testImplementation("org.robolectric:robolectric:4.14.1")
    // real OpenGL ES on the PC (Mesa), so tests can draw the 3D world and the player with the app's own code
    for (m in listOf("lwjgl", "lwjgl-opengles", "lwjgl-egl")) testImplementation("org.lwjgl:$m:3.3.6")
    for (m in listOf("lwjgl", "lwjgl-opengles")) testRuntimeOnly("org.lwjgl:$m:3.3.6:natives-linux")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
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

android.sourceSets.getByName("main").jniLibs.srcDir(layout.buildDirectory.dir("rustJniLibs").get().asFile)
tasks.matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }
    .configureEach { dependsOn(copyRustCore) }

// ---- Xenion Client (Fabric mod, client-mod/): build with its own Gradle build, ship inside the APK as an asset ----
val buildClientMod = tasks.register<Exec>("buildClientMod") {
    workingDir = rootProject.projectDir
    commandLine(rootProject.file(if (System.getProperty("os.name").startsWith("Windows")) "gradlew.bat" else "gradlew").absolutePath,
        "-p", "client-mod", ":v1_21_11:build", ":v26_3:build", "--console=plain", "-q",
        // the 26.3 jar needs JDK 25: CI installs it next to 21 (setup-java sets JAVA_HOME_25_X64)
        "-Porg.gradle.java.installations.fromEnv=JAVA_HOME_25_X64,JAVA_HOME_25_ARM64")
    inputs.dir(rootProject.file("client-mod/src"))
    inputs.dir(rootProject.file("client-mod/versions")).withPropertyName("versions")
        .ignoreEmptyDirectories()
    inputs.files(rootProject.file("client-mod/build.gradle"), rootProject.file("client-mod/settings.gradle"),
        rootProject.file("client-mod/gradle.properties"))
    outputs.dir(rootProject.file("client-mod/versions/1.21.11/build/libs"))
    outputs.dir(rootProject.file("client-mod/versions/26.3/build/libs"))
}

// only the jars for the version in client-mod/gradle.properties: older builds may still sit in build/libs
val clientModVersion = Regex("""(?m)^mod_version=(\S+)""")
    .find(rootProject.file("client-mod/gradle.properties").readText())!!.groupValues[1]

// one jar per game version; engine/ClientMod.kt picks the asset that matches the game
val copyClientMod = tasks.register<Copy>("copyClientMod") {
    dependsOn(buildClientMod)
    from(rootProject.file("client-mod/versions/1.21.11/build/libs")) {
        include("xenion-client-$clientModVersion.jar")
        rename { "xenion-client.jar" }
    }
    from(rootProject.file("client-mod/versions/26.3/build/libs")) {
        include("xenion-client-26.3-$clientModVersion.jar")
        rename { "xenion-client-26.3.jar" }
    }
    into(layout.buildDirectory.dir("clientModAssets"))
}

android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("clientModAssets").get().asFile)
tasks.matching { (it.name.startsWith("merge") && it.name.endsWith("Assets")) || it.name.contains("lint", ignoreCase = true) }
    .configureEach { dependsOn(copyClientMod) }
