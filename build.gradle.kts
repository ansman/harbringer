import ru.vyarus.gradle.plugin.python.task.BasePythonTask

plugins {
    id("dokka-common")
    alias(libs.plugins.binaryCompatibilityValidator)
    alias(libs.plugins.mkdocs)
}

val version: String = providers.gradleProperty("version").get()
    .also(::setVersion)

val latestRelease: String = providers.gradleProperty("latestRelease").get()

val isSnapshotVersion = version.endsWith("-SNAPSHOT")

val dokkaDocsPath = "dokka"

mkdocs {
    updateSiteUrl = false
    strict = providers.gradleProperty("strictDocs").orNull?.toBoolean() ?: true
    publish.apply {
        repoDir = layout.buildDirectory.dir("gh-pages").get().asFile.path
        if (isSnapshotVersion) {
            // We don't want to "store" the latest so instead of using an alias we simply use "latest" as the doc path
            docPath = "latest"
        } else {
            setVersionAliases("latest")
        }
        rootRedirectTo = "latest"
    }
    extras = mapOf(
        "version" to latestRelease,
        "snapshotVersion" to version.replace(Regex("(\\d+)\\.(\\d+)\\.(\\d+)(?:-(.+))?")) {
            val (major, minor, _, qualifier) = it.destructured
            if (qualifier == "SNAPSHOT") {
                it.groupValues[0]
            } else {
                "$major.${minor.toInt() + 1}.0-SNAPSHOT"
            }
        },
        "dokkaLink" to "/$dokkaDocsPath" + if (latestRelease == version) {
            "/"
        } else {
            "/older/$latestRelease/"
        },
    )
}

gitPublish {
    contents {
        from(tasks.dokkaGeneratePublicationHtml.map { it.outputDirectory }) {
            into(dokkaDocsPath)
        }
    }
}

python {
    installVirtualenv = true
    virtualenvVersion = "20.31.1"
    pip(
        "pip:25.1.1",
        "mkdocs:1.6.1",
        "mkdocs-material:9.6.12",
        "mkdocs-minify-plugin:0.7.1",
        "Pygments:2.19.1",
        "pymdown-extensions:10.15",
        "mkdocs-markdownextradata-plugin:0.2.5"
    )
}

tasks.mkdocsBuild {
    doFirst {
        delete(mkdocs.buildDir)
    }
}

tasks.gitPublishReset {
    dependsOn(tasks.dokkaGeneratePublicationHtml)
}

tasks.check {
    dependsOn(*gradle.includedBuilds.map { it.task(":check") }.toTypedArray())
    dependsOn(tasks.mkdocsBuild)
}

val olderVersionsFolder = file("src/doc/dokka/")
tasks.register<Copy>("versionCurrentDocs") {
    description = "Archives the API documentation for the current release."
    enabled = !isSnapshotVersion
    from(tasks.dokkaGeneratePublicationHtml)
    into(olderVersionsFolder.resolve(version))
    exclude("older")
}

dependencies {
    dokkaPlugin(libs.dokka.allModulesPagePlugin)
    dokkaPlugin(libs.dokka.versioningPlugin)
    dokka(project(":harbringer"))
    dokka(project(":harbringer:okhttp3"))
}

dokka {
    pluginsConfiguration {
        versioning {
            version = providers.gradleProperty("version").get()
            olderVersionsDir = olderVersionsFolder
        }
    }
}

tasks.withType<BasePythonTask>().configureEach {
    notCompatibleWithConfigurationCache("mkdocs isn't compatible with the config cache")
}

extensions.findByName("buildScan")?.withGroovyBuilder {
    setProperty("termsOfServiceUrl", "https://gradle.com/terms-of-service")
    setProperty("termsOfServiceAgree", "yes")
}
