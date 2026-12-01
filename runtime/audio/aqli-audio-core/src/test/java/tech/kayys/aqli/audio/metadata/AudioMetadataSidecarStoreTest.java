package tech.kayys.aqli.audio.metadata;

import tech.kayys.aqli.media.integrity.MediaFileIntegrity;
import tech.kayys.aqli.media.metadata.MediaMetadataSidecarFiles;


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
import java.io.File;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonFactory;

class AudioMetadataSidecarStoreTest {

    @TempDir
    Path tempDir;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void writesAudioMetadataWithOutputIntegrityAndReplayInformation() throws Exception {
        Path audio = tempDir.resolve("generated.wav");
        Path sidecar = tempDir.resolve("metadata/generated.json");
        Files.writeString(audio, "audio-bytes");
        Map<String, Object> metadata = Map.of("audio_sample_rate", 24000, "audio_duration_seconds", 1.25);
        List<String> replayArgs = List.of("run", "--model", "demo");

        AudioMetadataSidecarStore.WriteResult result = AudioMetadataSidecarStore.write(
                new AudioMetadataSidecarStore.WriteRequest(
                        audio, sidecar, "demo", "java", "standalone", "hello", "voice-1",
                        "wav", replayArgs, "aqli run --model demo", metadata));

        assertFalse(result.skippedBecausePathsMatch());
        assertEquals(sidecar.toAbsolutePath().normalize(), result.sidecarPath());
        assertTrue(Files.isRegularFile(sidecar));

        JsonNode payload = mapper.readTree(sidecar.toFile());
        assertEquals("aqli_audio_metadata", payload.path("type").asText());
        assertEquals(2, payload.path("schema_version").asInt());
        assertEquals(audio.toAbsolutePath().normalize().toString(), payload.path("output_path").asText());
        assertEquals(Files.size(audio), payload.path("output_size_bytes").asLong());
        assertEquals(MediaFileIntegrity.sha256Hex(audio), payload.path("output_sha256").asText());
        assertEquals("demo", payload.path("model").asText());
        assertEquals("java", payload.path("provider").asText());
        assertEquals("standalone", payload.path("runner").asText());
        assertEquals("voice-1", payload.path("voice_selector").asText());
        assertEquals("wav", payload.path("audio_format").asText());
        assertEquals("aqli run --model demo", payload.path("replay_command").asText());
        assertEquals("run", payload.path("replay_args").get(0).asText());
        assertEquals(24000, payload.path("metadata").path("audio_sample_rate").asInt());
    }

    @Test
    void skipsSidecarWhenItWouldOverwriteAudioOutput() throws Exception {
        Path audio = tempDir.resolve("generated.wav");
        Files.writeString(audio, "audio-bytes");

        AudioMetadataSidecarStore.WriteResult result = AudioMetadataSidecarStore.write(
                new AudioMetadataSidecarStore.WriteRequest(
                        audio, audio, "demo", "java", null, "hello", null,
                        "wav", List.of(), "", Map.of()));

        assertTrue(result.skippedBecausePathsMatch());
        assertEquals(audio.toAbsolutePath().normalize(), result.sidecarPath());
        assertEquals("audio-bytes", Files.readString(audio));
        assertFalse(Files.exists(tempDir.resolve(".generated.wav.lock")));
    }

    @Test
    void createsParentDirectoriesForSidecar() throws Exception {
        Path audio = tempDir.resolve("generated.wav");
        Path sidecar = tempDir.resolve("nested/deeper/metadata.json");
        Files.writeString(audio, "audio-bytes");

        AudioMetadataSidecarStore.write(new AudioMetadataSidecarStore.WriteRequest(
                audio, sidecar, null, null, null, null, null, "wav", List.of(), "", Map.of()));

        assertTrue(Files.isRegularFile(sidecar));
    }

