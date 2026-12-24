// A measuring tool, not part of the pack: it lives outside modules/ and has no ascension_ name, so neither pack builder can pick
// its jar up. It depends on nothing but NeoForge, because the point is to run the same script in plain Minecraft and in the pack.
// How to use it: docs/technical/frame-rate.md.
plugins {
    id("ascension.java-conventions")
    id("net.neoforged.moddev")
}

description = "Plays a script of scenes and writes down how long every frame took."

base {
    archivesName = "framerate_check"
}

neoForge {
    version = providers.gradleProperty("neoforge_version").get()
    runs {
        register("client") {
            client()
            gameDirectory = file("${rootProject.projectDir}/run/framerate/plain")
        }
    }
    mods {
        register("framerate_check") {
            sourceSet(sourceSets["main"])
        }
    }
}
