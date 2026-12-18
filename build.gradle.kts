plugins {
    java
}

group = "dev.codematrix.betterbarriers"
version = file("VERSION").readText().trim()
description = "Invisible barrier blocks in many sizes that show up for players in Creative mode"

// ./gradlew build builds for the release line, ./gradlew build -Phytale=pre-release for the pre-release line.
val hytaleChannel = providers.gradleProperty("hytale").getOrElse("release")
val preRelease = hytaleChannel == "pre-release"
val hytaleServerVersion = if (preRelease) "0.9.0-pre.2" else "0.8.3"
val hytaleServerRange = if (preRelease) ">=0.9.0-pre.1 <0.10.0" else ">=0.8.0 <0.9.0 || >=0.8.0-pre.1 <0.9.0"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(if (preRelease) 27 else 25) }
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
    if (preRelease) archiveClassifier = "hytale-0.9-pre"
}