    @Test
    void verifiesOutputSizeAndDigestAndSupportsExplicitOutputOverride() throws Exception {
        Path audio = tempDir.resolve("actual.wav");
        Path sidecar = tempDir.resolve("metadata.json");
        Files.writeString(audio, "verified-audio");
        Files.writeString(sidecar, """
                {
                  "type": "aqli_audio_metadata",
                  "output_path": "missing.wav",
                  "output_size_bytes": 14,
                  "output_sha256": "%s"
                }
                """.formatted(MediaFileIntegrity.sha256Hex(audio)));

        AudioMetadataSidecarStore.VerificationResult result =
                AudioMetadataSidecarStore.verify(sidecar, audio);

        assertEquals(audio.toAbsolutePath().normalize(), result.audioPath());
        assertEquals(Files.size(audio), result.sizeBytes());
        assertEquals(MediaFileIntegrity.sha256Hex(audio), result.sha256());
        assertFalse(Files.exists(tempDir.resolve(".metadata.json.lock")),
                "read-only verification must not create a lock file");
    }

    @Test
    void rejectsVerificationWhenOutputDigestDoesNotMatch() throws Exception {
        Path audio = tempDir.resolve("generated.wav");
        Path sidecar = tempDir.resolve("metadata.json");
        Files.writeString(audio, "audio-bytes");
        Files.writeString(sidecar, """
                {"output_path":"generated.wav","output_sha256":"0000"}
                """);

        assertThrows(IllegalArgumentException.class,
                () -> AudioMetadataSidecarStore.verify(sidecar, null));
    }

    @Test
    void refreshesExistingSidecarIntegrityFields() throws Exception {
        Path audio = tempDir.resolve("generated.wav");
        Path sidecar = tempDir.resolve("metadata.json");
        Files.writeString(audio, "updated-audio");
        Files.writeString(sidecar, """
                {"type":"aqli_audio_metadata","schema_version":1,"output_path":"generated.wav"}
                """);

        AudioMetadataSidecarStore.RefreshResult result =
                AudioMetadataSidecarStore.refresh(sidecar, null);

        JsonNode payload = mapper.readTree(sidecar.toFile());
        assertEquals(sidecar.toAbsolutePath().normalize(), result.sidecarPath());
        assertEquals(audio.toAbsolutePath().normalize(), result.audioPath());
        assertEquals(2, payload.path("schema_version").asInt());
        assertTrue(payload.hasNonNull("refreshed_at"));
        assertEquals(Files.size(audio), payload.path("output_size_bytes").asLong());
        assertEquals(MediaFileIntegrity.sha256Hex(audio), payload.path("output_sha256").asText());
    }

    @Test
    void preservesExistingMetadataWhenRefreshingIntegrityFields() throws Exception {
        Path audio = tempDir.resolve("generated.wav");
        Path sidecar = tempDir.resolve("metadata.json");
        Files.writeString(audio, "original-audio");
        String originalDigest = MediaFileIntegrity.sha256Hex(audio);
        Files.writeString(sidecar, """
                {
                  "type": "aqli_audio_metadata",
                  "schema_version": 1,
                  "output_path": "generated.wav",
                  "output_size_bytes": 14,
                  "output_sha256": "%s",
                  "model": "keep-audio-model",
                  "provider": "keep-provider",
                  "prompt": "keep audio prompt",
                  "voice_selector": "keep-voice",
                  "replay_args": ["run", "--model", "keep-audio-model"],
                  "metadata": {"custom": "keep-audio-metadata"}
                }
                """.formatted(originalDigest));
        Files.writeString(audio, "replacement-audio-content");

        AudioMetadataSidecarStore.RefreshResult result =
                AudioMetadataSidecarStore.refresh(sidecar, null);

        JsonNode payload = mapper.readTree(sidecar.toFile());
        String refreshedDigest = MediaFileIntegrity.sha256Hex(audio);
        assertEquals("keep-audio-model", payload.path("model").asText());
        assertEquals("keep-provider", payload.path("provider").asText());
        assertEquals("keep audio prompt", payload.path("prompt").asText());
        assertEquals("keep-voice", payload.path("voice_selector").asText());
        assertEquals("run", payload.path("replay_args").get(0).asText());
        assertEquals("keep-audio-metadata", payload.path("metadata").path("custom").asText());
        assertEquals(2, payload.path("schema_version").asInt());
        assertTrue(payload.hasNonNull("refreshed_at"));
        assertEquals(audio.toAbsolutePath().normalize().toString(), payload.path("output_path").asText());
        assertEquals(Files.size(audio), payload.path("output_size_bytes").asLong());
        assertEquals(refreshedDigest, payload.path("output_sha256").asText());
        assertFalse(originalDigest.equals(refreshedDigest));
        assertEquals(refreshedDigest, result.sha256());
    }

