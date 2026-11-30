plugins {
    java
}

group = "dev.nightfall"
version = "1.3.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc"
    }
}

val paperApi = "io.papermc.paper:paper-api:26.3.build.263-stable"

dependencies {
    compileOnly(paperApi)

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    // Only for the JOML math types and config classes used by unit tests; no server is started.
    testImplementation(paperApi)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
    options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:removal"))
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(props)
    }
}

// Development aid: draws each scare to build/previews without a Minecraft client.
tasks.register<JavaExec>("previews") {
    group = "verification"
    description = "Renders rough pictures of every scare to build/previews"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("dev.nightfall.preview.PreviewRenderer")
    args(layout.buildDirectory.dir("previews").get().asFile.absolutePath)
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed")
        showStandardStreams = false
    }
}
