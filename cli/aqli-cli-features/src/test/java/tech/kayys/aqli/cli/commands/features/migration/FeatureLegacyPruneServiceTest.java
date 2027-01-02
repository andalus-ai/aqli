package tech.kayys.aqli.cli.commands.features.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FeatureLegacyPruneServiceTest {
    private static final Path ROOT=Path.of("/tmp/legacy"), JAR=ROOT.resolve("a.jar");
    @Test void strongIdentityMatchArchivesInDryRun() {
        var result=FeatureLegacyPruneService.process(new FeatureLegacyPruneService.Request(ROOT,JAR,null,true,"test"),
                List.of(new FeatureLegacyPruneService.Preferred<>("preferred",Set.of("provider:sample"))),
                operations(true,true,Set.of("provider:sample")));
        assertEquals(FeatureLegacyPruneService.Status.ARCHIVED,result.status());
        assertEquals("preferred",result.match());
        assertEquals(true,result.dryRun());
    }
    @Test void unreadableSkipsTargetAndIdentityMatching() {
        var result=FeatureLegacyPruneService.process(new FeatureLegacyPruneService.Request(ROOT,JAR,"x",true,"test"),
                List.of(),operations(false,true,Set.of()));
        assertEquals(FeatureLegacyPruneService.Status.UNREADABLE,result.status());
    }
    @Test void targetFilterPreventsIdentityMatching() {
        var result=FeatureLegacyPruneService.process(new FeatureLegacyPruneService.Request(ROOT,JAR,"x",true,"test"),
                List.of(new FeatureLegacyPruneService.Preferred<>("preferred",Set.of("provider:sample"))),
                operations(true,false,Set.of("provider:sample")));
        assertEquals(FeatureLegacyPruneService.Status.TARGET_FILTERED,result.status());
    }
    @Test void filenameOnlyClaimIsNotStrongEnough() {
        var result=FeatureLegacyPruneService.process(new FeatureLegacyPruneService.Request(ROOT,JAR,null,true,"test"),
                List.of(new FeatureLegacyPruneService.Preferred<>("preferred",Set.of("filename:a.jar"))),
                operations(true,true,Set.of("filename:a.jar")));
        assertEquals(FeatureLegacyPruneService.Status.NO_PREFERRED_MATCH,result.status());
    }
    @Test void pathEscapeIsRejected() {
        var result=FeatureLegacyPruneService.process(new FeatureLegacyPruneService.Request(ROOT,Path.of("/tmp/other.jar"),null,true,"test"),
                List.of(),operations(true,true,Set.of()));
        assertEquals(FeatureLegacyPruneService.Status.FAILED,result.status());
    }
    private static FeatureLegacyPruneService.Operations<String,String> operations(boolean readable,boolean matches,Set<String> claims) {
        return new FeatureLegacyPruneService.Operations<>(jar->"source",r->readable,(root,r,target)->matches,r->claims,
                new FeatureLegacyPruneExecutor.Operations<>((root,jar,reason)->"backup",jar->{},(root,jar)->{}));
    }
}
