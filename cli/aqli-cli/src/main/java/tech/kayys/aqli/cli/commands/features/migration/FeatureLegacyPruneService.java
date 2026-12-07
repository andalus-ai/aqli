package tech.kayys.aqli.cli.commands.features.migration;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/** Application workflow for pruning one legacy extension artifact. */
public final class FeatureLegacyPruneService {
    private FeatureLegacyPruneService() {}
    public static <T,B> Result<T,B> process(Request request, List<Preferred<T>> preferred, Operations<T,B> operations) {
        try {
            Path root=request.sourceRoot().toAbsolutePath().normalize();
            Path jar=request.sourceJar().toAbsolutePath().normalize();
            if(!jar.startsWith(root)) throw new IOException("Legacy extension path escapes source root: "+jar);
            T source=operations.inspector().inspect(jar);
            boolean readable=operations.readability().isReadable(source);
            boolean targetMatches=readable && (request.target()==null || request.target().isBlank()
                    || operations.targetMatcher().matches(root,source,request.target()));
            FeatureIdentityMatcher.Match<Preferred<T>> match =
                    readable && targetMatches ? bestMatch(source,preferred,operations) : null;
            FeatureLegacyPruneDecisionPolicy.Decision decision =
                    FeatureLegacyPruneDecisionPolicy.decide(readable,targetMatches,match!=null);
            if(decision==FeatureLegacyPruneDecisionPolicy.Decision.UNREADABLE)
                return new Result<>(Status.UNREADABLE,source,null,List.of(),request.dryRun(),null,null);
            if(decision==FeatureLegacyPruneDecisionPolicy.Decision.TARGET_FILTERED)
                return new Result<>(Status.TARGET_FILTERED,source,null,List.of(),request.dryRun(),null,null);
            if(decision==FeatureLegacyPruneDecisionPolicy.Decision.NO_PREFERRED_MATCH)
                return new Result<>(Status.NO_PREFERRED_MATCH,source,null,List.of(),request.dryRun(),null,null);
            FeatureLegacyPruneExecutor.Result<B> execution=FeatureLegacyPruneExecutor.execute(
                    new FeatureLegacyPruneExecutor.Request(root,jar,request.dryRun(),request.backupReason()),
                    operations.executorOperations());
            return new Result<>(Status.ARCHIVED,source,match.value().value(),match.reasons(),
                    execution.dryRun(),execution.backup(),null);
        } catch(Exception failure) {
            return new Result<>(Status.FAILED,null,null,List.of(),request.dryRun(),null,
                    failure.getMessage()==null?failure.getClass().getSimpleName():failure.getMessage());
        }
    }
    private static <T,B> FeatureIdentityMatcher.Match<Preferred<T>> bestMatch(
            T source,List<Preferred<T>> preferred,Operations<T,B> operations) throws Exception {
        if(source==null || preferred==null || preferred.isEmpty()) return null;
        List<FeatureIdentityMatcher.Candidate<Preferred<T>>> candidates=preferred.stream()
                .filter(java.util.Objects::nonNull)
                .map(item->new FeatureIdentityMatcher.Candidate<>(item,item.claims())).toList();
        return FeatureIdentityMatcher.bestMatch(operations.identityClaims().claims(source),candidates).orElse(null);
    }
    public record Request(Path sourceRoot,Path sourceJar,String target,boolean dryRun,String backupReason) {
        public Request {
            if(sourceRoot==null || sourceJar==null) throw new IllegalArgumentException("source paths are required");
            backupReason=backupReason==null || backupReason.isBlank()?"prune-legacy":backupReason;
        }
    }
    public record Preferred<T>(T value,Set<String> claims) {
        public Preferred { claims=claims==null?Set.of():Set.copyOf(claims); }
    }
    public record Result<T,B>(Status status,T source,T match,List<String> matchReasons,boolean dryRun,B backup,String error) {
        public Result { matchReasons=matchReasons==null?List.of():List.copyOf(matchReasons); }
    }
    public enum Status { UNREADABLE,TARGET_FILTERED,NO_PREFERRED_MATCH,ARCHIVED,FAILED }
    public record Operations<T,B>(Inspector<T> inspector,Readability<T> readability,TargetMatcher<T> targetMatcher,
            IdentityClaims<T> identityClaims,FeatureLegacyPruneExecutor.Operations<B> executorOperations) {
        public Operations {
            if(inspector==null || readability==null || targetMatcher==null || identityClaims==null || executorOperations==null)
                throw new IllegalArgumentException("All legacy prune operations are required");
        }
    }
    @FunctionalInterface public interface Inspector<T> { T inspect(Path jar) throws Exception; }
    @FunctionalInterface public interface Readability<T> { boolean isReadable(T report) throws Exception; }
    @FunctionalInterface public interface TargetMatcher<T> { boolean matches(Path root,T report,String target) throws Exception; }
    @FunctionalInterface public interface IdentityClaims<T> { Set<String> claims(T report) throws Exception; }
}
