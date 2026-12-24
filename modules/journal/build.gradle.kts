plugins {
    id("ascension.mod-conventions")
}

description = "A server's journal: one small compressed file per session of play, with what went well, what went wrong and why it was slow."

dependencies {
    // Tier 0, and the only Ascension module a Tier 1 module may depend on (ADR-0011).
    implementation(project(":modules:core"))
}

// Core has to be loaded as a mod in dev runs, not merely on the classpath.
evaluationDependsOn(":modules:core")

neoForge {
    mods {
        register("ascension_core") {
            sourceSet(project(":modules:core").sourceSets["main"])
        }
    }
}
