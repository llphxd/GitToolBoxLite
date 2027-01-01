plugins {
    kotlin("jvm") version "2.4.10"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "io.github.llphxd"
version = "1.0.1-rc.1"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    intellijPlatform {
        val ciVersion = providers.gradleProperty("ciIdeaVersion").orNull
        if (ciVersion != null) intellijIdeaCommunity(ciVersion)
        else local(providers.environmentVariable("IDEA_HOME").orElse("/Applications/IntelliJ IDEA.app").get())
        bundledPlugin("Git4Idea")
    }
}

intellijPlatform {
    sandboxContainer = layout.projectDirectory.dir(".dev/sandbox")
    buildSearchableOptions = false
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "252"
            untilBuild = "263.*"
        }
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    // Avoid bridges to listener methods introduced after the minimum IDE build.
    compilerOptions.jvmDefault.set(org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode.NO_COMPATIBILITY)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
}
tasks.jar { from("LICENSE", "NOTICE") }

val gitChecks by tasks.registering(Exec::class) {
    dependsOn(tasks.testClasses)
    onlyIf { File.separatorChar == '/' }
    environment("JAVA_HOME", System.getProperty("java.home"))
    environment("TMPDIR", temporaryDir.absolutePath)
    val classpath = sourceSets.test.get().run { output + compileClasspath }
    doFirst { commandLine("bash", "scripts/git-checks", classpath.asPath) }
}
tasks.check { dependsOn(gitChecks) }
