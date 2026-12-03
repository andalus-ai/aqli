package tech.kayys.aqli.cli.commands.route;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GgufCliEngineOptionResolverTest {

    @Test
    void explicitBooleanFlagsKeepTheirExistingPrecedence() {
        assertEquals("benchmark", GgufCliEngineOptionResolver.resolve(true, true, true, "custom"));
        assertEquals("java", GgufCliEngineOptionResolver.resolve(false, true, true, "custom"));
        assertEquals("llamacpp", GgufCliEngineOptionResolver.resolve(false, false, true, "custom"));
    }

    @Test
    void fallsBackToTrimmedEngineOption() {
        assertEquals("auto", GgufCliEngineOptionResolver.resolve(false, false, false, "  auto  "));
        assertEquals("", GgufCliEngineOptionResolver.resolve(false, false, false, "   "));
    }

    @Test
    void preservesNullWhenNoEngineOptionWasProvided() {
        assertNull(GgufCliEngineOptionResolver.resolve(false, false, false, null));
    }

    @Test
    void detectsExplicitEngineFlagsAndNonBlankEngineValues() {
        assertTrue(GgufCliEngineOptionResolver.isExplicit(true, false, false, null));
        assertTrue(GgufCliEngineOptionResolver.isExplicit(false, true, false, null));
        assertTrue(GgufCliEngineOptionResolver.isExplicit(false, false, true, null));
        assertTrue(GgufCliEngineOptionResolver.isExplicit(false, false, false, " custom "));
        assertFalse(GgufCliEngineOptionResolver.isExplicit(false, false, false, null));
        assertFalse(GgufCliEngineOptionResolver.isExplicit(false, false, false, "  "));
    }

}
