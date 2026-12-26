plugins {
    id("ascension.mod-conventions")
}

description = "Draws a shader pack's shadow map sixty times a second instead of once for every frame."

// No Ascension module involved, and nothing to compile against: Iris is reached by name only, so this jar builds without it.
@Suppress("UNCHECKED_CAST")
val modsTomlProperties = project.extra["modsTomlProperties"] as MutableMap<String, String>
val irisVersionRange: String = providers.gradleProperty("iris_version_range").get()
modsTomlProperties["iris_version_range"] = irisVersionRange

tasks.named<ProcessResources>("processResources") {
    inputs.property("iris_version_range", irisVersionRange)
}
