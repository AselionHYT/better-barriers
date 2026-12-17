plugins {
    java
}

group = "dev.codematrix.betterbarriers"
version = file("VERSION").readText().trim()
description = "Invisible barrier blocks in many sizes that show up for players in Creative mode"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(25) }
}

// Compiled against this release, declared for the whole 0.8 line including its pre-releases.
val hytaleServerVersion = "0.8.2"
val hytaleServerRange = ">=0.8.0 <0.9.0 || >=0.8.0-pre.1 <0.9.0"

repositories {
    mavenCentral()
    maven { url = uri("https://maven.hytale.com/release") }
}

dependencies {
    compileOnly("com.hypixel.hytale:Server:$hytaleServerVersion")

    testImplementation("com.hypixel.hytale:Server:$hytaleServerVersion")
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    val range = hytaleServerRange
    val modVersion = version.toString()
    inputs.property("hytaleServerRange", range)
    inputs.property("modVersion", modVersion)
    filesMatching("manifest.json") {
        expand("hytaleServerRange" to range, "modVersion" to modVersion)
    }
}

tasks.jar {
    archiveBaseName = "BetterBarriers"
}
