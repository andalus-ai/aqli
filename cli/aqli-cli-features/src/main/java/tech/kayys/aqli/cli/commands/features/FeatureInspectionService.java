package tech.kayys.aqli.cli.commands.features;

import java.nio.file.InvalidPathException;
import com.fasterxml.jackson.databind.ObjectMapper;
import tech.kayys.aqli.cli.commands.FeaturesCommand;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static tech.kayys.aqli.cli.commands.features.FeatureModels.*;

/**
 * Inspects extension roots, JARs, packages, and detects capability collisions.
 */
public final class FeatureInspectionService {

    private FeatureInspectionService() {
    }

    public static FeatureRow featureRow(FeaturesCommand.ModelPipeline pipeline) {
        FeaturesCommand.PipelineDescriptor descriptor = safeDescriptor(pipeline);
        Map<String, Object> metadata = descriptor == null ? Map.of() : descriptor.metadata();
        String source = FeatureSupport.metadataText(metadata, "source", "kind", "origin");
        if (source.isBlank()) {
            source = "classpath";
        }
        return new FeatureRow(
                pipeline.id(),
                descriptor == null ? pipeline.id() : descriptor.name(),
                descriptor == null ? "" : descriptor.version(),
                FeaturesCommand.FeatureAdapterKinds.PIPELINE,
                descriptor == null ? "unknown" : descriptor.family(),
                descriptor == null ? List.of() : modalityNames(descriptor.inputModalities()),
                descriptor == null ? List.of() : modalityNames(descriptor.outputModalities()),
                descriptor == null ? List.of() : descriptor.tags(),
                metadata,
                pipeline.priority(),
                source,
                pipeline.getClass().getName(),
                FeatureSupport.codeSource(pipeline.getClass()));
    }

    public static FeaturesCommand.PipelineDescriptor safeDescriptor(FeaturesCommand.ModelPipeline pipeline) {
        try {
            return pipeline.descriptor();
        } catch (Exception ignored) {
            return null;
        }
    }

    public static List<String> modalityNames(List<FeaturesCommand.ModalityType> modalities) {
        if (modalities == null || modalities.isEmpty()) {
            return List.of();
        }
        return modalities.stream()
                .map(type -> type.name().toLowerCase())
                .toList();
    }


    public static FeatureDoctorReport inspectRuntimeFeaturePaths() {
        return inspectRuntimeFeaturePaths(List.of());
    }

    public static FeatureDoctorReport inspectRuntimeFeaturePaths(List<String> extraRoots) {
        return inspectFeatureRoots(FeatureSupport.runtimeFeatureRoots(extraRoots));
    }

    public static FeatureDoctorReport inspectConfiguredFeaturePaths(List<String> configuredRoots) {
        return inspectFeatureRoots(FeatureSupport.configuredFeatureRoots(configuredRoots));
    }

    public static FeatureDoctorReport inspectFeatureRoots(List<Path> roots) {
        List<FeatureRootReport> rootReports = new ArrayList<>();
        List<FeatureJarReport> jarReports = new ArrayList<>();
        for (Path root : roots) {
            boolean exists = Files.exists(root);
            boolean directory = Files.isDirectory(root);
            boolean regularFile = Files.isRegularFile(root);
            rootReports.add(new FeatureRootReport(root.toString(), exists, directory, regularFile));
            if (regularFile && FeatureSupport.isJar(root)) {
                FeatureInstallLockState lockState = FeatureInstallLockService.readInstallLock(root.getParent());
                jarReports.add(FeatureInstallLockService.applyInstallLock(root.getParent(), inspectJar(root), lockState));
            } else if (directory) {
                FeatureInstallLockState lockState = FeatureInstallLockService.readInstallLock(root);
                Set<String> seenJars = new LinkedHashSet<>();
                try (var stream = Files.list(root)) {
                    stream.filter(path -> Files.isRegularFile(path) && FeatureSupport.isJar(path))
                            .map(FeatureSupport::normalize)
                            .sorted()
                            .map(FeatureInspectionService::inspectJar)
                            .map(report -> {
                                Path jarPath = FeatureSupport.normalize(Path.of(report.path()));
                                Path name = jarPath.getFileName();
                                if (name != null) {
                                    seenJars.add(name.toString());
                                }
                                return FeatureInstallLockService.applyInstallLock(root, report, lockState);
                            })
                            .forEach(jarReports::add);
                    FeatureInstallLockService.missingLockedJars(root, seenJars, lockState).forEach(jarReports::add);
                } catch (Exception e) {
                    jarReports.add(new FeatureJarReport(root.toString(), false, List.of(), false, List.of(),
                            false, List.of(), false, List.of(), Map.of(), "", null,
                            Map.of(), "", null, Map.of(), Map.of(), List.of(),
                            "Failed to inspect directory: " + e.getMessage()));
                }
            }
        }
        return new FeatureDoctorReport(rootReports, jarReports);
    }


