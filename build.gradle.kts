plugins {
    application
}

group = "org.example"
version = "1.0-SNAPSHOT"

application {
    mainClass.set("org.example.Example")
}

val coverageAgent by sourceSets.creating

val coverageAgentJar by tasks.registering(Jar::class) {
    archiveFileName.set("coverage-agent.jar")
    from(coverageAgent.output)
    manifest {
        attributes["Premain-Class"] = "org.example.coverage.CoverageAgent"
    }
}

tasks.assemble {
    dependsOn(coverageAgentJar)
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.ow2.asm:asm:9.5")
    implementation("org.ow2.asm:asm-tree:9.5")
    implementation("org.ow2.asm:asm-analysis:9.5")
    implementation("org.ow2.asm:asm-util:9.5")
    implementation("com.google.code.gson:gson:2.15.0")

    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
