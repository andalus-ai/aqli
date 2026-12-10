package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class SafetensorGgufConversionCoordinatorTest {

    @Test
    void explicitQuantizationTakesPrecedenceOverOutputType() {
        assertEquals("q4_k_m",
                SafetensorGgufConversionCoordinator.requestedOutputType("q4_k_m", "f16"));
    }

    @Test
    void outputTypeIsUsedWhenQuantizationIsMissingOrBlank() {
        assertEquals("f16",
                SafetensorGgufConversionCoordinator.requestedOutputType(null, "f16"));
        assertEquals("f16",
                SafetensorGgufConversionCoordinator.requestedOutputType("  ", "f16"));
    }

    @Test
    void missingOutputOptionsRemainUnspecifiedForConverterDefault() {
        assertNull(SafetensorGgufConversionCoordinator.requestedOutputType(null, null));
    }
}
