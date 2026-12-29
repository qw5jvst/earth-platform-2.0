package io.earthplatform.minecraft.cubic.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FarSnowShaderTest {
    private static final String PHOTON = """
            layout(location = 0) out vec4 gbuffer_data_0;
            void voxy_emitFragment(VoxyFragmentParameters parameters) {
                uint material_mask = max(parameters.customId - 10000u, 0u);
                gbuffer_data_0 = vec4(float(material_mask));
            }
            """;

    @Test
    void photonGetsTheMaskInFrontOfItsOwnCode() {
        String code = FarSnowShader.apply(PHOTON);
        assertTrue(code.contains("void earth_packEmit(VoxyFragmentParameters parameters)"));
        assertTrue(code.contains("void voxy_emitFragment(VoxyFragmentParameters parameters)"));
        assertTrue(code.indexOf("void earth_packEmit(") < code.indexOf("void voxy_emitFragment("));
        assertTrue(code.contains("earth_celsius("));
    }

    @Test
    void otherPacksAreLeftAsTheyAre() {
        String other = "void voxy_emitFragment(VoxyFragmentParameters parameters) { }";
        assertEquals(other, FarSnowShader.apply(other));
    }
}
