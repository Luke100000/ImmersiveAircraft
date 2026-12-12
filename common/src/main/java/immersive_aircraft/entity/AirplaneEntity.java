package immersive_aircraft.entity;

import immersive_aircraft.client.AircraftInput;
import immersive_aircraft.client.KeyBindings;
import immersive_aircraft.config.Config;
import immersive_aircraft.item.upgrade.VehicleStat;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Implements airplane like physics properties and accelerated towards
 */
public abstract class AirplaneEntity extends AircraftEntity {
    private static final float ENGINE_THRUST_SCALE = 1.25f;
    private static final float ENGINE_SPEED_TO_MAX_SPEED = 500.0f;

    /**
     * Maximum throttle change per tick on the keyboard path. Upstream uses 0.1
     * (0 to 100% in 0.5 s); halved twice to 0.025 so the throttle can be trimmed precisely
     * (0 to 100% in about 2 s). The afterburner range 100% to 110% uses the same step.
     */
    protected static final float ENGINE_STEP = 0.025f;

    /** Hard throttle ceiling: 110% is afterburner (WEP). */
    protected static final float ENGINE_MAX = 1.1f;

    /** Seconds per tick. */
    private static final float TICK_SECONDS = 0.05f;

    private float previousThrottle;

    /**
     * Remaining afterburner time in seconds (client side only).
     * Negative means "not initialised yet". Consumed while THR &gt; 100%, never refunded.
     */
    private float wepRemainingSeconds = -1.0f;

    /** Remaining afterburner cooldown in seconds (client side only). While positive the throttle is capped at 100%. */
    private float wepCooldownSeconds;

    public AirplaneEntity(EntityType<? extends AircraftEntity> entityType, Level world, boolean canExplodeOnCrash) {
        super(entityType, world, canExplodeOnCrash);
    }

    @Override
    protected boolean useAirplaneControls() {
        return true;
    }

    @Override
    public boolean supportsMouseControl() {
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        // Dismounting or the aircraft being destroyed clears both timers immediately, so
        // swapping aircraft cannot be used to refresh the afterburner.
        if (level().isClientSide && (!isVehicle() || isRemoved())) {
            wepRemainingSeconds = -1.0f;
            wepCooldownSeconds = 0.0f;
        }
    }

    /**
     * Afterburner timer.
     *
     * <p>Three rules, all independent of the exact throttle value (101% and 110% drain at
     * exactly the same rate):
     * <ol>
     *   <li>While THR &gt; 100%, the remaining time decreases in real time. Dropping below 100%
     *       does not refund it, so usage accumulates.</li>
     *   <li>When the remaining time hits zero, the throttle is forced back to 100% and the
     *       cooldown starts.</li>
     *   <li>During the cooldown the throttle ceiling is 100%; when it ends the remaining time
     *       is restored to the configured duration.</li>
     * </ol>
     */
    private void updateWepState() {
        if (wepRemainingSeconds < 0.0f) {
            wepRemainingSeconds = Config.getInstance().wepDurationSeconds;
        }

        if (wepCooldownSeconds > 0.0f) {
            wepCooldownSeconds = Math.max(0.0f, wepCooldownSeconds - TICK_SECONDS);
            if (wepCooldownSeconds <= 0.0f) {
                wepRemainingSeconds = Config.getInstance().wepDurationSeconds;
            }
            if (getEngineTarget() > 1.0f) {
                setEngineTarget(1.0f);
            }
            return;
        }

        if (getEngineTarget() > 1.0f) {
            wepRemainingSeconds -= TICK_SECONDS;
            if (wepRemainingSeconds <= 0.0f) {
                wepRemainingSeconds = 0.0f;
                setEngineTarget(1.0f);
                wepCooldownSeconds = Config.getInstance().wepCooldownSeconds;
            }
        }
    }

    @Override
    protected double getGlideAcceleration(Vec3 direction, double heightDifference) {
        // The descent-speed bonus must not grow beyond the acceleration supplied by gravity.
        double limit = Math.max(0.0, getGravity()) * Math.abs(direction.y);
        return Mth.clamp(super.getGlideAcceleration(direction, heightDifference), -limit, limit);
    }

    @Override
    protected double getDefaultGravity() {
        Vec3 direction = toVec3d(getForwardDirection());
        double lift = getLiftEfficiency(direction, 1.0 - Math.abs(direction.y));
        return (1.0 - lift) * super.getDefaultGravity();
    }

