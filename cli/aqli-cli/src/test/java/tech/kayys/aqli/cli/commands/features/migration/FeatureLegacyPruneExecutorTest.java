package tech.kayys.aqli.cli.commands.features.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FeatureLegacyPruneExecutorTest {
    @Test void mutationOrderIsStable() throws Exception {
        List<String> calls=new ArrayList<>();
        var result=FeatureLegacyPruneExecutor.execute(new FeatureLegacyPruneExecutor.Request(Path.of("/legacy"),Path.of("/legacy/a.jar"),false,"reason"),
                new FeatureLegacyPruneExecutor.Operations<>((r,j,n)->{calls.add("backup");return "record";},j->calls.add("delete"),(r,j)->calls.add("lock")));
        assertEquals(List.of("backup","delete","lock"),calls);
        assertEquals("record",result.backup());
    }
    @Test void dryRunSkipsAllMutations() throws Exception {
        List<String> calls=new ArrayList<>();
        var result=FeatureLegacyPruneExecutor.execute(new FeatureLegacyPruneExecutor.Request(Path.of("/legacy"),Path.of("/legacy/a.jar"),true,"reason"),
                new FeatureLegacyPruneExecutor.Operations<>((r,j,n)->{calls.add("backup");return "record";},j->calls.add("delete"),(r,j)->calls.add("lock")));
        assertEquals(List.of(),calls);
        assertEquals(true,result.dryRun());
    }
}
