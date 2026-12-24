plugins {
    id("ascension.mod-conventions")
}

description = "The quest book's look (theme, shapes, backdrops) and a live 'you are here' marker on its Planets chart."

// No dependency on Quests: the theme, shapes and pictures
// are plain resources FTB Quests reads from every pack, and the marker is a texture drawn with Minecraft
// and NeoForge alone. That is deliberate: a Tier-2 jar that compiles against a mod breaks when the mod's
// internals move, and this one never touches them. This jar's own neoforge.mods.toml declares Quests as a
// required dependency, so NeoForge never loads it into a game without the book.

dependencies {
    // The server's journal is told of finished quests (ADR-0045). Compile-only, both of them: without ascension_core this jar loads
    // as before and tells nobody, and Architectury is what Quests itself stands on, so it is there whenever Quests is.
    compileOnly(project(":modules:core"))
    compileOnly("dev.architectury:architectury-neoforge:${providers.gradleProperty("architectury_version").get()}") { isTransitive = false }
}

@Suppress("UNCHECKED_CAST")
val modsTomlProperties = project.extra["modsTomlProperties"] as MutableMap<String, String>
val ftbQuestsVersionRange: String = providers.gradleProperty("ftbquests_version_range").get()
modsTomlProperties["ftbquests_version_range"] = ftbQuestsVersionRange

tasks.named<ProcessResources>("processResources") {
    inputs.property("ftbquests_version_range", ftbQuestsVersionRange)
}
