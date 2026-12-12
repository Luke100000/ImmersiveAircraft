package immersive_aircraft.entity;

import com.mojang.math.Axis;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.network.c2s.RollMessage;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.misc.Trail;
import immersive_aircraft.entity.misc.TrailDescriptor;
import immersive_aircraft.item.upgrade.VehicleStat;
import immersive_aircraft.util.Utils;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Abstract aircraft, which performs basic physics
 */
public abstract class AircraftEntity extends EngineVehicle {
    protected double lastY;
    public float inWaterLevel;

    /** Last bank angle reported to the server, to avoid resending an unchanged value. */
    private float lastSentRoll = Float.NaN;

    public AircraftEntity(EntityType<? extends AircraftEntity> entityType, Level world, boolean canExplodeOnCrash) {
        super(entityType, world, canExplodeOnCrash);
    }

    private List<Trail> trails = Collections.emptyList();

    public List<Trail> getTrails() {
        if (getVehicleData().getTrails().size() != trails.size()) {
            trails = new ArrayList<>(getVehicleData().getTrails().size());
            for (TrailDescriptor trail : getVehicleData().getTrails()) {
                trails.add(new Trail(trail.length(), trail.gray()));
            }
        }
        return trails;
    }

    protected float getBaseTrailWidth(Matrix4f transform, int index, TrailDescriptor trail) {
        return 1.0f;
    }

    private void recordTrail(Matrix4f transform, int index, TrailDescriptor trail) {
        Matrix4f t = new Matrix4f(transform);
        t.translate(trail.x(), trail.y(), trail.z());
        if (trail.rotate() != 0.0) {
            t.rotate(Axis.ZP.rotationDegrees(engineRotation.getSmooth() * trail.rotate()));
        }

        Vector4f p0 = mulXVec(t, -trail.size());
        Vector4f p1 = mulXVec(t, trail.size());

        float trailStrength = Math.max(0.0f, Math.min(1.0f, getBaseTrailWidth(t, index, trail)));
        getTrails().get(index).add(p0, p1, trailStrength);
    }

    private Vector4f mulXVec(Matrix4fc mat, float x) {
        return new Vector4f(
                Math.fma(mat.m00(), x, mat.m30()),
                Math.fma(mat.m01(), x, mat.m31()),
                Math.fma(mat.m02(), x, mat.m32()),
                Math.fma(mat.m03(), x, mat.m33())
        );
    }

    @Override
    public void tick() {
        // rolling interpolation (getRoll() so remote vehicles interpolate the synced value)
        prevRoll = getRoll();
        if (onGround()) {
            setZRot(roll * 0.9f);
        } else if (!mouseFlightActive()) {
            // In mouse flight the controller owns the bank angle; skip this to avoid
            // overwriting it with the keyboard-derived value.
            setZRot(-pressingInterpolatedX.getSmooth() * getProperties().get(VehicleStat.ROLL_FACTOR) * (1.0f - inWaterLevel));
        }

        // Report the bank angle to the server: only this side can derive it, and everything the
        // server computes through getVehicleTransform() (rider position, muzzle position) plus
        // what other players see depends on it. Sent on change only, so a steady turn is silent.
        if (level().isClientSide && isControlledByLocalInstance()) {
            float bank = getRoll();
            if (Float.isNaN(lastSentRoll) || Math.abs(bank - lastSentRoll) > 0.5f) {
                lastSentRoll = bank;
                NetworkHandler.sendToServer(new RollMessage(getId(), bank));
            }
        }

        // Fixes broken states
        if (Double.isNaN(getDeltaMovement().x) || Double.isNaN(getDeltaMovement().y) || Double.isNaN(getDeltaMovement().z)) {
            setDeltaMovement(0, 0, 0);
        }

        // Trails
        List<TrailDescriptor> trailDescriptors = getVehicleData().getTrails();
        if (!trailDescriptors.isEmpty()) {
            Matrix4f vehicleTransform = getVehicleTransform();
            for (int i = 0; i < trailDescriptors.size(); i++) {
                TrailDescriptor trail = trailDescriptors.get(i);
                recordTrail(vehicleTransform, i, trail);
            }
        }

        // Water
        if (wasTouchingWater) {
            inWaterLevel = Math.min(1.0f, inWaterLevel + 0.05f);
        } else {
            inWaterLevel = Math.max(0.0f, inWaterLevel - 0.05f);
        }

        super.tick();
    }

