plugins {
    id("ascension.mod-conventions")
}

description = "Moves the player's body in ascension-combat's ultimates and finishers, through Player Animator."

dependencies {
    // The Tier 1 module this bridges -- ADR-0003 rule 1 (never the reverse).
    implementation(project(":modules:combat"))
    // Compile-only, never bundled: this jar's neoforge.mods.toml requires the real one. Kept here as the file itself (MIT, see
    // libs/README.md), the way compat-sable keeps sable-companion: it is the exact version the pack has.
    compileOnly(files("libs/player-animation-lib-forge-2.0.4+1.21.1.jar"))
}

evaluationDependsOn(":modules:core")
evaluationDependsOn(":modules:combat")

neoForge {
    mods {
        register("ascension_core") {
            sourceSet(project(":modules:core").sourceSets["main"])
        }
        register("ascension_combat") {
            sourceSet(project(":modules:combat").sourceSets["main"])
        }
    }
}

@Suppress("UNCHECKED_CAST")
val modsTomlProperties = project.extra["modsTomlProperties"] as MutableMap<String, String>
val playerAnimatorVersionRange: String = providers.gradleProperty("playeranimator_version_range").get()
modsTomlProperties["playeranimator_version_range"] = playerAnimatorVersionRange

tasks.named<ProcessResources>("processResources") {
    inputs.property("playeranimator_version_range", playerAnimatorVersionRange)
}
