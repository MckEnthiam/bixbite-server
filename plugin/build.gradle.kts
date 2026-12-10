plugins {
    java
}

group = "com.bixbite"
version = "0.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.231-stable")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

// Resource pack Bixbite (généré dans website/ par tools/build-pack.py) embarqué dans le jar,
// servi par le plugin lui-même quand resource-pack.url est vide.
tasks.processResources {
    from("../website/public/pack") {
        include("bixbite-pack.zip")
        into("pack")
    }
}
