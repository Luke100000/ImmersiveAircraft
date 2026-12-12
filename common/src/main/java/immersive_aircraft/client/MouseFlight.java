package immersive_aircraft.client;

import immersive_aircraft.config.Config;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Client side mouse flight input and camera state.
 *
 * <p>The camera model is taken from MouseFlightUnity's {@code MouseFlightController}:
 * <b>the camera and the aircraft both chase the same reticle, independently</b>.
 *
 * <ul>
 *   <li>The mouse only rotates a world-space <b>reticle</b>.</li>
 *   <li>The airframe chases it ({@code AircraftEntity#updateReticleController}).</li>
 *   <li>The camera orientation chases it too, through its own exponential damping.</li>
 *   <li>The camera <b>position</b> starts at the vehicle and steps back along the camera
 *       forward axis, then up along the camera up axis.</li>
 * </ul>
 *
 * <p>Because the camera is positioned from the vehicle along the line of sight, the vehicle
 * always sits on that line, i.e. always in the centre of the screen. The angle between the
 * nose and the reticle then shows up one-to-one as the CCIP offset on screen.
 *
 * <p>Camera state is kept here ({@code camYaw/camPitch} plus a previous-tick snapshot) and
 * handed to {@code CameraMixin} interpolated by partialTick. That decouples the camera from
 * the player entity entirely, so {@code positionRider} rewriting the player rotation every
 * tick can no longer make the view jitter.
 *
 * <p>This class is only touched on the client (every call site is guarded by
 * {@code isLocalPlayer()} or a client mixin), so it deliberately holds no static
 * {@code Minecraft} instance and is safe to load on a dedicated server.
 */
public final class MouseFlight {
    private MouseFlight() {
    }

    /** Minecraft tick length, used to convert the per-second damping lambda into a per-tick factor. */
    private static final double TICK_SECONDS = 0.05;

    // -- Reticle: a world-space direction, absolute, never recentres by itself ----
    private static float reticleYaw;
    private static float reticlePitch;
    private static float prevReticleYaw;
    private static float prevReticlePitch;
    private static boolean reticleValid;

    // -- Camera: independent of the player entity, damped per tick, interpolated per frame --
    private static float camYaw;
    private static float camPitch;
    private static float prevCamYaw;
    private static float prevCamPitch;
    private static boolean camValid;

    private static double lastMouseX;
    private static double lastMouseY;
    private static boolean initialized;

    /** Whether the free-look key is held this tick. */
    private static boolean freeLook;


    public static boolean enabled() {
        return Config.getInstance().mouseFlightControl;
    }

    public static boolean isFreeLook() {
        return freeLook;
    }

    /**
     * First person locks the camera to the nose.
     *
     * <p>Camera position and the seat offset stay with the original camera; only the
     * orientation is replaced with the vehicle's interpolated angles.
     */
    public static boolean lockToNose() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.options.getCameraType().isFirstPerson();
    }

    public static float reticleYaw() {
        return reticleYaw;
    }

    public static float reticlePitch() {
        return reticlePitch;
    }

    /** Reticle yaw interpolated between ticks; rendering only, the control law uses the tick value. */
    public static float reticleYaw(float partialTick) {
        return prevReticleYaw + Mth.wrapDegrees(reticleYaw - prevReticleYaw) * partialTick;
    }

    /** Reticle pitch interpolated between ticks, taking the short arc across +/-180. */
    public static float reticlePitch(float partialTick) {
        return prevReticlePitch + Mth.wrapDegrees(reticlePitch - prevReticlePitch) * partialTick;
    }

    /** Camera yaw interpolated between ticks. */
    public static float cameraYaw(float partialTick) {
        return prevCamYaw + Mth.wrapDegrees(camYaw - prevCamYaw) * partialTick;
    }

    /** Camera pitch interpolated between ticks, taking the short arc across +/-180. */
    public static float cameraPitch(float partialTick) {
        return prevCamPitch + Mth.wrapDegrees(camPitch - prevCamPitch) * partialTick;
    }

    /**
     * Converts the exponential damping {@code Slerp(a, b, 1 - exp(-lambda * dt))} into a
     * per-tick linear factor.
     *
     * <p>The recurrence is {@code e <- e * (1 - k)}, so <b>k is always below 1</b> and the
     * result cannot overshoot. That is the whole point of using it instead of a fixed ratio,
     * which starts oscillating with a sign flip every tick as soon as it exceeds 1.
     */
    private static float smoothFactor() {
        float lambda = Config.getInstance().mouseFlightCameraSmoothing;
        return (float) (1.0 - Math.exp(-lambda * TICK_SECONDS));
    }

    /**
     * Called once per client tick (driven by {@code ClientMain#tick}).
     */
    public static void tick() {
        freeLook = KeyBindings.freeLook.isDown();

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;

        boolean inMode = player != null && enabled()
                && player.getVehicle() instanceof VehicleEntity vehicle
                && vehicle.getControllingPassenger() == player
                && !vehicle.onGround() && vehicle.supportsMouseControl()
                && mc.mouseHandler != null && mc.mouseHandler.isMouseGrabbed();

        if (!inMode) {
            // Just left mouse flight: hand the player rotation back to the original camera so
            // landing or toggling the mode does not snap the view.
            if (camValid) {
                if (player != null && player.getVehicle() instanceof VehicleEntity vehicle) {
                    player.setYRot(vehicle.getYRot());
                    player.setXRot(0.0f);
                    player.setYHeadRot(vehicle.getYRot());
                }
                camValid = false;
            }
            reticleValid = false;
            initialized = false;
            return;
        }

        VehicleEntity vehicle = (VehicleEntity) player.getVehicle();

        if (freeLook) {
            // Free look: freeze the reticle, let the camera follow the player's current
            // orientation, so releasing the key does not jump.
            prevCamYaw = camYaw;
            prevCamPitch = camPitch;
            camYaw = player.getYRot();
            camPitch = player.getXRot();
            prevReticleYaw = reticleYaw;
            prevReticlePitch = reticlePitch;
            camValid = true;
            initialized = false;
            return;
        }

        // First tick in the mode: align both reticle and camera with the current nose so the
        // view does not jump.
        if (!reticleValid) {
            reticleYaw = vehicle.getYRot();
            reticlePitch = vehicle.getXRot();
            prevReticleYaw = reticleYaw;
            prevReticlePitch = reticlePitch;
            reticleValid = true;
            initialized = false;
        }
        if (!camValid) {
            camYaw = reticleYaw;
            camPitch = reticlePitch;
            prevCamYaw = camYaw;
            prevCamPitch = camPitch;
            camValid = true;
        }

        // Snapshot the reticle before sampling, so the HUD can interpolate it between ticks
        // (otherwise it moves at 20 Hz).
        prevReticleYaw = reticleYaw;
        prevReticlePitch = reticlePitch;

        double x = mc.mouseHandler.xpos();
        double y = mc.mouseHandler.ypos();
        if (!initialized) {
            lastMouseX = x;
            lastMouseY = y;
            initialized = true;
        } else {
            float dx = (float) Mth.clamp(x - lastMouseX, -256.0, 256.0);
            float dy = (float) Mth.clamp(y - lastMouseY, -256.0, 256.0);
            lastMouseX = x;
            lastMouseY = y;

            float sens = 0.12f * Config.getInstance().mouseFlightSensitivity;
            float dyEffective = Config.getInstance().mouseFlightInvertPitch ? -dy : dy;

            // The third-person camera carries no roll, so the world axes and the screen axes
            // coincide and accumulating yaw/pitch directly is correct.
            // Pitch is not clamped: going past vertical is allowed so complete loops are
            // possible.
            reticleYaw = Mth.wrapDegrees(reticleYaw + dx * sens);
            reticlePitch = Mth.wrapDegrees(reticlePitch + dyEffective * sens);
        }

        // The camera target is the reticle itself -- no nose component blended in. Blending
        // would scale the CCIP screen offset down to a fraction of the true angle, which
        // distorts the feedback.
        float k = smoothFactor();
        prevCamYaw = camYaw;
        prevCamPitch = camPitch;
        camYaw = camYaw + Mth.wrapDegrees(reticleYaw - camYaw) * k;
        camPitch = camPitch + Mth.wrapDegrees(reticlePitch - camPitch) * k;
    }

    /**
     * Whether the camera has been taken over by mouse flight.
     *
     * <p>Free look hands it back to the original camera. It also requires
     * {@link VehicleEntity#isMouseControlLive()}: if an add-on aircraft overrides
     * {@code updateController()} without calling {@code super}, the reticle control law never
     * runs, and letting the camera chase the reticle anyway would leave the aircraft behind.
     */
    public static boolean cameraOverridden(VehicleEntity vehicle) {
        if (!enabled() || freeLook) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return false;
        Player player = mc.player;
        return player != null && vehicle.getControllingPassenger() == player
                && !vehicle.onGround() && vehicle.supportsMouseControl()
                && vehicle.isMouseControlLive();
    }

    /** Whether the original mouse look should be cancelled (not while free looking). */
    public static boolean shouldCancelTurn() {
        if (!enabled() || freeLook) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return false;
        Player player = mc.player;
        if (player == null) return false;
        if (!(player.getVehicle() instanceof VehicleEntity vehicle)) return false;
        return vehicle.getControllingPassenger() == player
                && !vehicle.onGround() && vehicle.supportsMouseControl()
                && vehicle.isMouseControlLive();
    }
}
