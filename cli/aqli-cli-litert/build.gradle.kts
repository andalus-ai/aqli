plugins {
    `java-library`
}

val quarkusVersion = rootProject.extra["quarkusVersion"] as String

dependencies {
    api(platform("io.quarkus.platform:quarkus-bom:$quarkusVersion"))
    api(project(":cli:aqli-cli-spi"))
    implementation(project(":cli:aqli-cli-model"))
    implementation(project(":runner:litert:aqli-runner-litert"))
    implementation(project(":runner:safetensor:aqli-safetensor-engine"))
    implementation(project(":repository:aqli-model-repo-hf"))
    implementation(project(":repository:aqli-model-repo-kaggle"))
    implementation(project(":repository:aqli-model-repo-local"))
    implementation(project(":observability:aqli-observability"))
    implementation(project(":sdk:aqli-sdk-core"))
    implementation("io.opentelemetry:opentelemetry-api")
    implementation("io.quarkus:quarkus-arc")
    implementation("com.google.ai.edge.litertlm:litertlm-jvm:0.21.0")
    implementation("com.fasterxml.jackson.core:jackson-databind")

    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.25.3")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
