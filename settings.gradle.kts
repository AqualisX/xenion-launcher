pluginManagement {
    repositories {
        google()
        // กระจก Maven Central ของ Google (ใช้เมื่อ Maven Central จำกัดจำนวนคำขอ)
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        // กระจก Maven Central ของ Google (ใช้เมื่อ Maven Central จำกัดจำนวนคำขอ)
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        maven("https://jitpack.io")
    }
}
rootProject.name = "xenion-launcher"
include(":app")
include(":engine")
include(":androidnsbypass")
project(":androidnsbypass").projectDir = file("third_party/amethyst/androidnsbypass")
