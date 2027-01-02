package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class LocalModelIndexMetadataInferenceTest {

    @Test
    void returnsCurrentValuesWhenEntryOrFormatIsMissing() {
        assertEquals(new LocalModelIndexMetadataInference.Result("current", "current-format"),
                LocalModelIndexMetadataInference.resolve(null, "current", "current-format", false));

        LocalModelIndex.Entry entry = new LocalModelIndex.Entry();
        assertEquals(new LocalModelIndexMetadataInference.Result("current", "current-format"),
                LocalModelIndexMetadataInference.resolve(entry, "current", "current-format", false));

        entry.format = "  ";
        assertEquals(new LocalModelIndexMetadataInference.Result("current", "current-format"),
                LocalModelIndexMetadataInference.resolve(entry, "current", "current-format", false));
        assertNull(LocalModelIndexMetadataInference.formatFor(entry));
    }

    @Test
    void infersProviderAndCanonicalFormatFromIndexFormat() {
        LocalModelIndex.Entry entry = new LocalModelIndex.Entry();
        entry.format = "GGUF";

        assertEquals(new LocalModelIndexMetadataInference.Result("gguf", "gguf"),
                LocalModelIndexMetadataInference.resolve(entry, null, null, false));
    }

    @Test
    void preservesExplicitProviderAndFormatButInfersMissingFormat() {
        LocalModelIndex.Entry entry = new LocalModelIndex.Entry();
        entry.format = "GGUF";

        assertEquals(new LocalModelIndexMetadataInference.Result("chosen-provider", "GGUF"),
                LocalModelIndexMetadataInference.resolve(entry, "chosen-provider", "GGUF", true));
        assertEquals(new LocalModelIndexMetadataInference.Result("chosen-provider", "gguf"),
                LocalModelIndexMetadataInference.resolve(entry, "chosen-provider", null, true));
    }
}
