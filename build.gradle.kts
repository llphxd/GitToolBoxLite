plugins {
    kotlin("jvm") version "2.4.10"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "io.github.llphxd"
version = "1.0.0-rc.7"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    intellijPlatform {
        val ciVersion = providers.gradleProperty("ciIdeaVersion").orNull
        if (ciVersion != null) intellijIdea(ciVersion)
        else local(providers.environmentVariable("IDEA_HOME").orElse("/Applications/IntelliJ IDEA.app").get())
        bundledPlugin("Git4Idea")
    }
}

intellijPlatform {
    sandboxContainer = layout.projectDirectory.dir(".dev/sandbox")
    buildSearchableOptions = false
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "261"
            untilBuild = "263.*"
        }
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
}
tasks.jar { from("LICENSE", "NOTICE") }

