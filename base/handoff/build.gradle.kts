// The phone ↔ desktop handoff protocol: the resume point, its JSON form, the pairing and
// ownership rules, and the mDNS name both ends look for. No Android, so the desktop client and
// the app's unit tests read the same code.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(libs.serialization.json)
}
