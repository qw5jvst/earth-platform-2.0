package io.earthplatform.minecraft.cubic.client;

import io.earthplatform.geography.GeoPoint;
import io.earthplatform.geography.globe.GlobeProjection;
import io.earthplatform.minecraft.cubic.compat.PMWeatherCompat;
import io.earthplatform.minecraft.cubic.earth.EarthGenerator;
import io.earthplatform.minecraft.cubic.play.client.EarthSolarClient;
import io.earthplatform.minecraft.cubic.season.SeasonClock;
import java.util.function.ToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL20C;

/** The uniforms of {@link FarSnowShader}: where the camera is on the globe and what day it is. */
final class FarSnow {
    /** Blocks between the two points the change of latitude is measured over. */
    private static final double STEP = 1024.0;

    private FarSnow() {}

    /**
     * Sets the bound program's snow uniforms; a program without them is left alone. Latitude is
     * taken as linear round the camera: exact enough for a mask over a few hundred kilometres.
     */
    static void upload(ToIntFunction<String> location, Vec3 camera) {
        if (!FarSnowShader.ENABLED) return;
        int on = location.applyAsInt("earth_SnowOn");
        if (on < 0) return;
        ClientLevel level = Minecraft.getInstance().level;
        ClientCubeWorld world = ClientCubeWorld.current();
        GlobeProjection grid = world == null ? null : world.far().projection();
        GeoPoint here = grid == null ? null : grid.tryGeographic(camera.x, camera.z);
        if (level == null || here == null) {
            GL20C.glUniform1f(on, 0.0F);
            return;
        }
        GeoPoint east = grid.tryGeographic(camera.x + STEP, camera.z);
        GeoPoint south = grid.tryGeographic(camera.x, camera.z + STEP);
        double perX = east == null ? 0.0 : (east.latitude() - here.latitude()) / STEP;
        double perZ = south == null ? 0.0 : (south.latitude() - here.latitude()) / STEP;
        double year = SeasonClock.calendarFraction(level.getDayTime() / 24000.0,
                EarthSolarClient.yearDays(), PMWeatherCompat.activeMonthLength());
        GL20C.glUniform1f(on, 1.0F);
        GL20C.glUniform3f(location.applyAsInt("earth_SnowLatitude"), (float) here.latitude(), (float) perX, (float) perZ);
        GL20C.glUniform2f(location.applyAsInt("earth_SnowHeightYear"), (float) (camera.y - EarthGenerator.SEA), (float) year);
    }
}
