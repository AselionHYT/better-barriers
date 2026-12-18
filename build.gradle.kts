plugins {
    java
}

group = "dev.codematrix.betterbarriers"
version = file("VERSION").readText().trim()
description = "Invisible barrier blocks in many sizes that show up for players in Creative mode"

// main builds for the Hytale release line, the pre-release branch for the pre-release line.
val hytaleChannel = "pre-release"
val hytaleServerVersion = "0.9.0-pre.2"
val hytaleServerRange = ">=0.9.0-pre.1 <0.10.0"
val javaVersion = 27
val jarClassifier = "hytale-0.9-pre"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(javaVersion) }
}

repositories {
    mavenCentral()
    maven { url = uri("https://maven.hytale.com/$hytaleChannel") }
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
    archiveClassifier = jarClassifier
}