    @Test
    void leavesExistingSidecarUnchangedWhenRefreshCannotFindOutput() throws Exception {
        Path sidecar = tempDir.resolve("metadata.json");
        String original = """
                {"type":"aqli_audio_metadata","output_path":"missing.wav","output_sha256":"original"}
                """;
        Files.writeString(sidecar, original);

        assertThrows(IllegalArgumentException.class,
                () -> AudioMetadataSidecarStore.refresh(sidecar, null));

        assertEquals(original, Files.readString(sidecar));
    }

    @Test
    void concurrentWritesLeaveOneCompleteConsistentSidecar() throws Exception {
        Path audio = tempDir.resolve("concurrent.wav");
        Path sidecar = tempDir.resolve("concurrent-metadata.json");
        Files.writeString(audio, "shared-audio-output");
        int writers = 12;
        CountDownLatch ready = new CountDownLatch(writers);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(writers)) {
            List<Future<AudioMetadataSidecarStore.WriteResult>> writes = new java.util.ArrayList<>();
            for (int i = 0; i < writers; i++) {
                int writer = i;
                writes.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    String value = "writer-" + writer;
                    return AudioMetadataSidecarStore.write(new AudioMetadataSidecarStore.WriteRequest(
                            audio, sidecar, value, "provider-" + writer, "standalone",
                            value, "voice-" + writer, "wav", List.of(value), value, Map.of("writer", writer)));
                }));
            }

            ready.await();
            start.countDown();
            for (Future<AudioMetadataSidecarStore.WriteResult> write : writes) {
                write.get();
            }
        }

        JsonNode payload = mapper.readTree(sidecar.toFile());
        String model = payload.path("model").asText();
        assertTrue(model.matches("writer-[0-9]+"));
        String suffix = model.substring("writer-".length());
        assertEquals("provider-" + suffix, payload.path("provider").asText());
        assertEquals(model, payload.path("prompt").asText());
        assertEquals("voice-" + suffix, payload.path("voice_selector").asText());
        assertEquals(model, payload.path("replay_args").get(0).asText());
        assertEquals(Integer.parseInt(suffix), payload.path("metadata").path("writer").asInt());
        assertEquals(Files.size(audio), payload.path("output_size_bytes").asLong());
        assertEquals(MediaFileIntegrity.sha256Hex(audio), payload.path("output_sha256").asText());
    }

    @Test
    void audioStoreWaitsForAnotherProcessesSidecarTransaction() throws Exception {
        Path output = tempDir.resolve("cross-process.wav");
        Path sidecar = tempDir.resolve("cross-process-metadata.json");
        Path release = tempDir.resolve("release-store-writer");
        Path started = tempDir.resolve("store-writer-started");
        Path completed = tempDir.resolve("store-writer-completed");
        Files.writeString(output, "cross-process-audio-output");

        String java = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java").toString();
        String testClasses = Path.of(StoreWriteProcess.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI()).toString();
        String storeClasses = Path.of(AudioMetadataSidecarStore.class.getProtectionDomain()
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
            AudioMetadataSidecarStore.write(new AudioMetadataSidecarStore.WriteRequest(output, sidecar, "child-model", "child-provider",
                        "standalone", "child-prompt", "child-voice", "wav", List.of("child"),
                        "child replay", Map.of("origin", "child")));
            Files.createFile(completed);
        }
    }


    @Test
    void concurrentWritesLeaveOneCompleteConsistentSidecar() throws Exception {
        Path audio = tempDir.resolve("concurrent.wav");
        Path sidecar = tempDir.resolve("concurrent-metadata.json");
        Files.writeString(audio, "shared-audio-output");
        int writers = 12;
        CountDownLatch ready = new CountDownLatch(writers);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(writers)) {
            List<Future<AudioMetadataSidecarStore.WriteResult>> writes = new java.util.ArrayList<>();
            for (int i = 0; i < writers; i++) {
                int writer = i;
                writes.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    String value = "writer-" + writer;
                    return AudioMetadataSidecarStore.write(new AudioMetadataSidecarStore.WriteRequest(
                            audio, sidecar, value, "provider-" + writer, "standalone",
                            value, "voice-" + writer, "wav", List.of(value), value, Map.of("writer", writer)));
                }));
            }

            ready.await();
            start.countDown();
            for (Future<AudioMetadataSidecarStore.WriteResult> write : writes) {
                write.get();
            }
        }

        JsonNode payload = mapper.readTree(sidecar.toFile());
        String model = payload.path("model").asText();
        assertTrue(model.matches("writer-[0-9]+"));
        String suffix = model.substring("writer-".length());
        assertEquals("provider-" + suffix, payload.path("provider").asText());
        assertEquals(model, payload.path("prompt").asText());
        assertEquals("voice-" + suffix, payload.path("voice_selector").asText());
        assertEquals(model, payload.path("replay_args").get(0).asText());
        assertEquals(Integer.parseInt(suffix), payload.path("metadata").path("writer").asInt());
        assertEquals(Files.size(audio), payload.path("output_size_bytes").asLong());
        assertEquals(MediaFileIntegrity.sha256Hex(audio), payload.path("output_sha256").asText());
    }

    @Test
    void audioStoreWaitsForAnotherProcessesSidecarTransaction() throws Exception {
        Path output = tempDir.resolve("cross-process.wav");
        Path sidecar = tempDir.resolve("cross-process-metadata.json");
        Path started = tempDir.resolve("store-writer-started");
        Path completed = tempDir.resolve("store-writer-completed");
        Files.writeString(output, "cross-process-audio-output");

        String java = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java").toString();
        String classpath = String.join(File.pathSeparator, System.getProperty("java.class.path"),
                codeSource(StoreWriteProcess.class), codeSource(AudioMetadataSidecarStore.class),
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
            AudioMetadataSidecarStore.write(new AudioMetadataSidecarStore.WriteRequest(output, sidecar,
                    "child-model", "child-provider", "standalone", "child-prompt", "child-voice", "wav",
                    List.of("child"), "child replay", Map.of("origin", "child")));
            Files.createFile(completed);
        }
    }


    @Test
    void releasesSidecarTransactionWhenAtomicWriteFails() throws Exception {
        Path output = tempDir.resolve("generated.wav");
        Path sidecarDirectory = Files.createDirectory(tempDir.resolve("metadata.json"));
        Files.writeString(output, "audio-bytes");

        assertThrows(IOException.class, () -> AudioMetadataSidecarStore.write(
                new AudioMetadataSidecarStore.WriteRequest(output, sidecarDirectory, "demo", "java",
                        "standalone", "hello", "voice-1", "wav", List.of(), "aqli run --model demo", Map.of())));

        assertEquals("released",
                MediaMetadataSidecarFiles.withSidecarLock(sidecarDirectory, () -> "released"));
        assertTrue(Files.isDirectory(sidecarDirectory));
    }

}
