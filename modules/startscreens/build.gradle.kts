plugins {
    id("ascension.mod-conventions")
}

description = "Our own title screen, world list, pause menu and second part of loading (First Light). Client only."

// No Ascension dependency at all, not even core: these screens use only what the client already knows. It also runs
// without ascension-firstwindow, the early jar that opens the first window; without it NeoForge's window is shown.

// --- The picture both jars draw ---------------------------------------------
//
// The first window, the loading overlay and the title show one continuous sky, so they must run the same code. They
// cannot share a class: the early jar and the mods live in different module layers, and one package in two layers is an
// error. So the early jar owns the source, and this copies it under this mod's own package name.
val skyPackage = "com.ascension.startscreens.client.sky"
val copySky = tasks.register<Copy>("copySky") {
    description = "Copies the sky painter from ascension-firstwindow into this mod's package."
    from(rootProject.file("modules/firstwindow/src/main/java/com/ascension/firstwindow/sky"))
    into(layout.buildDirectory.dir("generated/sky/java/com/ascension/startscreens/client/sky"))
    filter { line: String -> line.replace("com.ascension.firstwindow.sky", skyPackage) }
    filteringCharset = "UTF-8"
}
val copySkyArt = tasks.register<Copy>("copySkyArt") {
    description = "Copies the sky painter's shaders and pictures beside it."
    from(rootProject.file("modules/firstwindow/src/main/resources/com/ascension/firstwindow/sky"))
    into(layout.buildDirectory.dir("generated/sky/resources/com/ascension/startscreens/client/sky"))
}
sourceSets["main"].java.srcDir(files(layout.buildDirectory.dir("generated/sky/java")).builtBy(copySky))
sourceSets["main"].resources.srcDir(files(layout.buildDirectory.dir("generated/sky/resources")).builtBy(copySkyArt))
