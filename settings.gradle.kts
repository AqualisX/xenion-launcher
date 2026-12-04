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
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // กระจก Maven Central ของ Google (ใช้เมื่อ Maven Central จำกัดจำนวนคำขอ)
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "xenion-launcher"
include(":app")