    public static FeatureCollisionReport detectFeatureCollisions(List<FeatureJarReport> jars) {
        Map<String, List<FeatureCollisionClaim>> extensionIds = new LinkedHashMap<>();
        Map<String, List<FeatureCollisionClaim>> featureIds = new LinkedHashMap<>();
        Map<String, List<FeatureCollisionClaim>> pipelineIds = new LinkedHashMap<>();
        Map<String, List<FeatureCollisionClaim>> adapterIds = new LinkedHashMap<>();
        Map<String, List<FeatureCollisionClaim>> modelFamilyIds = new LinkedHashMap<>();
        Map<String, List<FeatureCollisionClaim>> providerClasses = new LinkedHashMap<>();
        Map<String, List<FeatureCollisionClaim>> adapterProviderClasses = new LinkedHashMap<>();
        Map<String, List<FeatureCollisionClaim>> modelFamilyProviderClasses = new LinkedHashMap<>();
        Map<String, List<FeatureCollisionClaim>> implementationClasses = new LinkedHashMap<>();
        Map<String, List<FeatureCollisionClaim>> providerIds = new LinkedHashMap<>();

        for (FeatureJarReport jar : jars == null ? List.<FeatureJarReport>of() : jars) {
            if (jar == null || jar.error() != null && !jar.error().isBlank()) {
                continue;
            }
            String path = jar.path();
            Map<String, Object> manifest = jar.manifest();
            addCollisionClaim(extensionIds, FeatureManifestSupport.manifestValue(manifest, "id"), path, "manifest.id");
            for (String provider : jar.providers()) {
                addCollisionClaim(providerClasses, provider, path, FeatureConstants.SERVICE_ENTRY);
            }
            for (String provider : jar.adapterProviders()) {
                addCollisionClaim(adapterProviderClasses, provider, path, FeatureConstants.ADAPTER_SERVICE_ENTRY);
            }
            for (String provider : jar.modelFamilyProviders()) {
                addCollisionClaim(modelFamilyProviderClasses, provider, path, FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY);
            }
            int index = 0;
            for (Map<String, Object> capability : FeatureManifestSupport.manifestCapabilities(manifest)) {
                String source = FeatureSupport.firstNonBlank(FeatureManifestSupport.manifestValue(capability, "_manifest_source"), "capabilities");
                String kind = FeatureManifestSupport.manifestCapabilityKind(capability);
                String id = FeatureManifestSupport.manifestValue(capability, "id");
                String claimSource = source + "[" + index + "]" + (kind.isBlank() ? "" : ":" + kind);
                addCollisionClaim(featureIds, id, path, claimSource);
                if (FeaturesCommand.FeatureAdapterKinds.PIPELINE.equals(kind)) {
                    addCollisionClaim(pipelineIds, id, path, claimSource);
                } else if (FeaturesCommand.FeatureAdapterKinds.ADAPTER.equals(kind)) {
                    addCollisionClaim(adapterIds, id, path, claimSource);
                } else if (FeatureConstants.MODEL_FAMILY_KIND.equals(kind)) {
                    addCollisionClaim(modelFamilyIds, id, path, claimSource);
                }
                addCollisionClaim(implementationClasses, FeatureManifestSupport.manifestValue(capability, "class"), path, claimSource + ".class");
                addCollisionClaim(providerIds, FeatureManifestSupport.manifestValue(capability, "provider"), path, claimSource + ".provider");
                index++;
            }
        }

        List<FeatureCollisionItem> items = new ArrayList<>();
        items.addAll(collisionItems("extension_id", extensionIds));
        items.addAll(collisionItems("feature_id", featureIds));
        items.addAll(collisionItems("pipeline_id", pipelineIds));
        items.addAll(collisionItems("adapter_id", adapterIds));
        items.addAll(collisionItems("model_family_id", modelFamilyIds));
        items.addAll(collisionItems("provider_class", providerClasses));
        items.addAll(collisionItems("adapter_provider_class", adapterProviderClasses));
        items.addAll(collisionItems("model_family_provider_class", modelFamilyProviderClasses));
        items.addAll(collisionItems("implementation_class", implementationClasses));
        items.addAll(collisionItems("provider_id", providerIds));
        items.sort((left, right) -> {
            int kind = left.kind().compareTo(right.kind());
            return kind != 0 ? kind : left.value().compareTo(right.value());
        });
        return new FeatureCollisionReport(List.copyOf(items));
    }

