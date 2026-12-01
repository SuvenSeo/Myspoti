// `myspoti-ext`: build, check and try Myspoti extensions on a computer. With --cdp it also
// reaches a real Spotify account through a desktop Chrome (:host-cdp), which :extensions itself
// never depends on.
//   ./gradlew :extensions-cli:run --args="run path/to/extension lyrics ..."
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass.set("app.myspoti.extensions.cli.RunKt")
    applicationName = "myspoti-ext"
}

// The starter extension `myspoti-ext init` copies lives once, in the repository (templates/), and
// is copied into this module's resources so the command works from the installed binary too. The
// copy also writes `index.txt`, the list of the template's files: a jar cannot be listed, and a
// template that grows a file must grow it in the command as well.
val templateResources = tasks.register<Sync>("templateResources") {
    from(rootProject.file("templates/extension")) { into("app/myspoti/extensions/cli/template") }
    from(rootProject.file("templates/extension-types/index.d.ts")) { into("app/myspoti/extensions/cli/template-types") }
    into(layout.buildDirectory.dir("generated/template"))
    val root = layout.buildDirectory.dir("generated/template/app/myspoti/extensions/cli/template")
    doLast {
        val dir = root.get().asFile
        dir.walkTopDown().filter { it.isFile }.map { it.relativeTo(dir).invariantSeparatorsPath }
            .filter { it != "index.txt" }.sorted().joinToString("\n")
            .let { dir.resolve("index.txt").writeText("$it\n") }
    }
}

sourceSets.main {
    resources.srcDir(templateResources)
}

dependencies {
    implementation(project(":extensions"))
    implementation(project(":host-cdp"))
    implementation(libs.serialization.json)
    implementation(libs.coroutines.core)
    testImplementation("junit:junit:4.13.2")
}
