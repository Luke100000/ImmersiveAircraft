package immersive_aircraft;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;

/**
 * Reads Ad Astra's gravity multiplier through reflection, so this port does not need a compile-time
 * dependency on an Ad Astra build for Minecraft 26.2. Returns 1.0 when Ad Astra's API is unavailable.
 */
public final class AdAstraGravity {
    private static boolean resolved;
    private static Object api;
    private static Method getGravity;

    private AdAstraGravity() {
    }

    public static float get(Level level, BlockPos pos) {
        if (!resolved) {
            resolved = true;
            try {
                Class<?> apiClass = Class.forName("earth.terrarium.adastra.api.systems.GravityApi");
                api = apiClass.getField("API").get(null);
                getGravity = api.getClass().getMethod("getGravity", Level.class, BlockPos.class);
            } catch (ReflectiveOperationException | RuntimeException e) {
                getGravity = null;
            }
        }
        if (getGravity == null) {
            return 1.0f;
        }
        try {
            return ((Number) getGravity.invoke(api, level, pos)).floatValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 1.0f;
        }
    }
}
