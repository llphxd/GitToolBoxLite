plugins {
    kotlin("jvm") version "2.4.10"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "io.github.llphxd"
version = "0.5.1-dev"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    intellijPlatform {
        local(providers.environmentVariable("IDEA_HOME").orElse("/Applications/IntelliJ IDEA.app").get())
        bundledPlugin("Git4Idea")
    }
}

intellijPlatform {
    sandboxContainer = layout.projectDirectory.dir(".dev/sandbox")
    buildSearchableOptions = false
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "262"
            untilBuild = "263.*"
        }
    }
}

tasks.jar { from("LICENSE") }

