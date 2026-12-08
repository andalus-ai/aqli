# Java Compatibility and JDK Readiness

## Supported baseline

AQLI's supported development, build, test, CLI and release baseline is **JDK 25**.

- Use JDK 25 as the Gradle daemon JVM in local development and CI.
- Use the JDK 25 Gradle Java toolchain for compilation and tests.
- Keep the Gradle Wrapper at the repository-pinned version. The current wrapper is Gradle 9.4.0.
- Keep CI, CLI release and package verification on JDK 25.
- Use GraalVM 25 only for the Native Image build path; that does not change the Java baseline for ordinary JVM execution.

The Java toolchain and the JVM running Gradle are separate compatibility dimensions. External launchers, Quarkus dev-mode forks, child JVMs and Native Image builders must be configured and validated independently.

## Gradle and JDK 28

JDK 28 is a readiness target, **not a supported build or runtime JDK**.

The current Gradle compatibility matrix does not list Java 28 as supported for running Gradle or as a supported Java toolchain. Gradle 9.4.0 is the wrapper currently pinned here; do not move the wrapper, daemon JVM or project toolchain to JDK 28 based on a local early-access build or an isolated Babylon experiment.

A JDK 28 upgrade is gated on all of the following:

1. A released Gradle version officially supports JDK 28 both as the Gradle runtime and as a Java toolchain.
2. Quarkus, GraalVM/Native Image, Kotlin (if introduced), test, publishing and other applied plugins explicitly support that Gradle/JDK combination.
3. The wrapper and plugin versions are upgraded together in a focused change.
4. CI validates compilation, tests, CLI packaging, JVM launchers, Native Image and supported backend integrations on JDK 28.
5. The public compatibility documentation and developer setup are updated in the same release.

Until every gate passes, JDK 25 remains the required and supported version. Do not add a blocking JDK 28 CI lane or advertise JDK 28 support prematurely.

## Feature flags and API stability

- Do not enable Java preview features globally or pass them to ordinary CLI child processes. If a future preview feature is evaluated, isolate it to an experimental module and explicit test/runtime invocation; production launchers and downstream consumers must not inherit preview flags.
- The Vector API is an incubator module, not a preview feature. Keep `jdk.incubator.vector` compiler, test and runtime flags scoped to the specific backend/modules that use it.
- The Foreign Function & Memory API is finalized. Do not add preview flags for FFM; grant native access only to processes that need it.
- Native Image build-time flags and application runtime flags are different layers. Keep each option at the layer that consumes it, and re-audit both when upgrading the JDK or GraalVM.

## Local and CI checks

Before changing the baseline, verify:

- `./gradlew --version` reports the intended Gradle version and daemon JVM.
- `java -version` and the selected toolchain resolve to JDK 25.
- CI setup actions and release workflows use JDK 25.
- No global `--enable-preview` or global Vector API module injection has been reintroduced.
- JVM CLI, Quarkus forks, native launchers and Native Image are validated independently.

See the [Gradle compatibility matrix](https://docs.gradle.org/current/userguide/compatibility.html) and [Gradle toolchains guide](https://docs.gradle.org/current/userguide/toolchains.html) before proposing an upgrade.


## Repository-specific notes

- The root build's Java toolchain and CI baseline are JDK 25. The standalone prototype at `stubs/yaff-ffm-adapter` still declares JDK 21 independently; it is not evidence of a supported JDK 21 AQLI build. Keep that stub isolated until its owning integration is deliberately migrated or retired.
- Do not infer a published bytecode/API compatibility level from the toolchain declaration alone. If a lower Java release is promised, set and verify the compiler `--release` option for the relevant artifacts.
- The current Gradle compatibility matrix lists support for running Gradle through JDK 27 and toolchains through JDK 27; JDK 28 is not listed as supported. Re-check the official matrix at upgrade time: https://docs.gradle.org/current/userguide/compatibility.html.
