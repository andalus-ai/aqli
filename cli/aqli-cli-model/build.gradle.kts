plugins {
    `java-library`
}

val quarkusVersion = rootProject.extra["quarkusVersion"] as String

dependencies {
    api(platform("io.quarkus.platform:quarkus-bom:$quarkusVersion"))
    api(project(":cli:aqli-cli-spi"))
    implementation(project(":spi:aqli-spi-inference"))
    implementation(project(":sdk:aqli-sdk-core"))
    implementation(project(":repository:aqli-model-repo-local"))
    implementation("tech.kayys.aljabr:aljabr-spi-model:0.1.0-SNAPSHOT")
    implementation("com.fasterxml.jackson.core:jackson-databind")

    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.25.3")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
