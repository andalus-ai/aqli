import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication

buildscript {
    repositories {
        google()
        mavenCentral()
        mavenLocal()
    }
    dependencies {
        classpath("io.smallrye:jandex:3.5.3")
    }
}

plugins {
    java
    `maven-publish`
    id("io.quarkus") version "3.32.2" apply false
}

extra["aqliVersion"] = providers.gradleProperty("aqliVersion").orElse("0.1.0-SNAPSHOT").get()
extra["aljabrVersion"] = providers.gradleProperty("aljabrVersion").orElse("0.1.0-SNAPSHOT").get()
extra["quarkusVersion"] = "3.32.2"

allprojects {
    group = "tech.kayys.aqli"
    version = rootProject.extra["aqliVersion"] as String

    repositories {
        google()
        mavenCentral()
        mavenLocal()
    }
}

subprojects {
    apply(plugin = "java")
    apply(plugin = "maven-publish")

    val quarkusVersion = rootProject.extra["quarkusVersion"] as String
    val aljabrVersion = rootProject.extra["aljabrVersion"] as String
    val mutinyVersion = "2.5.5"
    val smallryeMutinyVertxVersion = "3.15.1"
    val caffeineVersion = "3.1.8"
    val commonsCollectionsVersion = "4.4"
    val jakartaValidationVersion = "3.0.2"
    val jakartaEnterpriseVersion = "4.0.1"
    val jakartaInjectVersion = "2.0.1"
    val reactiveStreamsVersion = "1.0.4"
    val jbossLoggingVersion = "3.6.1.Final"
    val jacksonVersion = "2.16.1"
    val junitJupiterVersion = "5.10.2"
    val junitPlatformVersion = "1.10.2"
    val mockitoJupiterVersion = "5.14.2"
    val restAssuredVersion = "5.3.2"
    val awaitilityVersion = "4.2.0"

    java {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(25))
        }
    }

    dependencies {
        // Common logging and util dependencies can go here
        add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher:$junitPlatformVersion")
        // Make JUnit Jupiter + AssertJ available to every subproject test classpath
        add("testImplementation", platform("org.junit:junit-bom:$junitJupiterVersion"))
        add("testImplementation", "org.junit.jupiter:junit-jupiter")
        add("testImplementation", "org.assertj:assertj-core:3.25.3")
    }

    tasks.withType<JavaCompile> {
        options.encoding = "UTF-8"
        // AQLI targets JDK 25. FFM is a finalized API; preview and incubator
        // modules must be enabled only by subprojects that actually use them.
        // In particular, the Vector API belongs to the relevant compute backend,
        // not to every SDK, CLI, repository, or runtime module.
    }

    tasks.withType<Test>().configureEach {
        // Keep native access available for AQLI's FFM-backed integrations.
        // Do not force preview features or the incubating Vector API on all tests.
        jvmArgs("--enable-native-access=ALL-UNNAMED")
        useJUnitPlatform()
    }

    tasks.withType<JavaExec>().configureEach {
        // FFM native access is required by selected runtime integrations.
        // Preview and incubator flags are scoped by the modules that need them.
        jvmArgs("--enable-native-access=ALL-UNNAMED")
    }

    val sourceSets = extensions.getByType(SourceSetContainer::class.java)
    val mainSourceSet = sourceSets.named("main")
    val jandexOutputDir = layout.buildDirectory.dir("generated/jandex/main")

    val generateJandexIndex = tasks.register("generateJandexIndex") {
        dependsOn(tasks.named("compileJava"), tasks.named("processResources"))

        val classesDirs = mainSourceSet.map { it.output.classesDirs }
        val indexFile = jandexOutputDir.map { it.file("META-INF/jandex.idx") }

        inputs.files(classesDirs)
        outputs.file(indexFile)

        doLast {
            val indexer = org.jboss.jandex.Indexer()

            classesDirs.get().files
                .filter { it.exists() }
                .forEach { classesDir ->
                    classesDir.resolve("META-INF/jandex.idx").let { staleIndex ->
                        if (staleIndex.exists()) {
                            staleIndex.delete()
                        }
                    }
                    classesDir.walkTopDown()
                        .filter { it.isFile && it.extension == "class" }
                        .forEach { classFile ->
                            classFile.inputStream().use(indexer::index)
                        }
                }

            val indexOutput = indexFile.get().asFile
            indexOutput.parentFile.mkdirs()
            indexOutput.outputStream().use { output ->
                org.jboss.jandex.IndexWriter(output).write(indexer.complete())
            }
        }
    }

    mainSourceSet.configure {
        output.dir(mapOf("builtBy" to generateJandexIndex), jandexOutputDir)
    }

    tasks.named("classes") {
        dependsOn(generateJandexIndex)
    }

    configurations.configureEach {
        resolutionStrategy.dependencySubstitution {
            // Preserve canonical Aljabr coordinates and route legacy Alkhawarizm
            // coordinates to the renamed artifacts during the migration.
            substitute(module("tech.kayys.aljabr:aljabr-tensor"))
                .using(module("tech.kayys.aljabr:aljabr-tensor:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-spi-model"))
                .using(module("tech.kayys.aljabr:aljabr-spi-model:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-tensor"))
                .using(module("tech.kayys.aljabr:aljabr-tensor:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-gguf-core"))
                .using(module("tech.kayys.aljabr:aljabr-gguf-core:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-safetensor-loader"))
                .using(module("tech.kayys.aljabr:aljabr-safetensor-loader:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-safetensor-spi"))
                .using(module("tech.kayys.aljabr:aljabr-safetensor-spi:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-safetensor-quantization"))
                .using(module("tech.kayys.aljabr:aljabr-safetensor-quantization:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-backend-metal"))
                .using(module("tech.kayys.aljabr:aljabr-backend-metal:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-model-gemma"))
                .using(module("tech.kayys.aljabr:aljabr-model-gemma:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-model-qwen"))
                .using(module("tech.kayys.aljabr:aljabr-model-qwen:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-safetensor-core"))
                .using(module("tech.kayys.aljabr:aljabr-safetensor-core:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-error-code"))
                .using(module("tech.kayys.aljabr:aljabr-error-code:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-spi-inference"))
                .using(module("tech.kayys.aljabr:aljabr-spi-inference:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-core"))
                .using(module("tech.kayys.aljabr:aljabr-core:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-spi-tokenizer"))
                .using(module("tech.kayys.aljabr:aljabr-spi-tokenizer:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-model-flux"))
                .using(module("tech.kayys.aljabr:aljabr-model-flux:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-safetensor-api"))
                .using(module("tech.kayys.aljabr:aljabr-safetensor-api:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-spi-plugin"))
                .using(module("tech.kayys.aljabr:aljabr-spi-plugin:$aljabrVersion"))
            substitute(module("tech.kayys.alkhawarizm:alkhawarizm-gguf-llamacpp"))
                .using(module("tech.kayys.aljabr:aljabr-gguf-llamacpp:$aljabrVersion"))

        }
        resolutionStrategy.eachDependency {
            if (requested.group == "tech.kayys.aljabr" && aljabrVersion != "0.1.0-SNAPSHOT") {
                useVersion(aljabrVersion)
                because("Align Aljabr artifact versions via -PaljabrVersion")
            }
            if (requested.group == "io.quarkus" && requested.version.isNullOrBlank()) {
                useVersion(quarkusVersion)
                because("Align Quarkus dependency versions across the Gradle migration")
            }
            if (requested.group == "io.smallrye.reactive"
                && requested.name == "mutiny"
                && requested.version.isNullOrBlank()) {
                useVersion(mutinyVersion)
                because("Align Mutiny versions across mixed legacy Gradle modules")
            }
            if (requested.group == "io.smallrye.reactive"
                && requested.name == "smallrye-mutiny-vertx-web-client"
                && requested.version.isNullOrBlank()) {
                useVersion(smallryeMutinyVertxVersion)
                because("Align SmallRye Vert.x client versions across Gradle modules")
            }
            if (requested.group == "com.github.ben-manes.caffeine"
                && requested.name == "caffeine"
                && requested.version.isNullOrBlank()) {
                useVersion(caffeineVersion)
                because("Align Caffeine versions across mixed legacy Gradle modules")
            }
            if (requested.group == "org.apache.commons"
                && requested.name == "commons-collections4"
                && requested.version.isNullOrBlank()) {
                useVersion(commonsCollectionsVersion)
                because("Align Commons Collections versions across mixed legacy Gradle modules")
            }
            if (requested.group == "jakarta.validation"
                && requested.name == "jakarta.validation-api"
                && requested.version.isNullOrBlank()) {
                useVersion(jakartaValidationVersion)
                because("Align Jakarta Validation versions across mixed legacy Gradle modules")
            }
            if (requested.group == "jakarta.enterprise"
                && requested.name == "jakarta.enterprise.cdi-api"
                && requested.version.isNullOrBlank()) {
                useVersion(jakartaEnterpriseVersion)
                because("Align Jakarta CDI versions across mixed legacy Gradle modules")
            }
            if (requested.group == "jakarta.inject"
                && requested.name == "jakarta.inject-api"
                && requested.version.isNullOrBlank()) {
                useVersion(jakartaInjectVersion)
                because("Align Jakarta Inject versions across mixed legacy Gradle modules")
            }
            if (requested.group == "org.reactivestreams"
                && requested.name == "reactive-streams"
                && requested.version.isNullOrBlank()) {
                useVersion(reactiveStreamsVersion)
                because("Align Reactive Streams versions across mixed legacy Gradle modules")
            }
            if (requested.group == "org.jboss.logging"
                && requested.name == "jboss-logging"
                && requested.version.isNullOrBlank()) {
                useVersion(jbossLoggingVersion)
                because("Align JBoss Logging versions across mixed legacy Gradle modules")
            }
            if (requested.group == "com.fasterxml.jackson.core"
                && (requested.name == "jackson-core" || requested.name == "jackson-databind")
                && requested.version.isNullOrBlank()) {
                useVersion(jacksonVersion)
                because("Align Jackson core versions across mixed legacy Gradle modules")
            }
            if (requested.group == "com.fasterxml.jackson.datatype"
                && requested.name == "jackson-datatype-jsr310"
                && requested.version.isNullOrBlank()) {
                useVersion(jacksonVersion)
                because("Align Jackson datatype versions across mixed legacy Gradle modules")
            }
            if (requested.group == "org.junit.jupiter"
                && requested.name.startsWith("junit-jupiter")
                && requested.version.isNullOrBlank()) {
                useVersion(junitJupiterVersion)
                because("Align JUnit Jupiter versions across mixed legacy Gradle modules")
            }
            if (requested.group == "org.mockito"
                && requested.name == "mockito-junit-jupiter"
                && requested.version.isNullOrBlank()) {
                useVersion(mockitoJupiterVersion)
                because("Align Mockito JUnit integration versions across mixed legacy Gradle modules")
            }
            if (requested.group == "io.rest-assured"
                && requested.name == "rest-assured"
                && requested.version.isNullOrBlank()) {
                useVersion(restAssuredVersion)
                because("Align REST Assured versions for test dependencies")
            }
            if (requested.group == "org.awaitility"
                && requested.name == "awaitility"
                && requested.version.isNullOrBlank()) {
                useVersion(awaitilityVersion)
                because("Align Awaitility versions for test dependencies")
            }
            if (requested.group == "org.mockito"
                && requested.name == "mockito-core"
                && requested.version.isNullOrBlank()) {
                useVersion(mockitoJupiterVersion)
                because("Align Mockito core versions across mixed legacy Gradle modules")
            }
        }
    }

    afterEvaluate {
        extensions.configure<PublishingExtension>("publishing") {
            repositories {
                mavenLocal()
            }
            if (publications.findByName("mavenJava") == null) {
                publications.create<MavenPublication>("mavenJava") {
                    from(components["java"])
                }
            }
        }
    }
}