    protected void convertPower(Vec3 direction) {
        Vec3 velocity = getDeltaMovement();
        double drag = Math.abs(direction.dot(velocity.normalize()));
        setDeltaMovement(velocity.normalize()
                .lerp(direction, getLiftFactor(direction))
                .scale(velocity.length() * (drag * getProperties().get(VehicleStat.FRICTION) + (1.0 - getProperties().get(VehicleStat.FRICTION)))));
    }

    protected float getLiftFactor(Vec3 direction) {
        return getProperties().get(VehicleStat.LIFT);
    }

    protected double getGlideAcceleration(Vec3 direction, double heightDifference) {
        return heightDifference * getProperties().get(VehicleStat.GLIDE_FACTOR) * (1.0 - Math.abs(direction.y));
    }

    @Override
    protected float getGroundDecay() {
        float gravity = Math.clamp((float) getGravity() / 0.04f, 0.0f, 1.0f);
        float upgrade = Math.min(1.0f, getProperties().get(VehicleStat.ACCELERATION) * 0.5f);
        return (super.getGroundDecay() * gravity + (1.0f - gravity)) * (1.0f - upgrade) + upgrade;
    }

    @Override
    protected void updateController() {
        if (mouseFlightActive()) {
            updateReticleController();
            return;
        }
        updateKeyboardController();
    }

    /** Original keyboard control law, unchanged from upstream. */
    protected void updateKeyboardController() {
        // left-right
        setYRot(getYRot() - getProperties().get(VehicleStat.YAW_SPEED) * pressingInterpolatedX.getSmooth());

        // forwards-backwards
        if (!onGround()) {
            setXRot(getXRot() + getProperties().get(VehicleStat.PITCH_SPEED) * pressingInterpolatedZ.getSmooth());
        }
        setXRot(getXRot() * (1.0f - getProperties().getAdditive(VehicleStat.STABILIZER)));
    }

    // ---------------------------------------------------------------
    //  Mouse flight
    // ---------------------------------------------------------------

    // Reticle-chasing tuning constants. Values follow MouseFlightUnity (turnTorque 90:25:45)
    // and the War Thunder feel: pitch is the primary axis, yaw is only for trimming.
    private static final float RETICLE_YAW_FULL_ANGLE = 25.0f;    // yaw error that means full deflection
    private static final float RETICLE_PITCH_FULL_ANGLE = 15.0f;  // pitch error that means full deflection
    private static final float RETICLE_MAX_YAW_RATE = 2.6f;       // deg per tick
    private static final float RETICLE_MAX_PITCH_RATE = 3.0f;     // deg per tick
    private static final float RETICLE_AGGRESSIVE_ANGLE = 12.0f;  // off-axis angle where banking starts

    /**
     * Whether mouse flight is currently in charge: local pilot, airborne, and the aircraft
     * opts in via {@link #supportsMouseControl()}.
     */
    protected boolean mouseFlightActive() {
        if (!supportsMouseControl() || onGround()) return false;
        Entity pilot = getControllingPassenger();
        return pilot instanceof Player player && player.isLocalPlayer() && MouseFlight.enabled();
    }

