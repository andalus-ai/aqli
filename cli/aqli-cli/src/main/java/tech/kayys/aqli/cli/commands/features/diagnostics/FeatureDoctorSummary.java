package tech.kayys.aqli.cli.commands.features.diagnostics;

import java.util.LinkedHashMap;
import java.util.Map;

/** Immutable aggregate of extension doctor validation outcomes. */
public record FeatureDoctorSummary(
        int roots,
        int jars,
        int ok,
        int warning,
        int error,
        int collisions,
        int ignoredLegacyPaths,
        int pluginInstallCandidates,
        int pluginInstallReady,
        int pluginInstallNotReady,
        int tokenizerLockOk,
        int tokenizerLockMissing,
        int tokenizerLockStale) {

    public int exitCode() {
        return error == 0 ? 0 : 1;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("roots", roots);
        value.put("jars", jars);
        value.put("ok", ok);
        value.put("warning", warning);
        value.put("error", error);
        value.put("collisions", collisions);
        value.put("ignored_legacy_paths", ignoredLegacyPaths);
        value.put("plugin_install_candidates", pluginInstallCandidates);
        value.put("plugin_install_ready", pluginInstallReady);
        value.put("plugin_install_not_ready", pluginInstallNotReady);
        value.put("tokenizer_lock_ok", tokenizerLockOk);
        value.put("tokenizer_lock_missing", tokenizerLockMissing);
        value.put("tokenizer_lock_stale", tokenizerLockStale);
        return value;
    }
}
