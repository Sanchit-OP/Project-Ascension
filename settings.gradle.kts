pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.neoforged.net/releases") { name = "NeoForged" }
    }
}

plugins {
    // Lets Gradle provision the Java 21 toolchain if it is not already present.
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.9.0"
}

rootProject.name = "project-ascension"

// --- Tier 0 -----------------------------------------------------------------
include(":modules:core")

// --- Tier 1 (added as each milestone reaches them) ---------------------------
include(":modules:atmosphere")
include(":modules:worlds")
include(":modules:combat")
include(":modules:hud")
include(":modules:journal")       // ADR-0045: what a server writes down about itself; needs only core
include(":modules:soundtrack")     // ADR-0034: client only, depends on nothing
include(":modules:firstwindow")    // ADR-0036: not a mod but an early service, the first loading window
include(":modules:startscreens")   // ADR-0036: client only, depends on nothing
// include(":modules:progression")    // M3
// include(":modules:gear")           // M4

// --- Tier 2: optional integration jars, never depended on by Tier 1 ----------
include(":modules:compat:chunky")
include(":modules:compat:create")
include(":modules:compat:jade")
include(":modules:compat:immersivedamageindicators")
include(":modules:compat:cataclysm")
include(":modules:compat:endermanoverhaul")
include(":modules:compat:bettercombat")
include(":modules:compat:distanthorizons")
include(":modules:compat:sable")
include(":modules:compat:ftbteams")
include(":modules:compat:ftbquests")
include(":modules:compat:jei")
include(":modules:compat:curios")
include(":modules:compat:paraglider")
include(":modules:compat:playeranimator")   // ADR-0042: client only
include(":modules:compat:iris")   // ADR-0046: client only

// --- Measuring tools, never shipped (outside modules/ so the pack builders cannot pick them up) ---
include(":tools:framerate")
