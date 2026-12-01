package tech.kayys.aqli.media.metadata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import tech.kayys.aqli.media.integrity.MediaFileIntegrity;
import tech.kayys.aqli.media.metadata.MediaMetadataSidecarFiles;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonFactory;

class ImageMetadataSidecarStoreTest {
    @TempDir
    Path tempDir;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void writesImageMetadataWithIntegrityAndReplayInformation() throws Exception {
        Path image = tempDir.resolve("generated.png");
        Path sidecar = tempDir.resolve("metadata/image.json");
        Files.writeString(image, "image-bytes");
        Map<String, Object> metadata = Map.of("width", 512, "height", 256);
        List<String> replayArgs = List.of("aqli", "run", "--model", "demo");

        ImageMetadataSidecarStore.WriteResult result = ImageMetadataSidecarStore.write(
                new ImageMetadataSidecarStore.WriteRequest(
                        image, sidecar, "demo", "java", "standalone", "draw a tree", "png",
                        "42", 24, 7.5, 512, 256, replayArgs, "aqli run --model demo", metadata));

        assertFalse(result.skippedBecausePathsMatch());
        assertEquals(sidecar.toAbsolutePath().normalize(), result.sidecarPath());
        JsonNode payload = mapper.readTree(sidecar.toFile());
        assertEquals("aqli_image_metadata", payload.path("type").asText());
        assertEquals(1, payload.path("schema_version").asInt());
        assertEquals(image.toAbsolutePath().normalize().toString(), payload.path("output_path").asText());
        assertEquals(Files.size(image), payload.path("output_size_bytes").asLong());
        assertEquals(MediaFileIntegrity.sha256Hex(image), payload.path("output_sha256").asText());
        assertEquals("demo", payload.path("model").asText());
        assertEquals("java", payload.path("provider").asText());
        assertEquals("standalone", payload.path("runner").asText());
        assertEquals("png", payload.path("image_format").asText());
        assertEquals("42", payload.path("seed").asText());
        assertEquals(24, payload.path("steps").asInt());
        assertEquals(7.5, payload.path("guidance_scale").asDouble());
        assertEquals(512, payload.path("width").asInt());
        assertEquals(256, payload.path("height").asInt());
        assertEquals("aqli run --model demo", payload.path("replay_command").asText());
        assertEquals("aqli", payload.path("replay_args").get(0).asText());
        assertEquals(512, payload.path("metadata").path("width").asInt());
    }

    @Test
    void skipsSidecarWhenItWouldOverwriteImageOutput() throws Exception {
        Path image = tempDir.resolve("generated.png");
        Files.writeString(image, "image-bytes");

        ImageMetadataSidecarStore.WriteResult result = ImageMetadataSidecarStore.write(
                new ImageMetadataSidecarStore.WriteRequest(
                        image, image, "demo", "java", null, "prompt", "png", null,
                        null, null, null, null, List.of(), "", Map.of()));

        assertTrue(result.skippedBecausePathsMatch());
        assertEquals(image.toAbsolutePath().normalize(), result.sidecarPath());
        assertEquals("image-bytes", Files.readString(image));
        assertFalse(Files.exists(tempDir.resolve(".generated.png.lock")));
    }

    @Test
    void createsParentDirectoriesAndOmitsBlankOptionalParameters() throws Exception {
        Path image = tempDir.resolve("generated.png");
        Path sidecar = tempDir.resolve("nested/deeper/metadata.json");
        Files.writeString(image, "image-bytes");

        ImageMetadataSidecarStore.write(new ImageMetadataSidecarStore.WriteRequest(
                image, sidecar, null, null, null, null, "png", " ", "", null,
                null, null, List.of(), "", null));

        JsonNode payload = mapper.readTree(sidecar.toFile());
        assertTrue(Files.isRegularFile(sidecar));
        assertFalse(payload.has("seed"));
        assertFalse(payload.has("steps"));
    }

