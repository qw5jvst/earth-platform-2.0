package io.earthplatform.minecraft.cubic.client;

import io.earthplatform.geography.globe.ClimateSource;
import io.earthplatform.minecraft.cubic.season.ClimateModel;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Prototype of seasonal snow on far terrain under Photon: Photon's Voxy fragment code gets a
 * {@code voxy_emitFragment} of ours in front, which whitens the colour where the climate at the
 * pixel's latitude and height is below freezing and then calls Photon's. No mesh or look changes.
 *
 * <p>Text only, no game or OpenGL access. The GLSL temperature is {@link ClimateModel#celsius}
 * without CHELSA data.
 */
final class FarSnowShader {
    /** Off unless {@code -Dearthplatform.season.farSnow=true}. */
    static final boolean ENABLED = "true".equals(System.getProperty("earthplatform.season.farSnow"));

    private static final Pattern EMIT = Pattern.compile("\\bvoid\\s+voxy_emitFragment\\s*\\(");

    private static final Pattern MATERIAL = Pattern.compile("parameters\\.customId\\s*-\\s*10000u");

    private FarSnowShader() {}

    /** Whether {@code patch} is Photon's opaque Voxy code, the only one this prototype knows. */
    static boolean isPhoton(String patch) {
        return patch.contains("gbuffer_data_0") && patch.contains("material_mask")
                && MATERIAL.matcher(patch).find();
    }

    /** {@code patch} with the snow mask in front of Photon's code; any other pack's is returned as it is. */
    static String apply(String patch) {
        if (!isPhoton(patch)) return patch;
        Matcher emit = EMIT.matcher(patch);
        if (!emit.find()) return patch;
        String renamed = patch.substring(0, emit.start()) + "void earth_packEmit(" + patch.substring(emit.end());
        return renamed + "\n" + temperature() + MASK;
    }

    /** The GLSL copy of the climate formula, its numbers taken from the Java one where that names them. */
    static String temperature() {
        return String.format(Locale.ROOT, """
                float earth_celsius(float latitude, float metres, float year) {
                    float absLat = min(abs(latitude), 90.0);
                    float mean = 27.0 - 0.0074 * absLat * absLat - %.6f * max(metres, 0.0);
                    float amplitude = clamp(2.0 + 0.25 * max(0.0, absLat - 10.0), 2.0, 14.0);
                    float hemisphere = clamp(latitude / %.4f, -1.0, 1.0);
                    return mean + amplitude * hemisphere * sin(6.28318530718 * (year - %.8f));
                }
                """, ClimateSource.LAPSE_RATE, ClimateModel.EQUATOR_BLEND, ClimateModel.SUMMER / 12.0);
    }

    // Faces: 0 down, 1 up, 2 to 5 sides. customId 10001 is water in Photon's block.properties.
    private static final String MASK = """
            #ifndef EARTH_POSITION_IN
            #define EARTH_POSITION_IN
            in vec3 earth_position;
            #endif
            in float earth_worldY;
            // Latitude at the camera, and its change per block east (x) and south (z).
            uniform vec3 earth_SnowLatitude;
            // Metres above sea level of the camera, and the calendar fraction.
            uniform vec2 earth_SnowHeightYear;
            uniform float earth_SnowOn;

            float earth_snowAmount(VoxyFragmentParameters parameters) {
                if (earth_SnowOn < 0.5 || parameters.face == 0u || parameters.customId == 10001u) return 0.0;
                float latitude = earth_SnowLatitude.x + dot(earth_SnowLatitude.yz, earth_position.xz);
                float celsius = earth_celsius(latitude, earth_SnowHeightYear.x + earth_worldY, earth_SnowHeightYear.y);
                float cold = 1.0 - smoothstep(-2.0, 2.0, celsius);
                if (cold <= 0.0) return 0.0;
                // Steep ground stays bare. A side face near enough to be seen as a block's side does too.
                vec3 slope = earth_slope();
                float lies = parameters.face == 1u ? 1.0 : 0.0;
                if (slope != vec3(0.0)) {
                    float flatness = smoothstep(0.55, 0.8, slope.y);
                    lies = flatness * (parameters.face == 1u ? 1.0 : 1.0 - earth_faceShare());
                }
                // No snow where the sky doesn't reach.
                return cold * lies * smoothstep(0.5, 0.9, parameters.lightMap.y);
            }

            void voxy_emitFragment(VoxyFragmentParameters parameters) {
                float snow = earth_snowAmount(parameters);
                if (snow > 0.0) {
                    vec3 colour = parameters.sampledColour.rgb * parameters.tinting.rgb;
                    parameters.sampledColour.rgb = mix(colour, vec3(0.93, 0.95, 0.98), snow);
                    parameters.tinting.rgb = vec3(1.0);
                    // Snow is not lit as the grass or leaves under it.
                    if (snow > 0.5) parameters.customId = 0u;
                }
                earth_packEmit(parameters);
            }
            """;
}
