package tech.kayys.aqli.cli.commands;

import tech.kayys.aqli.sdk.route.RunnerRouteReport;
import tech.kayys.aqli.safetensor.engine.route.DirectSafetensorRoutePolicy;
import tech.kayys.aqli.cli.commands.route.SafetensorCompatibilityPreflightValidator;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Prepares and validates the execution route for a locally resolved model.
 *
 * <p>Provider-compatible artifact resolution and alternate-runtime selection
 * remain in their existing owners; this class coordinates their order and
 * returns the resulting route state and CLI messages.</p>
 */
public final class RunExecutionRoutePreparationCoordinator {

    private RunExecutionRoutePreparationCoordinator() {
    }

    public record Options(
            AqliRuntime runtime,
            String providerId,
            String modelId,
            String localPath,
            String format,
            boolean providerExplicit,
            boolean preferAlternateRuntime,
            RunnerRouteReport routeReport,
            boolean quietOutput) {
    }

    public record Result(
            boolean allowed,
            String providerId,
            String modelId,
            String localPath,
            String format,
            RunnerRouteReport routeReport,
            List<String> standardOutput,
            List<String> standardError) {
        public Result {
            standardOutput = List.copyOf(standardOutput);
            standardError = List.copyOf(standardError);
        }
    }

    public static Result prepare(
            Options options,
            Predicate<String> providerActive,
            Predicate<String> runtimeRouteActive) {
        String providerId = options.providerId();
        String modelId = options.modelId();
        String localPath = options.localPath();
        String format = options.format();
        RunnerRouteReport routeReport = options.routeReport();
        List<String> notices = new ArrayList<>();
        List<String> standardOutput = new ArrayList<>();
        List<String> standardError = new ArrayList<>();

        ProviderLocalPathResolver.Result providerPath =
                ProviderLocalPathResolver.resolve(
                        options.runtime(),
                        providerId,
                        modelId,
                        localPath,
                        SafetensorCompatibilityPreflightValidator::isSafetensorCheckpointDir,
                        SafetensorCompatibilityPreflightValidator::isSafetensorWeightFile,
                        standardOutput::add,
                        standardError::add);
        if (!providerPath.ok()) {
            return result(false, providerId, modelId, providerPath.localPath(), format,
                    routeReport, standardOutput, standardError);
        }
        localPath = providerPath.localPath();

        CliLocalModelResolver localModelResolver = new CliLocalModelResolver();

        DirectSafetensorRoutePolicy.AlternateRuntimeSelection gemma3 =
                DirectSafetensorRoutePolicy.selectGemma3AlternateRuntime(
                        providerId, modelId, localPath, options.providerExplicit(),
                        options.preferAlternateRuntime(), providerActive);
        addNotice(notices, gemma3);
        if (gemma3.selected()) {
            String previousProviderId = providerId;
            String previousFormat = format;
            providerId = gemma3.provider();
            localPath = gemma3.localPath();
            format = gemma3.format();
            routeReport = routeReport.withRuntimeRedirect(
                    previousProviderId, previousFormat, providerId, format,
                    gemma3.reason(), gemma3.cacheHit(), gemma3.cacheKind());
            if ("gguf".equalsIgnoreCase(format)) {
                modelId = localPath;
            }
        }

        DirectSafetensorRoutePolicy.AlternateRuntimeSelection gemma4MobileQat =
                DirectSafetensorRoutePolicy.selectGemma4MobileQatAlternateRuntime(
                        providerId, modelId, localPath, options.providerExplicit(),
                        options.preferAlternateRuntime(), runtimeRouteActive,
                        localModelResolver::resolveLiteRtModel);
        addNotice(notices, gemma4MobileQat);
        if (gemma4MobileQat.selected()) {
            String previousProviderId = providerId;
            String previousFormat = format;
            providerId = gemma4MobileQat.provider();
            localPath = gemma4MobileQat.localPath();
            format = gemma4MobileQat.format();
            routeReport = routeReport.withRuntimeRedirect(
                    previousProviderId, previousFormat, providerId, format,
                    gemma4MobileQat.reason(), gemma4MobileQat.cacheHit(),
                    gemma4MobileQat.cacheKind());
        }

        DirectSafetensorRoutePolicy.AlternateRuntimeSelection nativeBf16Matvec =
                DirectSafetensorRoutePolicy.selectGemma4TextAlternateRuntime(
                        providerId, modelId, localPath, options.providerExplicit(),
                        options.preferAlternateRuntime(), runtimeRouteActive,
                        localModelResolver);
        addNotice(notices, nativeBf16Matvec);
        if (nativeBf16Matvec.selected()) {
            String previousProviderId = providerId;
            String previousFormat = format;
            providerId = nativeBf16Matvec.provider();
            localPath = nativeBf16Matvec.localPath();
            modelId = localPath;
            format = nativeBf16Matvec.format();
            routeReport = routeReport.withRuntimeRedirect(
                    previousProviderId, previousFormat, providerId, format,
                    nativeBf16Matvec.reason(), nativeBf16Matvec.cacheHit(),
                    nativeBf16Matvec.cacheKind());
        }

        DirectSafetensorRoutePolicy.AlternateRuntimeSelection communityTextGguf =
                DirectSafetensorRoutePolicy.selectCommunityTextGgufAlternateRuntime(
                        providerId, modelId, localPath, options.providerExplicit(),
                        options.preferAlternateRuntime(), runtimeRouteActive,
                        localModelResolver);
        addNotice(notices, communityTextGguf);
        if (communityTextGguf.selected()) {
            String previousProviderId = providerId;
            String previousFormat = format;
            providerId = communityTextGguf.provider();
            localPath = communityTextGguf.localPath();
            modelId = localPath;
            format = communityTextGguf.format();
            routeReport = routeReport.withRuntimeRedirect(
                    previousProviderId, previousFormat, providerId, format,
                    communityTextGguf.reason(), communityTextGguf.cacheHit(),
                    communityTextGguf.cacheKind());
        }

        if (!options.quietOutput()) {
            standardOutput.addAll(notices);
        }

        DirectSafetensorRoutePolicy.RouteValidation validation =
                RunRouteValidationCoordinator.validateExecutionRoute(providerId, modelId, localPath);
        if (!validation.allowed()) {
            standardError.addAll(validation.messages());
            return result(false, providerId, modelId, localPath, format,
                    routeReport, standardOutput, standardError);
        }

        return result(true, providerId, modelId, localPath, format,
                routeReport, standardOutput, standardError);
    }

    private static Result result(
            boolean allowed,
            String providerId,
            String modelId,
            String localPath,
            String format,
            RunnerRouteReport routeReport,
            List<String> standardOutput,
            List<String> standardError) {
        return new Result(allowed, providerId, modelId, localPath, format,
                routeReport, standardOutput, standardError);
    }

    private static void addNotice(
            List<String> notices,
            DirectSafetensorRoutePolicy.AlternateRuntimeSelection selection) {
        if (selection.hasNotice()) {
            notices.add(selection.notice());
        }
    }
}