    /**
     * Reticle chasing (War Thunder style).
     *
     * <p>The mouse only moves a world-space reticle; the nose turns proportionally to the
     * <b>angular error</b> towards it, so small corrections are gentle and large ones saturate.
     * The turn rate is a proportional command rather than a direct assignment, which is why
     * moving the mouse no longer snaps the airframe around.
     *
     * <p>Keyboard A/D and W/S are <b>added</b> rather than mutually exclusive: the keyboard
     * runs through the slow {@code pressingInterpolated} channel and is good for fine trimming.
     * Its authority is deliberately larger than the mouse's, so the keyboard can override the
     * mouse trim the way War Thunder does.
     *
     * <p>The bank angle is coordinated with the <b>total</b> yaw rate, so keyboard rudder
     * also rolls the aircraft into the turn.
     */
    protected void updateReticleController() {
        // Record that the controller actually ran this tick, so MouseFlight.cameraOverridden
        // can bail out if an add-on aircraft overrides updateController() without calling super.
        lastMouseControlTick = tickCount;

        float yawSpeed = getProperties().get(VehicleStat.YAW_SPEED);
        float pitchSpeed = getProperties().get(VehicleStat.PITCH_SPEED);
        float rollLimit = Math.max(1.0f, getProperties().get(VehicleStat.ROLL_FACTOR));

        float errYaw = Mth.wrapDegrees(MouseFlight.reticleYaw() - getYRot());
        // Pitch uses the short arc too: past vertical the two values sit on opposite sides of
        // +/-180, and a plain subtraction would report a bogus 300 degree error.
        float errPitch = Mth.wrapDegrees(MouseFlight.reticlePitch() - getXRot());
        float angleOff = (float) Math.sqrt(errYaw * errYaw + errPitch * errPitch);

        // Mouse: proportional control with saturation
        float yawCmd = Mth.clamp(errYaw / RETICLE_YAW_FULL_ANGLE, -1.0f, 1.0f);
        float pitchCmd = Mth.clamp(errPitch / RETICLE_PITCH_FULL_ANGLE, -1.0f, 1.0f);
        float mouseYawRate = yawCmd * yawSpeed * 0.50f;
        float mousePitchRate = pitchCmd * pitchSpeed * 0.60f;

        // Keyboard: same sign convention as the keyboard control law
        // (A -> X=+1 -> turn left; W -> Z=+1 -> nose down)
        float keyYaw = -pressingInterpolatedX.getSmooth();
        float keyPitch = pressingInterpolatedZ.getSmooth();

        // Keyboard authority is larger than the mouse's (in War Thunder the keyboard rudder can
        // override the mouse trim, while the mouse auto-trim only cancels part of it).
        float yawRate = Mth.clamp(
                mouseYawRate + keyYaw * yawSpeed,
                -RETICLE_MAX_YAW_RATE * 2.0f, RETICLE_MAX_YAW_RATE * 2.0f);
        float pitchRate = Mth.clamp(
                mousePitchRate + keyPitch * pitchSpeed,
                -RETICLE_MAX_PITCH_RATE * 2.0f, RETICLE_MAX_PITCH_RATE * 2.0f);

        setYRot(getYRot() + yawRate);
        // No pitch clamp: complete loops are allowed. VehicleEntity#setXRot wraps the result
        // back into +/-180 and fixes xRotO up accordingly, so accumulating here is safe.
        setXRot(getXRot() + pitchRate);

        // Bank: coordinate the turn with the total yaw rate, level out when centred
        float bankTarget = Mth.clamp(yawRate / RETICLE_MAX_YAW_RATE, -1.0f, 1.0f) * rollLimit;
        float blend = Mth.clamp(angleOff / RETICLE_AGGRESSIVE_ANGLE, 0.0f, 1.0f);
        blend = Math.max(blend, Math.abs(keyYaw));
        float rollTarget = Config.getInstance().mouseFlightAssist
                ? Mth.lerp(blend, 0.0f, bankTarget)
                : bankTarget;
        setZRot(Mth.lerp(0.12f, roll, rollTarget));
    }

    @Override
    protected void updateVelocity() {
        // get the direction
        Vector3f direction = getForwardDirection();

        // glide
        float diff = (float) (lastY - getY());
        if (lastY != 0.0 && getProperties().get(VehicleStat.GLIDE_FACTOR) > 0 && diff != 0.0) {
            setDeltaMovement(getDeltaMovement().add(toVec3d(direction).scale(getGlideAcceleration(toVec3d(direction), diff))));
        }
        lastY = (float) getY();

        // convert power
        convertPower(toVec3d(direction));

        // friction
        applyFriction();

        if (onGround()) {
            // Landing
            setXRot((getXRot() + getProperties().get(VehicleStat.GROUND_PITCH)) * 0.9f - getProperties().get(VehicleStat.GROUND_PITCH));
        } else if (!wasTouchingWater) {
            // Wind
            Vector3f effect = getWindEffect();
            setXRot(getXRot() + effect.x);
            setYRot(getYRot() + effect.z);

            float offsetStrength = 0.005f;
            setDeltaMovement(getDeltaMovement().add(effect.x * offsetStrength, 0.0f, effect.z * offsetStrength));
        }
    }

    public void chill() {
        lastY = 0.0f;
    }

    public float getWindStrength() {
        float sensitivity = getProperties().get(VehicleStat.WIND);
        float thundering = level().getRainLevel(0.0f);
        float raining = level().getThunderLevel(0.0f);
        float weather = (float) ((Config.getInstance().windClearWeather + getDeltaMovement().length()) + thundering * Config.getInstance().windThunderWeather + raining * Config.getInstance().windRainWeather);
        return weather * sensitivity;
    }

    public Vector3f getWindEffect() {
        float wind = getWindStrength();
        float nx = (float) (Utils.cosNoise(tickCount / 20.0 / getProperties().get(VehicleStat.MASS)) * wind);
        float nz = (float) (Utils.cosNoise(tickCount / 21.0 / getProperties().get(VehicleStat.MASS)) * wind);
        return new Vector3f(nx, 0.0f, nz);
    }
}

