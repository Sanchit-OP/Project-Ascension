plugins {
    id("ascension.mod-conventions")
}

description = "The first loading window: opens before any mod loads, and hands over to NeoForge's if it cannot."

// NOT a mod, though it uses the mod conventions for its name, its version and NeoForge on the compile classpath.
// A jar that declares an ImmediateWindowProvider is loaded in FML's early service layer and never as a mod
// (docs/technical/start-screens.md section 3), so it has no neoforge.mods.toml and must name no Minecraft class:
// the game does not exist yet when it runs. Everything on screen after the hand-over is ascension-startscreens.
tasks.named<Jar>("jar") {
    manifest {
        attributes("Automatic-Module-Name" to "com.ascension.firstwindow")
    }
}

// --- Dev runs ----------------------------------------------------------------
//
// FML finds an early service by scanning <gameDir>/mods, in a dev run as in a real one, so the built jar goes there, and
// config/fml.toml names it. After syncDevMods, which empties that folder first. `-PnoFirstWindow` leaves the jar out while
// the config still names it: the "jar is missing" case.
val installFirstWindow = tasks.register("installFirstWindow") {
    group = "ascension"
    description = "Puts the first window's jar into run/client and names it in run/client/config/fml.toml."
    val built = tasks.named<Jar>("jar").flatMap { it.archiveFile }
    val game = rootProject.layout.projectDirectory.dir("run/client").asFile
    val leaveOut = providers.gradleProperty("noFirstWindow").isPresent
    dependsOn("jar")
    doLast {
        val mods = game.resolve("mods").apply { mkdirs() }
        mods.listFiles()?.filter { it.name.startsWith("ascension_firstwindow") }?.forEach { it.delete() }
        if (!leaveOut) {
            built.get().asFile.copyTo(mods.resolve(built.get().asFile.name), overwrite = true)
        }
        val config = game.resolve("config/fml.toml").apply { parentFile.mkdirs() }
        val others = if (config.isFile) config.readLines().filterNot { it.startsWith("earlyWindowProvider") } else emptyList()
        config.writeText((others + "earlyWindowProvider = \"ascension\"").joinToString("\n") + "\n")
    }
}

rootProject.subprojects {
    if (path == ":modules:startscreens" || path == ":modules:compat:chunky") {
        tasks.matching { it.name == "syncDevMods" }.configureEach { installFirstWindow.get().mustRunAfter(this) }
        tasks.matching { it.name == "runClient" }.configureEach { dependsOn(installFirstWindow) }
    }
}