    @Override
    protected float getLiftFactor(Vec3 direction) {
        return (float) (super.getLiftFactor(direction) * getLiftEfficiency(direction, 1.0));
    }

    private double getLiftEfficiency(Vec3 direction, double speedFactor) {
        Vec3 velocity = getDeltaMovement();
        double forwardSpeed = Math.max(0.0, direction.dot(velocity));
        double alignment = Math.clamp(direction.dot(velocity.normalize()), 0.0, 1.0);
        return Math.min(1.0, forwardSpeed * getProperties().get(VehicleStat.LIFT) * 10.0 * speedFactor) * alignment;
    }

    protected float getBrakeFactor() {
        return getProperties().get(VehicleStat.BRAKE_FACTOR);
    }

    @Override
    protected void updateController() {
        if (!isVehicle()) {
            return;
        }

        super.updateController();

        // engine control
        // Afterburner: the ceiling is raised to 110% while it is available. Pushing the lever
        // up reaches 110% at the normal rate (there is no spool up phase); only how long it can
        // be held is limited, see updateWepState(). A negative remaining time means "not
        // initialised yet" (first tick), which must still allow afterburner.
        boolean wepReady = wepCooldownSeconds <= 0.0f && wepRemainingSeconds != 0.0f;
        float maxTarget = wepReady ? ENGINE_MAX : 1.0f;

        float throttle = level().isClientSide ? AircraftInput.throttle() : -1;
        float brake = Math.max(0, -movementY);
        // An idle controller must not reset a throttle set with the keyboard.
        if (throttle > 0 || throttle == 0 && previousThrottle > 0) {
            brake = AircraftInput.strength(KeyBindings.throttleDown);
            setEngineTarget(Math.max(0, throttle - brake));
        } else if (movementY != 0) {
            previousThrottle = 0;
            setEngineTarget(Math.clamp(getEngineTarget() + ENGINE_STEP * movementY, 0.0f, maxTarget));
        }
        if (throttle >= 0) {
            previousThrottle = throttle;
        }
        if (brake > 0) {
            setDeltaMovement(getDeltaMovement().scale(Mth.lerp(brake, 1.0f, getBrakeFactor())));
        }

        updateWepState();

        // get the direction
        Vector3f direction = getForwardDirection();

        // speed
        float engineSpeed = getProperties().get(VehicleStat.ENGINE_SPEED);
        float thrust = (float) (Math.pow(getEnginePower(), 2.0) * engineSpeed * ENGINE_THRUST_SCALE);
        // 1.21.1 tapers the thrust to zero as the forward speed approaches this cap, so raising
        // the throttle above 100% alone would do nothing once the aircraft is at its top speed.
        // Let the afterburner raise the cap by the same factor it raises the power.
        float maxSpeed = engineSpeed * ENGINE_SPEED_TO_MAX_SPEED * Math.max(1.0f, getEnginePower());
        if (maxSpeed > 0.0f) {
            double forwardSpeed = Math.max(0.0, getDeltaMovement().dot(toVec3d(direction))) * 20.0;
            thrust *= (float) Mth.clamp((1.0 - forwardSpeed / maxSpeed) / 0.25, 0.0, 1.0);
        }
        if (onGround()) {
            thrust *= 0.75f;
        }
        // Ground taxi assist. Upstream *replaces* the engine thrust with this term whenever the
        // throttle is below 100% and the aircraft is on the ground, scaled by (1 - enginePower).
        // That had two problems once the afterburner raised the ceiling: any throttle below
        // 100% produced essentially no forward thrust (so lowering the lever after touching WEP
        // left the aircraft unable to accelerate for take-off), and enginePower can now exceed
        // 1.0, which made (1 - enginePower) negative. Keep the engine thrust and let the assist
        // only ever add to it, clamped at zero.
        if (onGround()) {
            float pushAssist = getProperties().get(VehicleStat.PUSH_SPEED)
                    / (1.0f + (float) getDeltaMovement().length() * 5.0f)
                    * pressingInterpolatedZ.getSmooth()
                    * Math.max(0.0f, 1.0f - getEnginePower());
            thrust = Math.max(thrust, pushAssist);
        }

        // accelerate
        setDeltaMovement(getDeltaMovement().add(toVec3d(direction.mul(thrust))));
    }
}
