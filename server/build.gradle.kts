plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass.set("io.github.robertshuai.gemguild.server.ServerMainKt")
}

dependencies {
    implementation(project(":game-core"))
    implementation(project(":lan"))
    implementation(libs.ktor.server.core)
    implementation(libs.slf4j.simple)
}

tasks.register<Jar>("fatJar") {
    group = "build"
    description = "Assembles a runnable fat JAR for Ubuntu deployment."
    archiveClassifier.set("all")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = "io.github.robertshuai.gemguild.server.ServerMainKt"
    }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.endsWith("jar") }
            .map { zipTree(it) }
    })
}
