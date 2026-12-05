// The native engine's platform seams on a desktop (Linux, Windows): HTTP and the dealer socket on
// OkHttp, and the DRM player as a small EME page in the user's own Chrome or Chromium (its
// Widevine module decrypts; the engine hands it the segments and the licence). No Android code.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":engine"))
    // The page's tokens (SpotifyHttp.credentials) and the Chrome it drives (CdpHost), for the live run.
    implementation(project(":host-cdp"))
    implementation(libs.okhttp)
    implementation(libs.coroutines.core)
    implementation(libs.serialization.json)
}

// `./gradlew :engine-desktop:live -Pcdp=http://127.0.0.1:9333 -Puri=spotify:track:… [-Pseconds=20]`:
// plays through the engine in a Chrome already signed in, and prints what happens.
tasks.register<JavaExec>("live") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("app.myspoti.engine.desktop.EngineLiveKt")
    args(
        providers.gradleProperty("cdp").getOrElse("http://127.0.0.1:9222"),
        providers.gradleProperty("uri").getOrElse(""),
        providers.gradleProperty("seconds").getOrElse("20"),
        providers.gradleProperty("script").getOrElse(""),
    )
}
