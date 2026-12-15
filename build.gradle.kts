plugins { java }
version = "1.0.1"
group = "dev.pdfix"
repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}
java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))
dependencies { compileOnly("io.papermc.paper:paper-api:26.2.build.135-stable") }
tasks.register<JavaExec>("unit") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("dev.pdfix.Tests")
    enableAssertions = true
}
tasks.test { enabled = false }
tasks.check { dependsOn("unit") }
tasks.jar {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
