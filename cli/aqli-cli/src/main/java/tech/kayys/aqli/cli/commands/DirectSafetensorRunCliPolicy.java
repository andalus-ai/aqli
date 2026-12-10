package tech.kayys.aqli.cli.commands;

import java.nio.file.Path;

import tech.kayys.aqli.cli.commands.route.SafetensorCompatibilityPreflightValidator;
import tech.kayys.aqli.safetensor.engine.route.DirectSafetensorRoutePolicy;
import tech.kayys.aqli.safetensor.engine.route.DirectSafetensorRunProfile;

/**
 * Adapts run-command Safetensors options to the runtime's direct-route policy.
 */
final class DirectSafetensorRunCliPolicy {

    private DirectSafetensorRunCliPolicy() {
    }

    static boolean shouldUseDirectRun(
            String providerId,
            String localPath,
            String sessionId,
            String grammar,
            String prompt,
            boolean directInferenceEngineAvailable) {
        Path checkpointPath = SafetensorCompatibilityPreflightValidator.resolveCheckpointDirectory(localPath);
        return DirectSafetensorRoutePolicy.shouldUseDirectRun(
                providerId,
                checkpointPath,
                checkpointPath != null
                        && SafetensorCompatibilityPreflightValidator.isSafetensorCheckpointDir(
                                checkpointPath.toString()),
                sessionId,
                grammar,
                prompt,
                directInferenceEngineAvailable);
    }

    static DirectSafetensorRunProfile profileForProvider(String providerId, String localPath) {
        return DirectSafetensorRoutePolicy.profileForProvider(
                providerId,
                SafetensorCompatibilityPreflightValidator.resolveCheckpointDirectory(localPath));
    }

    static String effectiveSystemPrompt(String systemPrompt, String providerId, String localPath) {
        return DirectSafetensorRoutePolicy.effectiveSystemPrompt(
                systemPrompt,
                profileForProvider(providerId, localPath));
    }

    static boolean effectiveDirect(boolean direct, boolean explicitJavaEngine, String localPath) {
        return direct || (explicitJavaEngine
                && SafetensorRunModelSourceResolver.isSafetensorModelPath(localPath));
    }

    static String declineReason(
            String localPath,
            String prompt,
            String sessionId,
            String grammar,
            boolean directInferenceEngineAvailable) {
        if (!directInferenceEngineAvailable) {
            return "the DirectInferenceEngine bean is not available in this runtime";
        }
        if (prompt == null || prompt.isBlank()) {
            return "the direct engine currently needs --prompt";
        }
        if (sessionId != null && !sessionId.isBlank()) {
            return "--session is not supported by the direct engine";
        }
        if (grammar != null && !grammar.isBlank()) {
            return "--grammar is not supported by the direct engine";
        }
        Path checkpoint = SafetensorCompatibilityPreflightValidator.resolveCheckpointDirectory(localPath);
        if (checkpoint != null) {
            DirectSafetensorRunProfile profile = DirectSafetensorRunProfile.load(checkpoint);
            if (profile.nativeBf16Matvec()) {
                return "this checkpoint uses the guarded native-BF16 profile, which is not enabled for direct CLI runs";
            }
            if (!DirectSafetensorRoutePolicy.isArchitectureSupported(profile.config())) {
                return DirectSafetensorRoutePolicy.architectureDeclineReason(profile.config());
            }
        }
        return "the direct run policy declined this checkpoint";
    }
}
