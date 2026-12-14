plugins {
    id("ascension.mod-conventions")
}

description = "The soundtrack: every track and the rules for when each plays (ADR-0034). Client only."

// No Ascension dependency at all, not even core: music is chosen from what the client already knows,
// so there is no shared contract to use (ADR-0034). It loads with only NeoForge present.

// sounds.json, the OGGs and tools/music-tracks.json must agree (tools/build-music.py --check). No ffmpeg
// and no Suno export needed: the check reads only committed files. Same Python rule as the ledger.
val checkMusic = tasks.register<Exec>("checkMusic") {
    group = "verification"
    description = "Fails if sounds.json names a missing OGG, an OGG is unused or unlisted, or music does not stream."
    workingDir = rootDir
    commandLine("python", "tools/build-music.py", "--check")
}

tasks.named("check") {
    dependsOn(checkMusic)
}