    public static void addCollisionClaim(
            Map<String, List<FeatureCollisionClaim>> target,
            String value,
            String path,
            String source) {
        if (value == null || value.isBlank()) {
            return;
        }
        String key = value.trim();
        FeatureCollisionClaim claim = new FeatureCollisionClaim(
                path == null ? "" : path,
                source == null || source.isBlank() ? "unknown" : source);
        List<FeatureCollisionClaim> claims = target.computeIfAbsent(key, ignored -> new ArrayList<>());
        boolean exists = false;
        for (FeatureCollisionClaim existing : claims) {
            if (existing.path().equals(claim.path()) && existing.source().equals(claim.source())) {
                exists = true;
                break;
            }
        }
        if (!exists) {
            claims.add(claim);
        }
    }

    public static List<FeatureCollisionItem> collisionItems(
            String kind,
            Map<String, List<FeatureCollisionClaim>> claimsByValue) {
        List<FeatureCollisionItem> items = new ArrayList<>();
        for (Map.Entry<String, List<FeatureCollisionClaim>> entry : claimsByValue.entrySet()) {
            Set<String> paths = new LinkedHashSet<>();
            for (FeatureCollisionClaim claim : entry.getValue()) {
                paths.add(claim.path());
            }
            if (paths.size() > 1) {
                items.add(new FeatureCollisionItem(kind, entry.getKey(), List.copyOf(entry.getValue())));
            }
        }
        return items;
    }