    @Test
    void verifiesOutputIntegrityWithoutCreatingALockFile() throws Exception {
        Path image = tempDir.resolve("generated.png");
        Path sidecar = tempDir.resolve("metadata.json");
        Files.writeString(image, "image-bytes");
        Files.writeString(sidecar, """
                {
                  "type": "aqli_image_metadata",
                  "output_path": "generated.png",
                  "output_size_bytes": 11,
                  "output_sha256": "%s"
                }
                """.formatted(MediaFileIntegrity.sha256Hex(image)));

        ImageMetadataSidecarStore.VerificationResult result =
                ImageMetadataSidecarStore.verify(sidecar, null);

        assertEquals(image.toAbsolutePath().normalize(), result.imagePath());
        assertEquals(Files.size(image), result.sizeBytes());
        assertEquals(MediaFileIntegrity.sha256Hex(image), result.sha256());
        assertFalse(Files.exists(tempDir.resolve(".metadata.json.lock")),
                "read-only verification must not create a lock file");
    }

    @Test
    void preservesExistingMetadataWhenRefreshingIntegrityFields() throws Exception {
        Path image = tempDir.resolve("generated.png");
        Path sidecar = tempDir.resolve("metadata.json");
        Files.writeString(image, "original-image");
        String originalDigest = MediaFileIntegrity.sha256Hex(image);
        Files.writeString(sidecar, """
                {
                  "type": "legacy-image-metadata",
                  "schema_version": 0,
                  "output_path": "generated.png",
                  "output_size_bytes": 14,
                  "output_sha256": "%s",
                  "model": "keep-image-model",
                  "provider": "keep-provider",
                  "prompt": "keep image prompt",
                  "image_format": "webp",
                  "seed": "keep-seed",
                  "steps": 31,
                  "guidance_scale": 6.5,
                  "width": 768,
                  "height": 512,
                  "replay_args": ["run", "--model", "keep-image-model"],
                  "metadata": {"custom": "keep-image-metadata"}
                }
                """.formatted(originalDigest));
        Files.writeString(image, "replacement-image-content");

        ImageMetadataSidecarStore.RefreshResult result =
                ImageMetadataSidecarStore.refresh(sidecar, null);

        JsonNode payload = mapper.readTree(sidecar.toFile());
        String refreshedDigest = MediaFileIntegrity.sha256Hex(image);
        assertEquals("aqli_image_metadata", payload.path("type").asText());
        assertEquals(1, payload.path("schema_version").asInt());
        assertEquals("keep-image-model", payload.path("model").asText());
        assertEquals("keep-provider", payload.path("provider").asText());
        assertEquals("keep image prompt", payload.path("prompt").asText());
        assertEquals("webp", payload.path("image_format").asText());
        assertEquals("keep-seed", payload.path("seed").asText());
        assertEquals(31, payload.path("steps").asInt());
        assertEquals(6.5, payload.path("guidance_scale").asDouble());
        assertEquals(768, payload.path("width").asInt());
        assertEquals(512, payload.path("height").asInt());
        assertEquals("run", payload.path("replay_args").get(0).asText());
        assertEquals("keep-image-metadata", payload.path("metadata").path("custom").asText());
        assertTrue(payload.hasNonNull("refreshed_at"));
        assertEquals(image.toAbsolutePath().normalize().toString(), payload.path("output_path").asText());
        assertEquals(Files.size(image), payload.path("output_size_bytes").asLong());
        assertEquals(refreshedDigest, payload.path("output_sha256").asText());
        assertFalse(originalDigest.equals(refreshedDigest));
        assertEquals(refreshedDigest, result.sha256());
    }

    @Test
    void leavesExistingSidecarUnchangedWhenRefreshCannotFindOutput() throws Exception {
        Path sidecar = tempDir.resolve("metadata.json");
        String original = """
                {"type":"aqli_image_metadata","output_path":"missing.png","output_sha256":"original"}
                """;
        Files.writeString(sidecar, original);

        assertThrows(ImageMetadataSidecarStore.ImageMetadataSidecarException.class,
                () -> ImageMetadataSidecarStore.refresh(sidecar, null));

        assertEquals(original, Files.readString(sidecar));
    }

