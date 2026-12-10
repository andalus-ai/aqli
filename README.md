# AQLI — Java Inference Runtime

[![Java 25](https://img.shields.io/badge/Java-25-blue.svg)](https://openjdk.org/projects/jdk/25/)
[![Gradle 9](https://img.shields.io/badge/Gradle-9.x-brightgreen.svg)](https://gradle.org/)
[![License: Apache-2.0](https://img.shields.io/badge/License-Apache--2.0-blue.svg)](LICENSE.md)

AQLI is a Java-first inference runtime and serving product. It loads supported models, runs generation, manages inference requests and exposes CLI, SDK and service interfaces.

AQLI is the serving layer in the Andalus AI ecosystem:

- **[Aljabr](https://github.com/andalus-ai/aljabr)** provides reusable tensor, operator, model-format, backend and native-interoperability foundations.
- **AQLI** owns request lifecycle, generation policy, scheduling, model-serving operations, streaming and service interfaces.
- **[Tafkir](https://github.com/andalus-ai/tafkir)** focuses on training and adaptation. It is not a required dependency for ordinary AQLI inference.
- **[Wayang](https://github.com/bhangun/wayang)** and other application layers can consume AQLI as an inference service.

> **Capability status matters:** GGUF, Safetensors, ONNX, LiteRT, native-image and accelerator support depend on the specific runner, model, platform and build profile. A runner's existence does not by itself guarantee that every model is executable. The CLI's quantization command must not be considered production-ready unless it is connected to a real quantization implementation.

## Contents

- [Architecture](#architecture)
- [Requirements](#requirements)
- [Quick start](#quick-start)
- [CLI examples](#cli-examples)
- [SDK example](#sdk-example)
- [Observability](#observability)
- [Repository layout](#repository-layout)
- [Documentation](#documentation)
- [Build and validation](#build-and-validation)
- [License](#license)

## Architecture

```mermaid
flowchart TD
  APP["Applications / Wayang"]
  subgraph AQLI["AQLI — serving and inference runtime"]
    CLI["CLI"]
    SDK["Embedded / remote SDK"]
    API["HTTP / gRPC APIs"]
    REG["Model registry and repository"]
    SCHED["Request lifecycle, scheduling and generation"]
    RUN["Runner/provider adapters"]
  end
  subgraph ALJABR["Aljabr — reusable ML engine"]
    MODEL["Model and weight APIs"]
    TENSOR["Tensor / operators / memory"]
    BACKEND["Compute backends and FFM"]
  end
  TAFKIR["Tafkir — optional training/adaptation"]

  APP --> CLI
  APP --> SDK
  APP --> API
  CLI --> REG
  SDK --> SCHED
  API --> SCHED
  REG --> RUN
  SCHED --> RUN
  RUN --> MODEL
  MODEL --> TENSOR
  TENSOR --> BACKEND
  TAFKIR --> MODEL
```

**Boundary rule:** Aljabr must not depend on AQLI. AQLI may depend on Aljabr's public APIs. Training-only integrations remain optional and must not leak into the default inference classpath.

## Requirements

<<<<<<< HEAD
- JDK 25 for the documented baseline.
=======
- JDK 25 for the documented baseline. See the [Java compatibility and JDK readiness policy](docs/JDK_COMPATIBILITY.md).

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
- The Gradle Wrapper included in the repository.
- macOS/Apple Silicon for Metal-specific paths, or a supported Linux/CPU/CUDA setup for those paths.
- GraalVM 25 only if building the native-image CLI.

Native libraries and hardware-specific backends are optional and platform-dependent. Follow the relevant runner documentation for prerequisites.

## Quick start

### Install

Use the installer only after reviewing it and confirming it matches the current branch/release:

```bash
curl -fsSL https://raw.githubusercontent.com/andalus-ai/aqli/main/scripts/install.sh -o install-aqli.sh
less install-aqli.sh
bash install-aqli.sh
```

### Build from source

```bash
git clone https://github.com/andalus-ai/aqli.git
cd aqli
./gradlew projects
```

To build the CLI JVM artifact, use the current CLI module task listed by the Gradle project graph and its module README. For example, the repository has used:

```bash
./gradlew :cli:aqli-cli:quarkusBuild
```

A native-image build additionally requires GraalVM 25 and may have runner-specific native configuration. Build tasks and optional modules can change; check the wrapper and module docs before relying on a command in a release pipeline.

## CLI examples

After installing or building the CLI, examples of the intended command interface are:

```bash
# Interactive chat
aqli chat --model <model-id>

# Download a model
aqli pull hf:Qwen/Qwen2.5-7B-Instruct-GGUF

# List available local models
aqli list

# Filter by task category, when supported by the selected CLI build
aqli list --task-type vision

# Single-shot inference
aqli run --model <model-id> --no-banner --only-text --prompt "Hello"

# Start a service
aqli serve --model <model-id> --port 8080
```

Use `aqli --help` and `aqli <command> --help` as the source of truth for the installed CLI version. Options may differ between releases and experimental builds.

### Example: local GGUF inference

```bash
aqli run \
  --model hf:unsloth/gemma-4-12b-it-GGUF \
  --no-banner \
  --prompt "Who are you?" \
  --max-tokens 50
```

Model IDs, quantizations, backend availability and runtime flags depend on the selected model and host.

## SDK example

The local SDK provider runs inside the AQLI Quarkus/CDI runtime with the local provider and selected runner modules on the classpath. A minimal typed text-generation pattern is:

```java
import tech.kayys.aqli.factory.AqliSdkFactory;
import tech.kayys.aqli.sdk.config.SdkConfig;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;
import tech.kayys.aqli.sdk.capability.text.TextGenerationRequest;
import tech.kayys.aqli.sdk.capability.text.TextGenerationResponse;

AqliRuntime runtime = AqliSdkFactory.createLocalSdk(
    SdkConfig.builder().apiKey("community").build()
);

TextGenerationResponse response = runtime.generateText(
    TextGenerationRequest.of("your-model-id", "Hello from AQLI")
);
System.out.println(response.content());
```

Check [API examples](docs/API_EXAMPLES.md) and the [API quick reference](docs/API_QUICK_REFERENCE.md) for complete imports, request construction, authentication, streaming and deployment examples.

## Observability

AQLI's observability modules can expose request duration, time-to-first-token, time-per-output-token, CPU and memory usage, and request outcomes. Available metrics and exporters depend on the selected runtime configuration.

See the [Observability Guide](docs/OBSERVABILITY.md). Avoid assuming a metric or exporter is enabled until verified in the running deployment.

## Repository layout

```text
framework/   Public contracts, SDK APIs, server API, core abstractions and observability APIs
runtime/     Runtime lifecycle, model repositories, runner implementations and plugins
cli/         CLI application
scripts/     Build, installation, benchmark and development tooling
docs/        User guides, API references and architecture documents
```

The exact Gradle project graph is authoritative; use `./gradlew projects` when locating a module. The CLI project is `:cli:aqli-cli`; the API project is `:api:aqli-api`.

## Documentation

- [Triad Ecosystem Vision](docs/architecture/TRIAD_ECOSYSTEM_VISION.md) — the AQLI + Aljabr + Tafkir Java AI/ML ecosystem strategy.
- [Multimodal Embedding Integration](docs/architecture/MULTIMODAL_EMBEDDING_INTEGRATION.md) — current SPI gaps, Aljabr runner dependency, embedding-space metadata and rollout criteria.

### Getting started and API

- [Quickstart](docs/QUICKSTART.md)
- [API Quick Reference](docs/API_QUICK_REFERENCE.md)
- [API Examples](docs/API_EXAMPLES.md)
- [Install Profiles](docs/install-profiles.md)
- [Error Codes](docs/error-codes.md)
- [Observability Guide](docs/OBSERVABILITY.md)
- [CLI documentation](cli/aqli-cli/README.md)

### Architecture and consolidation

- [System Architecture](docs/architecture/SYSTEM_ARCHITECTURE.md) — product roles, dependency direction, formats and lifecycle.
- [Sequence Flows](docs/architecture/SEQUENCE_FLOWS.md) — requests, model loading, generation, cancellation, shutdown and failure handling.
- [Module Ownership Matrix](docs/architecture/MODULE_OWNERSHIP_MATRIX.md) — canonical responsibility and migration checks.
- [Consolidation Roadmap](docs/architecture/ALJABR_AQLI_CONSOLIDATION_ROADMAP.md) — phased work and acceptance gates.
- [Ownership Audit](docs/architecture/ALJABR_AQLI_OWNERSHIP_AUDIT.md) — initial overlap inventory.
- [Codebase Quality Audit](docs/architecture/CODEBASE_QUALITY_AUDIT.md) — verified structural findings and the incremental cleanup plan.
- [CLI Command Decomposition Plan](docs/architecture/CLI_COMMAND_DECOMPOSITION_PLAN.md) — staged extraction plan for the large feature and module commands.
- [SDK Contract Consolidation](docs/architecture/SDK_CONTRACT_CONSOLIDATION.md) — canonical client API, transport ownership and adapter conformance.

Architecture documents describe the target state and migration rules. They are not proof that every consolidation task or model capability is complete.

## Build and validation

### Suling audio dependency

The ONNX runner consumes `tech.kayys:suling:0.1.1`. Suling is currently a Maven project
(`bhangun/suling`), not a Gradle build. Install it into Maven Local before compiling
AQLI modules that use it:

```bash
git clone https://github.com/bhangun/suling.git
mvn --batch-mode -f suling/pom.xml -DskipTests install
./gradlew :runner:onnx:aqli-runner-onnx:compileJava
```

AQLI's CI checks out Suling and performs this Maven install before Gradle compilation.
Do not use `./gradlew -p suling publishToMavenLocal` unless Suling adds a Gradle build.

Before submitting changes:

1. Run the focused module compile and tests for the affected code.
2. Run relevant repository CI and inspect failures rather than assuming a green workflow.
3. For cross-repository API changes, test both Gradle composite-build resolution and published Maven artifact resolution.
4. For runner changes, validate the affected model/format/backend combination and resource cleanup.
5. For performance changes, record model, prompt, hardware, warm-up, token count and before/after measurements.

## License

Apache-2.0. See [LICENSE](LICENSE.md).

## The Java AI/ML ecosystem: AQLI + Aljabr + Tafkir

AQLI is one part of a broader Java-first AI/ML ecosystem designed to cover the development-to-production workflow commonly assembled from Python tools such as PyTorch, Hugging Face Transformers, scikit-learn, training toolkits, and inference servers. The goal is a coherent, interoperable Java alternative—not a claim that every feature in those projects is already implemented.

- **Aljabr** is the independent ML/compute framework: tensors, operators, neural-network and model execution foundations, formats, tokenizers, backends, and native interoperability.
- **Tafkir** provides training, fine-tuning, adaptation, and evaluation workflows built on Aljabr.
- **AQLI** provides inference, model lifecycle, deployment, scheduling, SDK/CLI/APIs, and production serving on Aljabr.

The same ecosystem should be usable as embedded Java libraries, SDKs, CLI tools, JBang or other scripts, JShell/Jupyter workflows, and production AQLI runtimes. Users should be able to develop or train with Aljabr/Tafkir, export portable artifacts, and deploy them through AQLI without making Tafkir a runtime dependency.

See the [Triad Ecosystem Vision](docs/architecture/TRIAD_ECOSYSTEM_VISION.md) for product roles, dependency rules, capability coverage, developer experience, and acceptance criteria. The vision is a roadmap: consult module documentation and capability matrices for what is actually implemented and supported today.
