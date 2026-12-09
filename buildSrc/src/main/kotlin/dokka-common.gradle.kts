plugins {
    id("org.jetbrains.dokka")
    id("org.jetbrains.dokka-javadoc")
}


fun repo(path: String = "") = "https://github.com/ansman/harbringer$path"

val remoteSource: Provider<String> = providers.gradleProperty("version")
    .map { version -> version.takeUnless { it.endsWith("-SNAPSHOT") } }
    .orElse(project.gitCommit)
    .map { repo("/blob/$it") }

dokka {
    val projectPath = project.path.removePrefix(":").replace(':', '/')
    dokkaSourceSets.configureEach {
        suppressGeneratedFiles = true
        reportUndocumented = false
        sourceLink {
            localDirectory.set(project.file("src/main/kotlin"))
            remoteUrl.set(remoteSource.map { remoteSource ->
                uri("$remoteSource/$projectPath/src/main/kotlin")
            })
            remoteLineSuffix.set("#L")
        }
    }
}