    @Test
    void concurrentWritesLeaveOneCompleteConsistentSidecar() throws Exception {
        Path image = tempDir.resolve("concurrent.png");
        Path sidecar = tempDir.resolve("concurrent-metadata.json");
        Files.writeString(image, "shared-image-output");
        int writers = 12;
        CountDownLatch ready = new CountDownLatch(writers);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(writers)) {
            List<Future<ImageMetadataSidecarStore.WriteResult>> writes = new java.util.ArrayList<>();
            for (int i = 0; i < writers; i++) {
                int writer = i;
                writes.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    String value = "writer-" + writer;
                    return ImageMetadataSidecarStore.write(new ImageMetadataSidecarStore.WriteRequest(
                            image, sidecar, value, "provider-" + writer, "standalone",
                            value, "png", value, 20 + writer, 5.0 + writer, 256 + writer,
                            128 + writer, List.of(value), value, Map.of("writer", writer)));
                }));
            }

            ready.await();
            start.countDown();
            for (Future<ImageMetadataSidecarStore.WriteResult> write : writes) {
                write.get();
            }
        }

        JsonNode payload = mapper.readTree(sidecar.toFile());
        String model = payload.path("model").asText();
        assertTrue(model.matches("writer-[0-9]+"));
        int writer = Integer.parseInt(model.substring("writer-".length()));
        assertEquals("provider-" + writer, payload.path("provider").asText());
        assertEquals(model, payload.path("prompt").asText());
        assertEquals(model, payload.path("seed").asText());
        assertEquals(20 + writer, payload.path("steps").asInt());
        assertEquals(5.0 + writer, payload.path("guidance_scale").asDouble());
        assertEquals(256 + writer, payload.path("width").asInt());
        assertEquals(128 + writer, payload.path("height").asInt());
        assertEquals(model, payload.path("replay_args").get(0).asText());
        assertEquals(writer, payload.path("metadata").path("writer").asInt());
        assertEquals(Files.size(image), payload.path("output_size_bytes").asLong());
        assertEquals(MediaFileIntegrity.sha256Hex(image), payload.path("output_sha256").asText());
    }

    @Test
    void imageStoreWaitsForAnotherProcessesSidecarTransaction() throws Exception {
        Path output = tempDir.resolve("cross-process.png");
        Path sidecar = tempDir.resolve("cross-process-metadata.json");
        Path release = tempDir.resolve("release-store-writer");
        Path started = tempDir.resolve("store-writer-started");
        Path completed = tempDir.resolve("store-writer-completed");
        Files.writeString(output, "cross-process-image-output");

        String java = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java").toString();
        String testClasses = Path.of(StoreWriteProcess.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI()).toString();
        String storeClasses = Path.of(ImageMetadataSidecarStore.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI()).toString();
        String lockClasses = Path.of(MediaMetadataSidecarFiles.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI()).toString();
        String integrityClasses = Path.of(MediaFileIntegrity.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI()).toString();
        String jacksonClasses = String.join(File.pathSeparator,
                Path.of(ObjectMapper.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString(),
                Path.of(JsonFactory.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString(),
                Path.of(JsonProperty.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
        String classpath = String.join(File.pathSeparator, System.getProperty("java.class.path"),
                testClasses, storeClasses, lockClasses, integrityClasses, jacksonClasses);

        try {
            MediaMetadataSidecarFiles.withSidecarLock(sidecar, () -> {
                Process child = new ProcessBuilder(java, "-cp", classpath,
                        StoreWriteProcess.class.getName(), output.toString(), sidecar.toString(),
                        started.toString(), completed.toString())
                        .redirectErrorStream(true).start();
                try {
                    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                    while (!Files.exists(started) && child.isAlive() && System.nanoTime() < deadline) {
                        Thread.sleep(20);
                    }
                    assertTrue(Files.exists(started), "child process should start its store write");
                    Thread.sleep(200);
                    assertFalse(Files.exists(completed),
                            "store write must wait while another process owns the sidecar transaction");
                } catch (Exception failure) {
                    child.destroyForcibly();
                    throw failure;
                }
                Files.writeString(release, "release");
                try {
                    if (!child.waitFor(10, TimeUnit.SECONDS)) {
                        child.destroyForcibly();
                        throw new IOException("child store writer timed out");
                    }
                    assertEquals(0, child.exitValue());
                    assertTrue(Files.exists(completed));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    child.destroyForcibly();
                    throw new IOException("interrupted while waiting for child store writer", interrupted);
                }
                return null;
            });
        } finally {
            Files.writeString(release, "release");
        }

        JsonNode payload = mapper.readTree(sidecar.toFile());
        assertEquals("child-model", payload.path("model").asText());
        assertEquals("child-provider", payload.path("provider").asText());
        assertEquals(Files.size(output), payload.path("output_size_bytes").asLong());
        assertEquals(MediaFileIntegrity.sha256Hex(output), payload.path("output_sha256").asText());
    }

    public static final class StoreWriteProcess {
        private StoreWriteProcess() {
        }

        public static void main(String[] args) throws Exception {
            Path output = Path.of(args[0]);
            Path sidecar = Path.of(args[1]);
            Path started = Path.of(args[2]);
            Path completed = Path.of(args[3]);
            Files.createFile(started);
            ImageMetadataSidecarStore.write(new ImageMetadataSidecarStore.WriteRequest(output, sidecar, "child-model", "child-provider",
                        "standalone", "child-prompt", "png", "child-seed", 20, 5.0, 256, 128,
                        List.of("child"), "child replay", Map.of("origin", "child")));
            Files.createFile(completed);
        }
    }


    @Test
    void concurrentWritesLeaveOneCompleteConsistentSidecar() throws Exception {
        Path image = tempDir.resolve("concurrent.png");
        Path sidecar = tempDir.resolve("concurrent-metadata.json");
        Files.writeString(image, "shared-image-output");
        int writers = 12;
        CountDownLatch ready = new CountDownLatch(writers);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(writers)) {
            List<Future<ImageMetadataSidecarStore.WriteResult>> writes = new java.util.ArrayList<>();
            for (int i = 0; i < writers; i++) {
                int writer = i;
                writes.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    String value = "writer-" + writer;
                    return ImageMetadataSidecarStore.write(new ImageMetadataSidecarStore.WriteRequest(
                            image, sidecar, value, "provider-" + writer, "standalone",
                            value, "png", value, 20 + writer, 5.0 + writer, 256 + writer,
                            128 + writer, List.of(value), value, Map.of("writer", writer)));
                }));
            }

            ready.await();
            start.countDown();
            for (Future<ImageMetadataSidecarStore.WriteResult> write : writes) {
                write.get();
            }
        }

        JsonNode payload = mapper.readTree(sidecar.toFile());
        String model = payload.path("model").asText();
        assertTrue(model.matches("writer-[0-9]+"));
        int writer = Integer.parseInt(model.substring("writer-".length()));
        assertEquals("provider-" + writer, payload.path("provider").asText());
        assertEquals(model, payload.path("prompt").asText());
        assertEquals(model, payload.path("seed").asText());
        assertEquals(20 + writer, payload.path("steps").asInt());
        assertEquals(5.0 + writer, payload.path("guidance_scale").asDouble());
        assertEquals(256 + writer, payload.path("width").asInt());
        assertEquals(128 + writer, payload.path("height").asInt());
        assertEquals(model, payload.path("replay_args").get(0).asText());
        assertEquals(writer, payload.path("metadata").path("writer").asInt());
        assertEquals(Files.size(image), payload.path("output_size_bytes").asLong());
        assertEquals(MediaFileIntegrity.sha256Hex(image), payload.path("output_sha256").asText());
    }

    @Test
    void imageStoreWaitsForAnotherProcessesSidecarTransaction() throws Exception {
        Path output = tempDir.resolve("cross-process.png");
        Path sidecar = tempDir.resolve("cross-process-metadata.json");
        Path started = tempDir.resolve("store-writer-started");
        Path completed = tempDir.resolve("store-writer-completed");
        Files.writeString(output, "cross-process-image-output");

        String java = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java").toString();
        String classpath = String.join(File.pathSeparator, System.getProperty("java.class.path"),
                codeSource(StoreWriteProcess.class), codeSource(ImageMetadataSidecarStore.class),
                codeSource(MediaMetadataSidecarFiles.class), codeSource(MediaFileIntegrity.class),
                codeSource(ObjectMapper.class), codeSource(JsonFactory.class), codeSource(JsonProperty.class));
        Process[] child = new Process[1];
        try {
            MediaMetadataSidecarFiles.withSidecarLock(sidecar, () -> {
                child[0] = new ProcessBuilder(java, "-cp", classpath, StoreWriteProcess.class.getName(),
                        output.toString(), sidecar.toString(), started.toString(), completed.toString())
                        .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                awaitFile(started, child[0], "child process should start its store write");
                pause(200, "interrupted while checking cross-process store lock contention");
                assertFalse(Files.exists(completed),
                        "store write must wait while another process owns the sidecar transaction");
                return null;
            });
            assertTrue(child[0].waitFor(10, TimeUnit.SECONDS), "child store writer should finish after lock release");
            assertEquals(0, child[0].exitValue());
            assertTrue(Files.exists(completed));
        } finally {
            terminate(child[0]);
        }

        JsonNode payload = mapper.readTree(sidecar.toFile());
        assertEquals("child-model", payload.path("model").asText());
        assertEquals("child-provider", payload.path("provider").asText());
        assertEquals(Files.size(output), payload.path("output_size_bytes").asLong());
        assertEquals(MediaFileIntegrity.sha256Hex(output), payload.path("output_sha256").asText());
    }

    private static void awaitFile(Path marker, Process process, String message) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!Files.exists(marker) && process.isAlive() && System.nanoTime() < deadline) {
            pause(20, "interrupted while waiting for child process marker");
        }
        assertTrue(Files.exists(marker), message);
    }

    private static void pause(long millis, String message) throws IOException {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException(message, interrupted);
        }
    }

    private static void terminate(Process process) {
        if (process == null) {
            return;
        }
        if (process.isAlive()) {
            process.destroyForcibly();
        }
        try {
            process.waitFor(5, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static String codeSource(Class<?> type) throws Exception {
        return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
    }

    public static final class StoreWriteProcess {
        private StoreWriteProcess() {
        }

        public static void main(String[] args) throws Exception {
            Path output = Path.of(args[0]);
            Path sidecar = Path.of(args[1]);
            Path started = Path.of(args[2]);
            Path completed = Path.of(args[3]);
            Files.createFile(started);
            ImageMetadataSidecarStore.write(new ImageMetadataSidecarStore.WriteRequest(output, sidecar,
                    "child-model", "child-provider", "standalone", "child-prompt", "png", "child-seed",
                    20, 5.0, 256, 128, List.of("child"), "child replay", Map.of("origin", "child")));
            Files.createFile(completed);
        }
    }


    @Test
    void releasesSidecarTransactionWhenAtomicWriteFails() throws Exception {
        Path output = tempDir.resolve("generated.png");
        Path sidecarDirectory = Files.createDirectory(tempDir.resolve("metadata.json"));
        Files.writeString(output, "image-bytes");

        assertThrows(IOException.class, () -> ImageMetadataSidecarStore.write(
                new ImageMetadataSidecarStore.WriteRequest(output, sidecarDirectory, "demo", "java",
                        "standalone", "prompt", "png", null, null, null, null, null,
                        List.of(), "aqli run --model demo", Map.of())));

        assertEquals("released",
                MediaMetadataSidecarFiles.withSidecarLock(sidecarDirectory, () -> "released"));
        assertTrue(Files.isDirectory(sidecarDirectory));
    }

}
