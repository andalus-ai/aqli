plugins {
    `java-library`
}

val quarkusVersion = rootProject.extra["quarkusVersion"] as String

dependencies {
    api(platform("io.quarkus.platform:quarkus-bom:$quarkusVersion"))
    api(project(":cli:aqli-cli-spi"))
    implementation(project(":cli:aqli-cli-model"))
    implementation(project(":runner:gguf:aqli-runner-gguf"))
    implementation(project(":observability:aqli-observability"))
    implementation(project(":sdk:aqli-sdk-core"))
    implementation(project(":spi:aqli-spi-inference"))
    implementation("tech.kayys.aljabr:aljabr-gguf-core:0.1.0-SNAPSHOT")
    implementation("tech.kayys.aljabr:aljabr-gguf-api:0.1.0-SNAPSHOT")
    implementation("tech.kayys.aljabr:aljabr-gguf-java:0.1.0-SNAPSHOT")
    implementation("io.opentelemetry:opentelemetry-api")
    implementation("com.fasterxml.jackson.core:jackson-databind")

    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.25.3")
    testImplementation("org.mockito:mockito-core:5.14.2")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