    public static List<FeatureRow> scannedFeatureRows(FeatureDoctorReport report) {
        if (report == null || report.jars().isEmpty()) {
            return List.of();
        }
        List<FeatureRow> rows = new ArrayList<>();
        for (FeatureJarReport jar : report.jars()) {
            if (!jar.hasManifest()) {
                continue;
            }
            FeatureJarValidation validation = FeatureValidationService.validateJar(jar, false);
            Map<String, Object> manifest = jar.manifest();
            String featureId = FeatureManifestSupport.manifestValue(manifest, "id");
            String featureName = FeatureManifestSupport.manifestValue(manifest, "name");
            String version = FeatureManifestSupport.manifestValue(manifest, "version");
            for (Map<String, Object> capability : FeatureManifestSupport.manifestCapabilities(manifest)) {
                String kind = FeatureManifestSupport.manifestCapabilityKind(capability);
                String id = FeatureManifestSupport.manifestValue(capability, "id");
                if (id.isBlank()) {
                    id = featureId;
                }
                if (id.isBlank()) {
                    continue;
                }
                String name = FeatureSupport.firstNonBlank(FeatureManifestSupport.manifestValue(capability, "name"), featureName, id);
                String family = FeatureSupport.firstNonBlank(FeatureManifestSupport.manifestValue(capability, "family"), kind);
                Map<String, Object> metadata = new LinkedHashMap<>();
                metadata.put("source", "scan");
                metadata.put("validation", validation.status());
                metadata.put("feature_id", featureId);
                metadata.put("feature_name", featureName);
                metadata.put("feature_version", version);
                metadata.put("kind", kind);
                metadata.put("manifest_source", FeatureManifestSupport.manifestValue(capability, "_manifest_source"));
                metadata.put("jar", jar.path());
                FeatureManifestSupport.putManifestValue(metadata, capability, "provider");
                FeatureManifestSupport.putManifestValue(metadata, capability, "format");
                FeatureManifestSupport.putManifestValue(metadata, capability, "formats");
                FeatureManifestSupport.putManifestValue(metadata, capability, "targets");
                rows.add(new FeatureRow(
                        id,
                        name,
                        version,
                        kind,
                        family,
                        FeatureManifestSupport.manifestStringList(capability.get("inputs")),
                        FeatureManifestSupport.manifestStringList(capability.get("outputs")),
                        FeatureManifestSupport.manifestStringList(capability.get("tags")),
                        metadata,
                        0,
                        "scan-" + validation.status(),
                        FeatureManifestSupport.manifestValue(capability, "class"),
                        jar.path()));
            }
        }
        return List.copyOf(rows);
    }

    public static List<Path> installedJars(Path root) throws java.io.IOException {
        try (var stream = Files.list(root)) {
            return stream.filter(path -> Files.isRegularFile(path) && FeatureSupport.isJar(path))
                    .map(FeatureSupport::normalize)
                    .sorted()
                    .toList();
        }
    }

    public static FeatureInstallSource resolveExtensionInstallSource(Path source) throws java.io.IOException {
        Path normalized = FeatureSupport.normalize(source);
        if (FeatureSupport.isJar(normalized)) {
            return new FeatureInstallSource(normalized, normalized, null, null);
        }
        if (FeatureSupport.isZip(normalized)) {
            return resolveExtensionPackageSource(normalized);
        }
        throw new IllegalArgumentException("Extension artifact must be a .jar or .zip package: " + source);
    }

