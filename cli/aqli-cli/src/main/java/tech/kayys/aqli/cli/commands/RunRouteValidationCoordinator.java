package tech.kayys.aqli.cli.commands;

<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.route.LiteRtRoutePreflightValidator;
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import tech.kayys.aqli.sdk.route.RoutePreflightReport;
import tech.kayys.aqli.sdk.route.RouteReportPayloads;
import tech.kayys.aqli.sdk.route.RunnerRouteReport;
import tech.kayys.aqli.safetensor.engine.route.DirectSafetensorRoutePolicy;
import tech.kayys.aqli.safetensor.engine.route.DirectSafetensorRoutePreflight;
<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.route.SafetensorCompatibilityPreflightValidator;

import java.util.List;
=======

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Coordinates selected-route validation and route-report preparation for the
 * {@code run} CLI adapter.
 *
<<<<<<< HEAD
 * <p>This class does not select a runtime route or execute inference. It applies
 * selected-route preflight policy and prepares structured route reports; terminal
 * output and process lifecycle remain the responsibility of the CLI command.</p>
=======
 * <p>This class does not select a runtime route or execute inference. It prepares
 * the structured route-report payload; terminal output and process lifecycle remain
 * the responsibility of the CLI command.</p>
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
 */
public final class RunRouteValidationCoordinator {

    private RunRouteValidationCoordinator() {
    }

    public static DirectSafetensorRoutePolicy.RouteValidation validateExecutionRoute(
            String providerId,
            String modelId,
            String localPath) {
        return DirectSafetensorRoutePolicy.validateGemma3ExecutionRoute(
                providerId, modelId, localPath);
    }

<<<<<<< HEAD
    public static PreparedExecutionRoute prepareExecutionRoute(ExecutionRouteOptions options) {
        String providerId = options.providerId();
        String executionProviderId = RouteExecutionProviderResolver.resolve(
                providerId,
                options.localPath(),
                SafetensorCompatibilityPreflightValidator::isSafetensorCheckpointDir,
                SafetensorCompatibilityPreflightValidator::isSafetensorWeightFile);
        RunnerRouteReport routeReport =
                options.routeReport().withEffectiveRoute(executionProviderId, options.format());

        if (options.directExecution()) {
            providerId = "safetensor";
            executionProviderId = "safetensor";
            routeReport = routeReport.withEffectiveRoute(executionProviderId, options.format());
        }

        routeReport = RouteBenchmarkProfileCoordinator.applyCachedProfile(
                routeReport,
                options.requestedModelRef(),
                options.modelId(),
                options.localPath());
        ExecutionRouteValidation validation = validatePreparedExecutionRoute(
                executionProviderId,
                options.modelId(),
                options.localPath(),
                options.hasInputImages(),
                options.ocrMode());
        return new PreparedExecutionRoute(
                providerId,
                executionProviderId,
                routeReport,
                routeReport.toMetadata(),
                validation);
    }

    public static ExecutionRouteValidation validatePreparedExecutionRoute(
            String executionProviderId,
            String modelId,
            String localPath,
            boolean hasInputImages,
            boolean ocrMode) {
        String liteRtFailure = LiteRtRoutePreflightValidator.detectUnsupported(executionProviderId, localPath);
        if (liteRtFailure != null) {
            return new ExecutionRouteValidation(false, 0, List.of(liteRtFailure));
        }

        DirectSafetensorRoutePolicy.RouteValidation multimodalValidation =
                DirectSafetensorRoutePolicy.validateGemma4UnifiedMultimodalExecutionRoute(
                        executionProviderId, modelId, localPath, hasInputImages, ocrMode);
        if (!multimodalValidation.allowed()) {
            return new ExecutionRouteValidation(false, 1, multimodalValidation.messages());
        }

        DirectSafetensorRoutePolicy.RouteValidation unifiedValidation =
                DirectSafetensorRoutePolicy.validateGemma4UnifiedExecutionRoute(
                        executionProviderId, modelId, localPath);
        if (!unifiedValidation.allowed()) {
            return new ExecutionRouteValidation(false, 1, unifiedValidation.messages());
        }

        return new ExecutionRouteValidation(true, 0, List.of());
    }

=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    public static RouteReportResult prepareRouteReport(
            RunnerRouteReport routeReport,
            String requestedModelRef,
            String modelId,
            String localPath,
            String selectedProviderId,
            String format,
            boolean directExecution,
            boolean allowPull,
            boolean repositoryResolutionSkipped,
            boolean requireLocal,
            boolean hasInputImages,
            boolean ocrMode,
            UnaryOperator<RunnerRouteReport> routeProfile) {

        String executionProviderId = selectedProviderId;
        RunnerRouteReport effectiveRouteReport =
                routeReport.withEffectiveRoute(executionProviderId, format);
        if (directExecution) {
            executionProviderId = "safetensor";
            effectiveRouteReport =
                    effectiveRouteReport.withEffectiveRoute(executionProviderId, format);
        }
        if (routeProfile != null) {
            effectiveRouteReport = routeProfile.apply(effectiveRouteReport);
        }

        RoutePreflightReport preflight = RoutePreflightReport.evaluate(
                requestedModelRef,
                modelId,
                localPath,
                executionProviderId,
                format,
                allowPull,
                requireLocal);
        preflight = DirectSafetensorRoutePreflight.applyGemma4UnifiedValidation(
                preflight,
                executionProviderId,
                modelId,
                localPath,
                hasInputImages,
                ocrMode);

        Map<String, Object> payload = RouteReportPayloads.routeReportPayload(
                effectiveRouteReport,
                requestedModelRef,
                modelId,
                localPath,
                executionProviderId,
                format,
                allowPull,
                repositoryResolutionSkipped,
                preflight);
        return new RouteReportResult(payload, preflight.exitCode());
    }

    public record RouteReportResult(Map<String, Object> payload, int exitCode) {
    }
<<<<<<< HEAD

    public record ExecutionRouteOptions(
            RunnerRouteReport routeReport,
            String requestedModelRef,
            String modelId,
            String localPath,
            String providerId,
            String format,
            boolean directExecution,
            boolean hasInputImages,
            boolean ocrMode) {
    }

    public record PreparedExecutionRoute(
            String providerId,
            String executionProviderId,
            RunnerRouteReport routeReport,
            Map<String, Object> metadata,
            ExecutionRouteValidation validation) {
    }

    public record ExecutionRouteValidation(boolean allowed, int exitCode, List<String> messages) {
        public ExecutionRouteValidation {
            messages = List.copyOf(messages);
        }
    }
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
}
