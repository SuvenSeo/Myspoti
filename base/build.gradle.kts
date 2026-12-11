plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
}

// Plain JVM test modules fork too, one JVM per two cores.
subprojects {
    tasks.withType<Test>().configureEach {
        maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1)
    }
}

// Every module's unit tests in one task: CI, README, CONTRIBUTING and tools/qa.py all run this.
// :host-cdp:test is a live suite against a real Spotify session (off unless -Dmyspoti.cdp), so it stays out.
// :desktop stays out too: it no longer compiles against api-spotify and is not part of the Android release.
tasks.register("unitTests") {
    group = "verification"
    description = "Runs the unit tests of every module."
    dependsOn(
        ":app:testDebugUnitTest", ":host-android:testDebugUnitTest", ":api-spotify:test", ":extensions:test",
        ":extensions-cli:test", ":automix:test", ":catalog:test", ":engine:jvmTest", ":pass:test",
    )
}