    public static FeatureInstallSource resolveExtensionPackageSource(Path packagePath) throws java.io.IOException {
        Path tempDir = null;
        try (ZipFile zip = new ZipFile(packagePath.toFile())) {
            ZipEntry packageEntry = findPackageManifestEntry(zip);
            Map<String, Object> packageManifest = readZipJsonObject(zip, packageEntry);
            String packageRoot = zipEntryRoot(packageEntry.getName());
            String artifactPath = packageJarArtifactPath(packageManifest);
            String artifactEntryName = safeZipEntryName(packageRoot, artifactPath);
            ZipEntry artifactEntry = zip.getEntry(artifactEntryName);
            if (artifactEntry == null || artifactEntry.isDirectory()) {
                throw new IllegalArgumentException("Extension package jar artifact not found: " + artifactEntryName);
            }
            tempDir = Files.createTempDirectory("aqli-extension-package.");
            String filename = Path.of(artifactPath.replace('\\', '/')).getFileName().toString();
            Path tempJar = FeatureSupport.normalize(tempDir.resolve(filename));
            try (var input = zip.getInputStream(artifactEntry)) {
                Files.copy(input, tempJar, StandardCopyOption.REPLACE_EXISTING);
            }
            FeaturePackageReport packageReport = new FeaturePackageReport(
                    packagePath.toString(),
                    packageManifest,
                    packageEntry.getName(),
                    artifactEntryName,
                    filename,
                    Files.size(packagePath),
                    FeatureSupport.sha256(packagePath),
                    Files.size(tempJar),
                    FeatureSupport.sha256(tempJar));
            return new FeatureInstallSource(packagePath, tempJar, packageReport, tempDir);
        } catch (Exception e) {
            if (tempDir != null) {
                FeatureSupport.deleteRecursively(tempDir);
            }
            if (e instanceof java.io.IOException io) {
                throw io;
            }
            if (e instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    public static ZipEntry findPackageManifestEntry(ZipFile zip) {
        List<? extends ZipEntry> entries = zip.stream()
                .filter(entry -> entry != null && !entry.isDirectory())
                .filter(entry -> {
                    String name = entry.getName();
                    return FeatureConstants.PACKAGE_MANIFEST_ENTRY.equals(name) || name.endsWith("/" + FeatureConstants.PACKAGE_MANIFEST_ENTRY);
                })
                .toList();
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("Extension package is missing " + FeatureConstants.PACKAGE_MANIFEST_ENTRY);
        }
        if (entries.size() > 1) {
            throw new IllegalArgumentException("Extension package contains multiple " + FeatureConstants.PACKAGE_MANIFEST_ENTRY + " files");
        }
        return entries.get(0);
    }

    public static Map<String, Object> readZipJsonObject(ZipFile zip, ZipEntry entry) throws java.io.IOException {
        try (var input = zip.getInputStream(entry)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> value = new ObjectMapper().readValue(input, Map.class);
            return value == null ? Map.of() : value;
        }
    }

    public static String packageJarArtifactPath(Map<String, Object> packageManifest) {
        String path = FeatureManifestSupport.manifestValue(packageJarArtifact(packageManifest), "path").replace('\\', '/');
        if (!path.isBlank()) {
            return path;
        }
        throw new IllegalArgumentException("Extension package has no java-jar artifact in " + FeatureConstants.PACKAGE_MANIFEST_ENTRY);
    }

    public static Map<String, Object> packageJarArtifact(Map<String, Object> packageManifest) {
        for (Map<String, Object> artifact : FeatureManifestSupport.manifestObjectList(packageManifest, "artifacts")) {
            String type = FeatureManifestSupport.manifestValue(artifact, "type");
            String path = FeatureManifestSupport.manifestValue(artifact, "path").replace('\\', '/');
            if (!path.isBlank() && path.endsWith(".jar")
                    && (type.isBlank() || "java-jar".equals(type) || "jar".equals(type))) {
                return artifact;
            }
        }
        return Map.of();
    }

    public static String zipEntryRoot(String entryName) {
        int slash = entryName == null ? -1 : entryName.lastIndexOf('/');
        return slash < 0 ? "" : entryName.substring(0, slash + 1);
    }

    public static String safeZipEntryName(String root, String relative) {
        String cleanRoot = root == null ? "" : root;
        String cleanRelative = relative == null ? "" : relative.replace('\\', '/');
        if (cleanRelative.isBlank() || cleanRelative.startsWith("/") || cleanRelative.contains("\0")) {
            throw new IllegalArgumentException("Invalid extension package artifact path: " + relative);
        }
        for (String part : cleanRelative.split("/")) {
            if (part.isBlank() || ".".equals(part) || "..".equals(part)) {
                throw new IllegalArgumentException("Invalid extension package artifact path: " + relative);
            }
        }
        return cleanRoot + cleanRelative;
    }


    public static FeatureJarReport inspectJar(Path jarPath) {
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            ServiceEntry serviceEntry = FeatureManifestSupport.readServiceEntry(jar, FeatureConstants.SERVICE_ENTRY);
            ServiceEntry adapterServiceEntry = FeatureManifestSupport.readServiceEntry(jar, FeatureConstants.ADAPTER_SERVICE_ENTRY);
            ServiceEntry modelFamilyServiceEntry = FeatureManifestSupport.readServiceEntry(jar, FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY);
            ServiceEntry aqliPluginServiceEntry = FeatureManifestSupport.readServiceEntry(jar, FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY);
            ManifestEntry manifestEntry = FeatureManifestSupport.readManifestEntry(jar);
            ManifestEntry pluginDescriptorEntry = FeatureManifestSupport.readManifestEntry(jar, FeatureConstants.PLUGIN_DESCRIPTOR_ENTRY);
            Map<String, Boolean> classPresence = FeatureManifestSupport.classPresence(
                    jar,
                    serviceEntry.providers(),
                    adapterServiceEntry.providers(),
                    modelFamilyServiceEntry.providers(),
                    aqliPluginServiceEntry.providers(),
                    manifestEntry.manifest(),
                    pluginDescriptorEntry.manifest());
            return new FeatureJarReport(
                    jarPath.toString(),
                    serviceEntry.present(),
                    serviceEntry.providers(),
                    adapterServiceEntry.present(),
                    adapterServiceEntry.providers(),
                    modelFamilyServiceEntry.present(),
                    modelFamilyServiceEntry.providers(),
                    aqliPluginServiceEntry.present(),
                    aqliPluginServiceEntry.providers(),
                    pluginDescriptorEntry.manifest(),
                    pluginDescriptorEntry.entryName(),
                    pluginDescriptorEntry.error(),
                    manifestEntry.manifest(),
                    manifestEntry.entryName(),
                    manifestEntry.error(),
                    classPresence,
                    Map.of(),
                    List.of(),
                    null);
        } catch (Exception e) {
            return new FeatureJarReport(jarPath.toString(), false, List.of(), false, List.of(), false, List.of(),
                    false, List.of(), Map.of(), "", null, Map.of(), "", null,
                    Map.of(), Map.of(), List.of(), e.getMessage());
        }
    }


    public static boolean matchesTarget(Path root, FeatureJarReport report, String rawTarget) {
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isEmpty()) {
            return false;
        }
        Path path = FeatureSupport.normalize(Path.of(report.path()));
        String filename = path.getFileName() == null ? "" : path.getFileName().toString();
        String stem = filename.endsWith(".jar") ? filename.substring(0, filename.length() - 4) : filename;
        if (target.equals(filename) || target.equals(stem) || target.equals(path.toString())) {
            return true;
        }
        try {
            Path targetPath = FeatureSupport.normalize(Path.of(target));
            if (targetPath.equals(path) && targetPath.startsWith(root)) {
                return true;
            }
        } catch (InvalidPathException ignored) {
            // Fall through to manifest/provider matching.
        }
        if (target.equals(FeatureManifestSupport.manifestValue(report.manifest(), "id"))) {
            return true;
        }
        Map<String, Object> pluginDescriptor = report.pluginDescriptor();
        if (target.equals(FeatureManifestSupport.manifestValue(pluginDescriptor, "id"))) {
            return true;
        }
        String pluginMainClass = FeatureManifestSupport.manifestValue(pluginDescriptor, "mainClass");
        if (target.equals(pluginMainClass) || target.equals(FeatureSupport.simpleClassName(pluginMainClass))) {
            return true;
        }
        for (String provider : report.providers()) {
            if (target.equals(provider) || target.equals(FeatureSupport.simpleClassName(provider))) {
                return true;
            }
        }
        for (String provider : report.adapterProviders()) {
            if (target.equals(provider) || target.equals(FeatureSupport.simpleClassName(provider))) {
                return true;
            }
        }
        for (String provider : report.modelFamilyProviders()) {
            if (target.equals(provider) || target.equals(FeatureSupport.simpleClassName(provider))) {
                return true;
            }
        }
        for (String provider : report.aqliPluginProviders()) {
            if (target.equals(provider) || target.equals(FeatureSupport.simpleClassName(provider))) {
                return true;
            }
        }
        for (String familyId : FeatureManifestSupport.manifestModelFamilyIds(report.manifest())) {
            if (target.equals(familyId) || target.equals("model-family/" + familyId)) {
                return true;
            }
        }
        for (String capabilityId : FeatureManifestSupport.manifestCapabilityIds(report.manifest())) {
            if (target.equals(capabilityId)) {
                return true;
            }
        }
        return false;
    }

}
