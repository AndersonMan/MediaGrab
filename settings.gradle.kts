pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // JitPack heberge la librairie youtubedl-android (yt-dlp) + ffmpeg
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "MediaGrab"
include(":app")
