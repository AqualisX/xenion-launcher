plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.xenoorigin.xenion"
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Tests must never reach a real server (they once filled it with made-up wallets and players
            // online): every outside address goes to a dead end. Robolectric may still fetch its own jars.
            System.getProperty("https.proxyHost")?.let { host ->
                it.systemProperty("robolectric.dependency.proxy.host", host)
                it.systemProperty("robolectric.dependency.proxy.port", System.getProperty("https.proxyPort") ?: "443")
            }
            for (s in listOf("http", "https")) { it.systemProperty("$s.proxyHost", "127.0.0.1"); it.systemProperty("$s.proxyPort", "9") }
            it.systemProperty("http.nonProxyHosts", "localhost|127.0.0.1|*.maven.org")
        }
    }
    compileSdk = 37

    defaultConfig {
        applicationId = "com.xenoorigin.xenion"
        minSdk = 31
        targetSdk = 34
        versionCode = 129
        versionName = "3.0.0"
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
        // Google sign-in: the public *Web* OAuth client ID (not a secret; the client secret lives only in Supabase).
        val googleClientId = System.getenv("XENION_GOOGLE_CLIENT_ID")?.takeIf { it.isNotBlank() }
            ?: "501659253304-2u7lbrkdp43444heeii7qdkjgv3upon8.apps.googleusercontent.com"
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
        // the Shop: unlimited coins and free buys, kept on the phone only. It never touches the
        // server wallet, so nothing bought here is real or shown to other players. All the rest works as in the real app.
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
    // Voice in the lobby: WebRTC (BSD), phone to phone
    implementation("io.github.webrtc-sdk:android:150.7871.10")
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

// ---- Fenix Client in the game (Fabric mod, client-mod/): its own Gradle build and wrapper, shipped inside the APK ----
val clientModGames = listOf("1.21.11", "26.1.2", "26.2", "26.3", "26.4.1")
val buildClientMod = tasks.register<Exec>("buildClientMod") {
    // the 26.x jars need JDK 25: CI installs it next to 21 (see client-mod/gradle.properties)
    workingDir = rootProject.file("client-mod")
    commandLine(listOf(rootProject.file("client-mod/" + if (System.getProperty("os.name").startsWith("Windows")) "gradlew.bat" else "gradlew").absolutePath) +
        clientModGames.map { ":v${it.replace('.', '_')}:build" } + listOf("--console=plain", "-q"))
    inputs.dir(rootProject.file("client-mod/src"))
    inputs.dir(rootProject.file("client-mod/versions")).withPropertyName("versions")
        .ignoreEmptyDirectories()
    inputs.files(rootProject.file("client-mod/build.gradle"), rootProject.file("client-mod/settings.gradle"),
        rootProject.file("client-mod/gradle.properties"), rootProject.file("client-mod/gradle/wrapper/gradle-wrapper.properties"))
    for (v in clientModGames) outputs.dir(rootProject.file("client-mod/versions/$v/build/libs"))
}

// only the jars for the version in client-mod/gradle.properties: older builds may still sit in build/libs
val clientModVersion = Regex("""(?m)^mod_version=(\S+)""")
    .find(rootProject.file("client-mod/gradle.properties").readText())!!.groupValues[1]

// one jar per game version; engine/ClientMod.kt picks the asset that matches the game
val copyClientMod = tasks.register<Copy>("copyClientMod") {
    dependsOn(buildClientMod)
    for (v in clientModGames) from(rootProject.file("client-mod/versions/$v/build/libs")) {
        val name = if (v == "1.21.11") "xenion-client" else "xenion-client-$v"
        include("$name-$clientModVersion.jar")
        rename { "$name.jar" }
    }
    into(layout.buildDirectory.dir("clientModAssets"))
}

// the auras' maths, the same file the game compiles
android.sourceSets.getByName("main").java.srcDir(rootProject.file("client-mod/src/shared/java"))

android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("clientModAssets").get().asFile)
tasks.matching { (it.name.startsWith("merge") && it.name.endsWith("Assets")) || it.name.contains("lint", ignoreCase = true) }
    .configureEach { dependsOn(copyClientMod) }

// ---- Minecraft 26.x: looking around ----
// 26.x reads the mouse through SDL. The engine's own SDLMouse also tells the launcher when the game takes the
// mouse, and that is what turns a finger into the camera instead of a cursor. The engine's source has it, but
// the jar it ships doesn't, so build that one class here and ship the jar with it (the app's assets win over the engine's).
val lwjglFolder = rootProject.file("third_party/amethyst/app_pojavlauncher/src/main/assets/components/lwjgl3/3.4.1")
val lwjglNotes: Configuration = configurations.create("lwjglNotes")
dependencies { lwjglNotes("org.jspecify:jspecify:1.0.0") }

val compileSdlMouse = tasks.register<JavaCompile>("compileSdlMouse") {
    source(rootProject.file("third_party/amethyst/jre_lwjgl3glfw/lwjgl-3.4.1/src/main/java/org/lwjgl/sdl/SDLMouse.java"))
    classpath = files(listOf("lwjgl.jar", "lwjgl-sdl.jar", "lwjgl-3.4.1-merged-modules.jar").map { File(lwjglFolder, it) }) + lwjglNotes
    options.sourcepath = files()
    options.compilerArgs.add("-Xlint:-options")
    sourceCompatibility = "1.8"; targetCompatibility = "1.8"
    destinationDirectory = layout.buildDirectory.dir("sdlMouse")
}
val lwjglAssets = layout.buildDirectory.dir("lwjglAssets")
val patchLwjglSdl = tasks.register<Zip>("patchLwjglSdl") {
    val made = compileSdlMouse.flatMap { it.destinationDirectory }
    from(zipTree(File(lwjglFolder, "lwjgl-sdl.jar"))) { exclude("org/lwjgl/sdl/SDLMouse.class", "org/lwjgl/sdl/SDLMouse$*.class") }
    from(made)
    archiveFileName = "lwjgl-sdl.jar"
    destinationDirectory = lwjglAssets.map { it.dir("components/lwjgl3/3.4.1") }
    isPreserveFileTimestamps = false; isReproducibleFileOrder = true
    // the engine unpacks the jars again when this text changes
    val was = File(lwjglFolder, "version"); val now = lwjglAssets.map { it.file("components/lwjgl3/3.4.1/version") }
    inputs.file(was); outputs.file(now)
    doLast { now.get().asFile.writeText(was.readText().trim() + "-look1") }
}
android.sourceSets.getByName("main").assets.srcDir(lwjglAssets.get().asFile)
tasks.matching { (it.name.startsWith("merge") && it.name.endsWith("Assets")) || it.name.contains("lint", ignoreCase = true) }
    .configureEach { dependsOn(patchLwjglSdl) }
tasks.withType<Test>().configureEach { dependsOn(patchLwjglSdl); systemProperty("fenix.lwjglSdl", lwjglAssets.get().file("components/lwjgl3/3.4.1/lwjgl-sdl.jar").asFile.path) }
