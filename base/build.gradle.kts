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

// H20: the part of the app that works without a Spotify login. These modules must keep building
// with no Spotify engine on their classpath (api-spotify and the hosts that drive the web player),
// so a local-first build stays possible. CI runs this; a dependency that crosses fails it.
val engineFreeModules = listOf(":api", ":catalog", ":extensions", ":automix", ":handoff", ":pass")
val spotifyEngineModules = setOf(":api-spotify", ":host-cdp", ":host-android")
val engineFreeProblems = objects.listProperty(String::class.java)
gradle.projectsEvaluated {
    fun projectDeps(path: String): Set<String> = rootProject.project(path).configurations
        .flatMap { it.dependencies.withType(ProjectDependency::class.java) }.map { it.path }.toSet()
    engineFreeModules.forEach { start ->
        val seen = mutableSetOf<String>()
        val todo = ArrayDeque(listOf(start))
        while (todo.isNotEmpty()) {
            val p = todo.removeFirst()
            if (!seen.add(p)) continue
            projectDeps(p).forEach { d ->
                if (d in spotifyEngineModules) engineFreeProblems.add("$start reaches $d through $p")
                else todo.addLast(d)
            }
        }
    }
}
tasks.register("engineFreeCheck") {
    group = "verification"
    description = "Builds the modules that must work without the Spotify engine, and checks none depends on it."
    dependsOn(engineFreeModules.map { "$it:assemble" })
    val problems = engineFreeProblems
    doLast {
        val found = problems.get()
        if (found.isNotEmpty()) throw GradleException("Spotify engine reached from an engine-free module:\n" + found.joinToString("\n"))
    }
}
