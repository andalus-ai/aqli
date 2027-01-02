plugins {
    `java-library`
}

val quarkusVersion = rootProject.extra["quarkusVersion"] as String

dependencies {
    api(platform("io.quarkus.platform:quarkus-bom:$quarkusVersion"))
    api(project(":cli:aqli-cli-spi"))
    implementation(project(":cli:aqli-cli-model"))
    implementation(project(":runner:safetensor:aqli-safetensor-engine"))
    implementation(project(":sdk:aqli-sdk-core"))
    implementation("io.quarkus:quarkus-arc")
    implementation("io.quarkus:quarkus-jackson")

    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.25.3")
}

tasks.withType<Test>().configureEach {
    jvmArgs("--add-modules=jdk.incubator.vector")
    useJUnitPlatform()
}
