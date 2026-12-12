package immersive_aircraft.entity;

import com.google.common.collect.Lists;
import com.mojang.math.Axis;
import earth.terrarium.adastra.api.systems.GravityApi;
import immersive_aircraft.AircraftStats;
import immersive_aircraft.CompatUtil;
import immersive_aircraft.Main;
import immersive_aircraft.Sounds;
import immersive_aircraft.client.AircraftInput;
import immersive_aircraft.client.KeyBindings;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.config.AutoEnterRules;
import immersive_aircraft.config.Config;
import immersive_aircraft.data.VehicleDataLoader;
import immersive_aircraft.entity.misc.BoundingBoxDescriptor;
import immersive_aircraft.entity.misc.PassengerPositionDescriptor;
import immersive_aircraft.entity.misc.VehicleData;
import immersive_aircraft.network.c2s.CollisionMessage;
import immersive_aircraft.network.c2s.CommandMessage;
import immersive_aircraft.network.c2s.PilotInputMessage;
import immersive_aircraft.resources.bbmodel.BBAnimationVariables;
import immersive_aircraft.util.InterpolatedFloat;
import net.minecraft.BlockUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.*;

/**
 * Abstract vehicle, which handles player input, collisions, passengers, and destruction
 */
public class VehicleEntity extends net.minecraft.world.entity.vehicle.VehicleEntity {
    public final ResourceLocation identifier;

    private static final EntityDataAccessor<Float> DATA_HEALTH = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<CompoundTag> SEAT_ASSIGNMENTS = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Float> ROLL = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PILOT_INPUT_X = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PILOT_INPUT_Y = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PILOT_INPUT_Z = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);

    private static final int PILOT_INPUT_SEND_INTERVAL = 10;
    private static final int PILOT_INPUT_TIMEOUT = 30;

    protected final boolean canExplodeOnCrash;

    protected static final EntityDataAccessor<Integer> BOOST = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);

    protected int interpolationSteps;
    protected int lastTriedToExit;

    protected double x;
    protected double y;
    protected double z;

    protected double serverYRot;
    protected double serverXRot;

    protected float movementX;
    protected float movementY;
    protected float movementZ;

    private PilotInput localPilotInput = PilotInput.NONE;
    private PilotInput lastSentPilotInput;
    private int lastPilotInputSendTick;
    private UUID inputPilot;
    private long lastPilotInputReceiveTime;

    public final InterpolatedFloat pressingInterpolatedX;
    public final InterpolatedFloat pressingInterpolatedY;
    public final InterpolatedFloat pressingInterpolatedZ;

    public float roll;
    public float prevRoll;

    public double lastX;
    public double lastY;
    public double lastZ;
    public double secondLastX;
    public double secondLastY;
    public double secondLastZ;

    public boolean adaptPlayerRotation = true;
    private int drowning;
    private int inFireDamageCooldown;

    private Entity previousPilot;
    private int previousSeatCapacity = -1;
    private boolean seatsNeedReconciliation;

    /**
     * Bank angle. Only the side that flies the aircraft can derive it from the control input, so
     * every other side reads the value synchronized through {@link #receiveRoll(float)}.
     */
    public float getRoll() {
        return isControlledByLocalInstance() ? roll : entityData.get(ROLL);
    }

    /** Server side entry point for the bank angle reported by the controlling client. */
    public void receiveRoll(float value) {
        entityData.set(ROLL, Mth.clamp(value, -180.0f, 180.0f));
    }

    public float getRoll(float tickDelta) {
        return Mth.lerp(tickDelta, prevRoll, getRoll());
    }

    @Override
    public void setXRot(float pitch) {
        float loops = (float) (Math.floor((pitch + 180f) / 360f) * 360f);
        pitch -= loops;
        xRotO -= loops;
        super.setXRot(pitch);
    }

    public void setZRot(float rot) {
        roll = rot;
    }

    public void boost() {
        boost(100);
    }

    public void boost(int ticks) {
        entityData.set(BOOST, ticks);
    }

    protected void applyBoost() {

    }

    public boolean canBoost() {
        return false;
    }

    public int getBoost() {
        return entityData.get(BOOST);
    }

    public VehicleData getVehicleData() {
        return VehicleDataLoader.get(identifier);
    }

    public int getPassengerSpace() {
        return getVehicleData().getPassengerPositions().size();
    }

    @Nullable
    public PassengerPositionDescriptor getPassengerPosition(Entity passenger) {
        int layoutSize = 0;
        for (Entity rider : getPassengers()) {
            layoutSize = Math.max(layoutSize, getSeatIndex(rider) + 1);
        }
        return getVehicleData().getPassengerPosition(layoutSize, getSeatIndex(passenger));
    }

    public int getSeatIndex(Entity passenger) {
        if (!hasPassenger(passenger)) return -1;

        CompoundTag seats = entityData.get(SEAT_ASSIGNMENTS);
        String key = passenger.getStringUUID();
        if (!seats.contains(key, Tag.TAG_INT)) return -1;

        int seat = seats.getInt(key);
        return seat >= 0 && seat < getPassengerSpace() ? seat : -1;
    }

    @Nullable
    public Entity getPassengerInSeat(int seatIndex) {
        if (seatIndex < 0 || seatIndex >= getPassengerSpace()) return null;

        for (Entity passenger : getPassengers()) {
            if (getSeatIndex(passenger) == seatIndex) {
                return passenger;
            }
        }
        return null;
    }

    public boolean changeSeat(Player player, int targetSeat) {
        if (level().isClientSide || player.getVehicle() != this || targetSeat < 0 || targetSeat >= getPassengerSpace()) {
            return false;
        }

        int currentSeat = getSeatIndex(player);
        if (currentSeat < 0 || currentSeat == targetSeat) return false;

        Entity occupant = getPassengerInSeat(targetSeat);
        CompoundTag seats = entityData.get(SEAT_ASSIGNMENTS).copy();
        seats.putInt(player.getStringUUID(), targetSeat);
        if (occupant != null) {
            seats.putInt(occupant.getStringUUID(), currentSeat);
        }
        entityData.set(SEAT_ASSIGNMENTS, seats);

        validatePilotInput();

        player.displayClientMessage(Component.translatable("immersive_aircraft.seat_selected", targetSeat + 1), true);
        if (occupant instanceof Player otherPlayer) {
            otherPlayer.displayClientMessage(Component.translatable("immersive_aircraft.seat_selected", currentSeat + 1), true);
        }
        return true;
    }

    @Override
    protected void addPassenger(@NotNull Entity passenger) {
        super.addPassenger(passenger);
        if (level().isClientSide || getSeatIndex(passenger) >= 0) return;

        CompoundTag seats = entityData.get(SEAT_ASSIGNMENTS).copy();
        Set<Integer> occupiedSeats = new HashSet<>();
        for (String key : seats.getAllKeys()) {
            occupiedSeats.add(seats.getInt(key));
        }

        int seat = findFreeSeat(passenger, occupiedSeats);
        if (seat >= 0) {
            seats.putInt(passenger.getStringUUID(), seat);
            entityData.set(SEAT_ASSIGNMENTS, seats);
        } else {
            seatsNeedReconciliation = true;
        }
    }

    @Override
    protected void removePassenger(@NotNull Entity passenger) {
        super.removePassenger(passenger);

        if (passenger instanceof Player player && player.isLocalPlayer()) {
            localPilotInput = PilotInput.NONE;
            lastSentPilotInput = null;
        }

        if (level().isClientSide) return;

        CompoundTag seats = entityData.get(SEAT_ASSIGNMENTS).copy();
        seats.remove(passenger.getStringUUID());
        entityData.set(SEAT_ASSIGNMENTS, seats);
        validatePilotInput();
    }

    private void reconcilePassengerSeats() {
        CompoundTag seats = new CompoundTag();
        Set<Integer> occupiedSeats = new HashSet<>();
        for (Entity passenger : getPassengers()) {
            int seat = getSeatIndex(passenger);
            if (seat >= 0 && occupiedSeats.add(seat)) {
                seats.putInt(passenger.getStringUUID(), seat);
            }
        }

        for (Entity passenger : getPassengers()) {
            String key = passenger.getStringUUID();
            if (seats.contains(key, Tag.TAG_INT)) continue;

            int seat = findFreeSeat(passenger, occupiedSeats);
            if (seat >= 0) {
                occupiedSeats.add(seat);
                seats.putInt(key, seat);
            }
        }
        entityData.set(SEAT_ASSIGNMENTS, seats);
    }

    private int findFreeSeat(Entity passenger, Set<Integer> occupiedSeats) {
        int firstSeat = passenger instanceof Player ? 0 : 1;
        for (int seat = firstSeat; seat < getPassengerSpace(); seat++) {
            if (!occupiedSeats.contains(seat)) {
                return seat;
            }
        }
        return getPassengerSpace() > 0 && !occupiedSeats.contains(0) ? 0 : -1;
    }

    public VehicleEntity(EntityType<? extends VehicleEntity> entityType, Level world, boolean canExplodeOnCrash) {
        super(entityType, world);

        this.canExplodeOnCrash = canExplodeOnCrash;
        blocksBuilding = true;

        pressingInterpolatedX = new InterpolatedFloat(getInputInterpolationSteps());
        pressingInterpolatedY = new InterpolatedFloat(getInputInterpolationSteps());
        pressingInterpolatedZ = new InterpolatedFloat(getInputInterpolationSteps());

        identifier = BuiltInRegistries.ENTITY_TYPE.getKey(getType());
    }

    @Override
    public float maxUpStep() {
        return 0.55f;
    }

    protected float getInputInterpolationSteps() {
        return 10;
    }

    @Override
    protected Entity.MovementEmission getMovementEmission() {
        return Entity.MovementEmission.NONE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);

        entityData.define(DATA_HEALTH, 1.0f);
        entityData.define(BOOST, 0);
        entityData.define(SEAT_ASSIGNMENTS, new CompoundTag());
        entityData.define(ROLL, 0.0f);
        entityData.define(PILOT_INPUT_X, 0.0f);
        entityData.define(PILOT_INPUT_Y, 0.0f);
        entityData.define(PILOT_INPUT_Z, 0.0f);
    }

    @Override
    public boolean canCollideWith(@NotNull Entity other) {
        return canCollide(this, other);
    }

    public static boolean canCollide(Entity entity, Entity other) {
        return (other.canBeCollidedWith() || other.isPushable()) && !entity.isPassengerOfSameVehicle(other);
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public Vec3 getRelativePortalPosition(Direction.@NotNull Axis portalAxis, BlockUtil.@NotNull FoundRectangle portalRect) {
        return LivingEntity.resetForwardDirectionOfRelativePortalPosition(super.getRelativePortalPosition(portalAxis, portalRect));
    }

    @Override
    public boolean skipAttackInteraction(@NotNull Entity attacker) {
        return hasPassenger(attacker) || super.skipAttackInteraction(attacker);
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (isInvulnerableTo(source)) {
            return false;
        }

        if (source.is(DamageTypeTags.IS_FIRE)) {
            amount *= 1.0f - Mth.clamp(getFireResistance(), 0.0f, 1.0f);
            if (amount <= 0.0f) {
                return false;
            }
        }

        if (level().isClientSide || isRemoved()) {
            return true;
        }

        if (source.is(DamageTypes.IN_FIRE)) {
            if (inFireDamageCooldown > 0) {
                return false;
            }
            inFireDamageCooldown = 10;
        }

        // Creative player
        if (source.getEntity() instanceof Player player && player.getAbilities().instabuild) {
            dropInventory();
            discard();
            return true;
        }

        // Player on an empty vehicle is faster
        if (amount > 0 && source.getEntity() instanceof Player && getPassengers().isEmpty() && source.isDirect()) {
            amount = Math.max(5.0f, amount);
        }

        setHurtDir(-getHurtDir());
        setHurtTime(10);

        // todo different per vehicle
        setDamage((float) (getDamage() + Math.sqrt(amount) * 5.0f / (1.0f + getDamage() * 0.05f)));

        gameEvent(GameEvent.ENTITY_DAMAGE, source.getEntity());

        boolean force = !(source.getDirectEntity() instanceof Player);

        applyDamage(amount / getDurability() / Config.getInstance().damagePerHealthPoint, force);

        return true;
    }

    @Override
    public void setRemainingFireTicks(int ticks) {
        super.setRemainingFireTicks(0);
    }

    @Override
    public void lavaHurt() {
        if (tickCount % 10 == 0) {
            hurt(damageSources().lava(), 4.0f);
        }
    }

    private void applyDamage(float amount, boolean force) {
        if (isRemoved() || getHealth() <= 0) {
            return;
        }

        float health = getHealth() - amount;
        if (health <= 0) {
            setHealth(0);

            if (!level().isClientSide && getControllingPassenger() instanceof Player player) {
                player.awardStat(AircraftStats.CRASHES, 1);
            }

            // Saving cords for explode (if enabled)
            double x = getX();
            double y = getY();
            double z = getZ();

            discard();

            // Explode if destroyed by force
            if (force && canExplodeOnCrash && Config.getInstance().enableCrashExplosion) {
                level().explode(this, x, y, z,
                        Config.getInstance().crashExplosionRadius,
                        Config.getInstance().enableCrashFire,
                        Config.getInstance().enableCrashBlockDestruction ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);
            }

            // Drop stuff if enabled
            if (level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS) && Config.getInstance().enableDropsForNonPlayer) {
                dropInventory();
                drop();
            }
        } else {
            setHealth(health);

            if (!level().isClientSide && getControllingPassenger() instanceof Player player) {
                player.awardStat(AircraftStats.DAMAGE_RECEIVED, Mth.floor(amount * 20 + 0.5));
            }
        }
    }

    private void repair(float amount) {
        float health = Math.min(1.0f, getHealth() + amount);
        setHealth(health);
    }

    public float getDurability() {
        return 1.0f;
    }

    public float getFireResistance() {
        return 0.0f;
    }

    protected void drop() {
        if (Config.getInstance().dropAircraft) {
            ItemStack stack = new ItemStack(asItem());
            addItemTag(stack);
            spawnAtLocation(stack);
        }
    }

    protected void dropInventory() {
        // nothing
    }

    @Override
    public void onAboveBubbleCol(boolean drag) {
        level().addParticle(ParticleTypes.SPLASH, getX() + (double) random.nextFloat(), getY() + 0.7, getZ() + (double) random.nextFloat(), 0.0, 0.0, 0.0);
        if (random.nextInt(20) == 0) {
            level().playLocalSound(getX(), getY(), getZ(), getSwimSplashSound(), getSoundSource(), 1.0f, 0.8f + 0.4f * random.nextFloat(), false);
        }
        gameEvent(GameEvent.SPLASH, getControllingPassenger());
    }

    public Item asItem() {
        return Items.STICK;
    }

    @Override
    public Item getDropItem() {
        return asItem();
    }

    @Override
    public void animateHurt(float yaw) {
        setHurtDir(-getHurtDir());
        setHurtTime(10);
        setDamage(getDamage() * 11.0f);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        this.x = x;
        this.y = y;
        this.z = z;
        serverYRot = yaw;
        serverXRot = pitch;
        this.interpolationSteps = 10;
    }

    protected boolean useAirplaneControls() {
        return false;
    }

    @Override
    public void tick() {
        if (!level().isClientSide && (seatsNeedReconciliation || previousSeatCapacity != getPassengerSpace())) {
            reconcilePassengerSeats();
            previousSeatCapacity = getPassengerSpace();
            seatsNeedReconciliation = false;
        }

        Entity pilot = getControllingPassenger();
        if (!level().isClientSide) {
            validatePilotInput();
        }

        if (pilot != previousPilot) {
            if (pilot instanceof Player player && player.isLocalPlayer() && interpolationSteps > 0) {
                setPos(x, y, z);
                setRot((float) serverYRot, (float) serverXRot);
            }
            setInputs(0, 0, 0);
            pressingInterpolatedX.reset(0);
            pressingInterpolatedY.reset(0);
            pressingInterpolatedZ.reset(0);
            previousPilot = pilot;
        }

        if (tickCount % 10 == 0) {
            secondLastX = lastX;
            secondLastY = lastY;
            secondLastZ = lastZ;

            lastX = getX();
            lastY = getY();
            lastZ = getZ();

            if (secondLastX == 0 && secondLastY == 0 && secondLastZ == 0) {
                secondLastX = lastX;
                secondLastY = lastY;
                secondLastZ = lastZ;
            }
        }

        // pilot
        tickPilot();

        // An unmanned vehicle cannot bank, and a pilot that dismounted while rolled would
        // otherwise leave the last reported angle on the server forever.
        if (!level().isClientSide && getControllingPassenger() == null && entityData.get(ROLL) != 0.0f) {
            entityData.set(ROLL, 0.0f);
        }

        // wobble
        if (getHurtTime() > 0) {
            setHurtTime(getHurtTime() - 1);
        }
        if (getDamage() > 0.0f) {
            setDamage(getDamage() - 1.0f);
        }
        if (inFireDamageCooldown > 0) {
            inFireDamageCooldown--;
        }

        super.tick();

        // interpolate
        handleClientSync();

        int boost = getBoost();
        if (boost > 0) {
            entityData.set(BOOST, boost - 1);
        }

        // if it's the right side, update the velocity
        if (isControlledByLocalInstance()) {
            updateVelocity();

            // boost
            if (boost > 0) {
                applyBoost();
            }

            updateController();

            move(MoverType.SELF, getDeltaMovement());
        }

        checkInsideBlocks();

        // auto enter
        List<Entity> list = level().getEntities(this, getBoundingBox().inflate(0.2f, -0.01f, 0.2f), EntitySelector.pushableBy(this));
        if (!list.isEmpty()) {
            boolean bl = !level().isClientSide && !(getControllingPassenger() instanceof Player);
            for (Entity entity : list) {
                if (entity.hasPassenger(this)) continue;
                if (bl && !entity.isPassenger() && entity.getBbWidth() < getBbWidth() && entity instanceof LivingEntity && AutoEnterRules.canAutoEnter(entity.getType())) {
                    entity.startRiding(this);
                }
            }
        }

        // interpolate keys for visual feedback
        if (isControlledByLocalInstance()) {
            pressingInterpolatedX.update(movementX);
            pressingInterpolatedY.update(movementY);
            pressingInterpolatedZ.update(movementZ);
        }

        tickDamageParticles();

        // Automatic regeneration if requested
        if (!level().isClientSide) {
            int t = Config.getInstance().regenerateHealthEveryNTicks;
            if (t > 0 && level().getGameTime() % t == 0) {
                repair(0.05f / getDurability());
            }
        }

        // Statistics tracking
        if (!level().isClientSide && getControllingPassenger() instanceof Player player) {
            double dist = getSpeedVector().length() * 100.0;
            player.awardStat(AircraftStats.DISTANCE_TOTAL, Mth.floor(dist + 0.5));
            player.awardStat(AircraftStats.TIME_IN_AIRCRAFT, 1);
        }
    }

    private void tickDamageParticles() {
        if (level().isClientSide && random.nextFloat() > getHealth()) {
            // Damage particles
            List<AABB> shapes = getShapes();
            AABB shape = shapes.get(random.nextInt(shapes.size()));
            Vec3 center = shape.getCenter();
            double x = center.x + shape.getXsize() * (random.nextDouble() - 0.5) * 1.5;
            double y = center.y + shape.getYsize() * (random.nextDouble() - 0.5) * 1.5;
            double z = center.z + shape.getZsize() * (random.nextDouble() - 0.5) * 1.5;

            Vec3 speed = getSpeedVector();
            level().addParticle(ParticleTypes.SMOKE, x, y, z, speed.x, speed.y, speed.z);
            if (getHealth() < 0.5) {
                level().addParticle(ParticleTypes.SMALL_FLAME, x, y, z, speed.x, speed.y, speed.z);
            }
        }

        // Drowning particles
        if (isUnderWater() && drowning < 200) {
            drowning++;

            for (AABB shape : getShapes()) {
                Vec3 center = shape.getCenter();
                double x = center.x + shape.getXsize() * (random.nextDouble() - 0.5) * 1.5;
                double y = center.y + shape.getYsize() * (random.nextDouble() - 0.5) * 1.5;
                double z = center.z + shape.getZsize() * (random.nextDouble() - 0.5) * 1.5;
                this.level().addParticle(ParticleTypes.BUBBLE, x, y, z, 0.0, 0.0, 0.0);
            }
        }
    }

    private void tickPilot() {
        for (Entity entity : getPassengers()) {
            if (entity instanceof Player player && player.isLocalPlayer()) {
                if ((useAirplaneControls() ? KeyBindings.throttleDown : KeyBindings.down).isDown() && onGround() && getDeltaMovement().length() < 0.01) {
                    player.displayClientMessage(Component.translatable("mount.onboard", KeyBindings.dismount.getTranslatedKeyMessage()), true);
                }

                if (Main.debouncingGetter.is(Main.Key.DISMOUNT)) {
                    if (onGround() || tickCount - lastTriedToExit < 20) {
                        NetworkHandler.sendToServer(new CommandMessage(CommandMessage.Key.DISMOUNT, getDeltaMovement()));
                        player.setJumping(false);
                    } else {
                        lastTriedToExit = tickCount;
                        player.displayClientMessage(Component.translatable("immersive_aircraft.tried_dismount"), true);
                    }
                }

                if (Main.debouncingGetter.is(Main.Key.BOOST) && getControllingPassenger() == player && canBoost()) {
                    NetworkHandler.sendToServer(new CommandMessage(CommandMessage.Key.BOOST, getDeltaMovement()));
                    Vec3 p = position();
                    level().playLocalSound(p.x(), p.y(), p.z(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 1.0f, 1.0f, true);
                }
            }
        }

        //controls
        Entity pilot = getControllingPassenger();
        if (pilot instanceof Player player && player.isLocalPlayer()) {
            // Keyboard is always sampled. Mouse flight takes over the attitude in
            // AircraftEntity#updateController and never consumes these values; sampling them
            // anyway keeps the keyboard usable for add-on vehicles that bypass
            // super.updateController(), instead of leaving them completely uncontrollable.
            setInputs(AircraftInput.axis(KeyBindings.left, KeyBindings.right),
                    AircraftInput.axis(useAirplaneControls() ? KeyBindings.throttleUp : KeyBindings.up,
                            useAirplaneControls() ? KeyBindings.throttleDown : KeyBindings.down),
                    AircraftInput.axis(useAirplaneControls() ? KeyBindings.push : KeyBindings.forward,
                            useAirplaneControls() ? KeyBindings.pull : KeyBindings.backward));

            localPilotInput = new PilotInput(movementX, movementY, movementZ);
            if (lastSentPilotInput == null || !localPilotInput.equals(lastSentPilotInput)
                || tickCount - lastPilotInputSendTick >= PILOT_INPUT_SEND_INTERVAL) {
                NetworkHandler.sendToServer(new PilotInputMessage(getId(), localPilotInput.x(), localPilotInput.y(), localPilotInput.z()));
                lastSentPilotInput = localPilotInput;
                lastPilotInputSendTick = tickCount;
            }
        } else {
            setInputs(0, 0, 0);
            localPilotInput = PilotInput.NONE;
            lastSentPilotInput = null;
        }
    }

    private void handleClientSync() {
        if (isControlledByLocalInstance()) {
            interpolationSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
        }
        if (interpolationSteps <= 0) {
            return;
        }
        double interpolatedX = getX() + (x - getX()) / (double) interpolationSteps;
        double interpolatedY = getY() + (y - getY()) / (double) interpolationSteps;
        double interpolatedZ = getZ() + (z - getZ()) / (double) interpolationSteps;
        double interpolatedYaw = Mth.wrapDegrees(serverYRot - (double) getYRot());
        setYRot(getYRot() + (float) interpolatedYaw / (float) interpolationSteps);
        setXRot(getXRot() + (float) (serverXRot - (double) getXRot()) / (float) interpolationSteps);

        setPos(interpolatedX, interpolatedY, interpolatedZ);
        setRot(getYRot(), getXRot());

        --interpolationSteps;
    }

    protected void updateVelocity() {
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04f * (CompatUtil.isModLoaded("ad_astra") ? GravityApi.API.getGravity(level(), BlockPos.containing(getEyePosition())) : 1);
    }

    protected void updateController() {
    }

    @Override
    public void positionRider(@NotNull Entity passenger, @NotNull MoveFunction positionUpdater) {
        if (!hasPassenger(passenger)) {
            return;
        }

        PassengerPositionDescriptor passengerPosition = getPassengerPosition(passenger);
        if (passengerPosition == null) return;

        Matrix4f transform = getVehicleTransform();
        float x = passengerPosition.x();
        float y = passengerPosition.y();
        float z = passengerPosition.z();

        // Passenger offset
        Vec3 attachmentPoint = passenger.getVehicleAttachmentPoint(this);
        x -= (float) attachmentPoint.x;
        y -= (float) attachmentPoint.y;
        z -= (float) attachmentPoint.z;

        Vector4f worldPosition = transformPosition(transform, x, y, z);
        passenger.setPos(worldPosition.x, worldPosition.y, worldPosition.z);

        if (adaptPlayerRotation && !(level().isClientSide && passenger instanceof Player player && player.isLocalPlayer() && MouseFlight.cameraOverridden(this))) {
            passenger.setYRot(passenger.getYRot() + (getYRot() - yRotO));
            passenger.setYHeadRot(passenger.getYHeadRot() + (getYRot() - yRotO));
        }

        positionUpdater.accept(passenger, worldPosition.x, worldPosition.y, worldPosition.z);

        copyEntityData(passenger);
        if (passenger instanceof Animal animal && getPassengers().size() > 2) {
            int angle = passenger.getId() % 2 == 0 ? 90 : 270;
            passenger.setYBodyRot(animal.yBodyRot + (float) angle);
            passenger.setYHeadRot(passenger.getYHeadRot() + (float) angle);
        }
    }

    protected Vec3 getDismountOffset(double vehicleWidth, double passengerWidth) {
        double offset = (vehicleWidth + passengerWidth + (double) 1.0E-5f) / 2.0;
        float yaw = getYRot() + getDismountRotation();
        float x = -Mth.sin(yaw * ((float) Math.PI / 180));
        float z = Mth.cos(yaw * ((float) Math.PI / 180));
        float n = Math.max(Math.abs(x), Math.abs(z));
        return new Vec3((double) x * offset / (double) n, 0.0, (double) z * offset / (double) n);
    }

    protected float getDismountRotation() {
        return 90.0f;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 vec3d = getDismountOffset(getBbWidth() * Mth.SQRT_OF_TWO, passenger.getBbWidth() * Mth.SQRT_OF_TWO);
        double ox = getX() + vec3d.x;
        double oz = getZ() + vec3d.z;
        BlockPos exitPos = new BlockPos((int) ox, (int) getY(), (int) oz);
        BlockPos floorPos = exitPos.below();
        if (!level().isWaterAt(floorPos)) {
            ArrayList<Vec3> list = Lists.newArrayList();
            double exitHeight = level().getBlockFloorHeight(exitPos);
            if (DismountHelper.isBlockFloorValid(exitHeight)) {
                list.add(new Vec3(ox, (double) exitPos.getY() + exitHeight, oz));
            }
            double floorHeight = level().getBlockFloorHeight(floorPos);
            if (DismountHelper.isBlockFloorValid(floorHeight)) {
                list.add(new Vec3(ox, (double) floorPos.getY() + floorHeight, oz));
            }
            for (Pose entityPose : passenger.getDismountPoses()) {
                for (Vec3 vec3d2 : list) {
                    if (!DismountHelper.canDismountTo(level(), vec3d2, passenger, entityPose)) continue;
                    passenger.setPose(entityPose);
                    return vec3d2;
                }
            }
        }

        return super.getDismountLocationForPassenger(passenger);
    }

    public void copyEntityData(Entity entity) {
        PassengerPositionDescriptor passengerPosition = getPassengerPosition(entity);
        float bodyYaw = passengerPosition == null ? 0.0f : passengerPosition.yaw() * Mth.RAD_TO_DEG;
        entity.setYBodyRot(getYRot() + bodyYaw);

        // A configured stance rotates the body without constraining the passenger's view.
        if (bodyYaw != 0.0f) return;

        if (level().isClientSide && entity instanceof Player player && player.isLocalPlayer() && MouseFlight.cameraOverridden(this)) {
            float headYaw = Mth.clamp(Mth.wrapDegrees(entity.getYRot() - getYRot()), -85.0f, 85.0f);
            entity.setYHeadRot(getYRot() + headYaw);
            return;
        }

        float f = Mth.wrapDegrees(entity.getYRot() - getYRot());
        float g = Mth.clamp(f, -105.0f, 105.0f);
        entity.yRotO += g - f;
        entity.setYRot(entity.getYRot() + g - f);
        entity.setYHeadRot(entity.getYRot());
    }

    @Override
    public void onPassengerTurned(@NotNull Entity passenger) {
        copyEntityData(passenger);
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
        tag.putFloat("VehicleHealth", getHealth());
        tag.put("SeatAssignments", entityData.get(SEAT_ASSIGNMENTS).copy());
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
        entityData.set(SEAT_ASSIGNMENTS, tag.getCompound("SeatAssignments").copy());
        // Saved riders are attached after the vehicle's own NBT has been read.
        seatsNeedReconciliation = true;
        if (tag.contains("VehicleHealth")) {
            setHealth(tag.getFloat("VehicleHealth"));
        }
    }

    public void addItemTag(ItemStack stack) {
        // Store plane's name
        if (hasCustomName()) {
            stack.set(DataComponents.CUSTOM_NAME, getCustomName());
        }
    }

    public void readItemTag(ItemStack stack) {
        // Read plane's name
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            setCustomName(stack.get(DataComponents.CUSTOM_NAME));
        }
    }

    @Override
    public InteractionResult interact(@NotNull Player player, @NotNull InteractionHand hand) {
        if (getHealth() < 1.0f && (player.isShiftKeyDown() || !Config.getInstance().requireShiftForRepair) && !hasPassenger(player)) {
            if (!level().isClientSide) {
                player.causeFoodExhaustion(Config.getInstance().repairExhaustion);
                repair(Config.getInstance().repairSpeed);

                // Repair message
                MutableComponent component = Component.translatable("immersive_aircraft.repair", (int) (getHealth() * 100.0f));
                if (getHealth() < 0.33) {
                    component.withStyle(ChatFormatting.RED);
                } else if (getHealth() < 0.66) {
                    component.withStyle(ChatFormatting.GOLD);
                } else {
                    component.withStyle(ChatFormatting.GREEN);
                }
                player.displayClientMessage(component, true);

                level().playSound(null, getX(), getY(), getZ(), Sounds.REPAIR.get(), SoundSource.NEUTRAL, 1.0f, 0.7f + random.nextFloat() * 0.2f);
            } else {
                // Repair particles
                for (AABB shape : getAdditionalShapes()) {
                    for (int i = 0; i < 5; i++) {
                        Vec3 center = shape.getCenter();
                        double x = center.x + shape.getXsize() * (random.nextDouble() - 0.5) * 1.5;
                        double y = center.y + shape.getYsize() * (random.nextDouble() - 0.5) * 1.5;
                        double z = center.z + shape.getZsize() * (random.nextDouble() - 0.5) * 1.5;
                        level().addParticle(ParticleTypes.COMPOSTER, x, y, z, 0, random.nextDouble(), 0);
                    }
                }
            }

            return InteractionResult.CONSUME;
        }
        if (!isValidDimension()) {
            player.displayClientMessage(Component.translatable("immersive_aircraft.invalid_dimension"), true);
            return InteractionResult.FAIL;
        }
        if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        if (hasPassenger(player)) {
            return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void move(@NotNull MoverType movementType, @NotNull Vec3 movement) {
        Vec3 prediction = position().add(movement);
        super.move(movementType, movement);

        // Collision damage
        if ((verticalCollision || horizontalCollision) && level().isClientSide) {
            double maxPossibleError = movement.length();
            double error = prediction.distanceTo(position());
            if (error <= maxPossibleError) {
                float collision = (float) (error - (verticalCollision ? Math.abs(getGravity()) : 0.0)) - 0.05f;
                if (collision > 0) {
                    float repeat = 1.0f - (getHurtTime() + 1) / 10.0f;
                    if (repeat > 0.0001f) {
                        NetworkHandler.sendToServer(new CollisionMessage(collision * repeat * repeat));
                    }
                }
            }
        }
    }

    @Override
    public float getBlockSpeedFactor() {
        return Math.min(1.0f, super.getBlockSpeedFactor());
    }

    @Override
    protected void checkFallDamage(double heightDifference, boolean onGround, @NotNull BlockState landedState, @NotNull BlockPos landedPosition) {

    }

    public float getHealth() {
        return entityData.get(DATA_HEALTH);
    }

    public void setHealth(float damage) {
        entityData.set(DATA_HEALTH, damage);
    }

    @Override
    protected boolean canAddPassenger(@NotNull Entity passenger) {
        if (getPassengers().size() >= getPassengerSpace() || isEyeInFluid(FluidTags.WATER)) {
            return false;
        }

        int firstSeat = passenger instanceof Player ? 0 : 1;
        for (int seat = firstSeat; seat < getPassengerSpace(); seat++) {
            if (getPassengerInSeat(seat) == null) {
                return true;
            }
        }
        return false;
    }

    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        if (getPassengerInSeat(0) instanceof LivingEntity le) {
            return le;
        }
        return null;
    }

    @Nullable
    public Entity getGunner(int offset) {
        Entity gunner = getPassengerInSeat(Math.max(0, getPassengerSpace() - 1 - offset));
        return gunner != null ? gunner : getControllingPassenger();
    }

    public void setInputs(float x, float y, float z) {
        this.movementX = x;
        this.movementY = y;
        this.movementZ = z;
    }

    /**
     * Returns immediate sampled controls for the local pilot, otherwise the server's synchronized controls.
     * Server reads validate pilot ownership and expiry even before this vehicle's tick runs.
     */
    public PilotInput getPilotInput() {
        if (level().isClientSide) {
            if (getControllingPassenger() instanceof Player player && player.isLocalPlayer()) {
                return localPilotInput;
            }
        } else {
            validatePilotInput();
            if (inputPilot == null) return PilotInput.NONE;
        }

        return new PilotInput(entityData.get(PILOT_INPUT_X), entityData.get(PILOT_INPUT_Y), entityData.get(PILOT_INPUT_Z));
    }

    public void receivePilotInput(ServerPlayer player, float x, float y, float z) {
        if (level().isClientSide || player.getVehicle() != this || getControllingPassenger() != player
            || player.isRemoved() || !player.isAlive() || player.hasDisconnected()
            || !Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)) {
            return;
        }

        inputPilot = player.getUUID();
        lastPilotInputReceiveTime = level().getGameTime();
        entityData.set(PILOT_INPUT_X, Mth.clamp(x, -1.0f, 1.0f));
        entityData.set(PILOT_INPUT_Y, Mth.clamp(y, -1.0f, 1.0f));
        entityData.set(PILOT_INPUT_Z, Mth.clamp(z, -1.0f, 1.0f));
    }

    private void validatePilotInput() {
        if (inputPilot == null) return;

        // Bind input to the current pilot rather than the pilot observed on the previous vehicle tick.
        if (!(getControllingPassenger() instanceof ServerPlayer player) || !inputPilot.equals(player.getUUID())
            || player.getVehicle() != this || player.isRemoved() || !player.isAlive() || player.hasDisconnected()
            || level().getGameTime() - lastPilotInputReceiveTime >= PILOT_INPUT_TIMEOUT) {
            inputPilot = null;
            entityData.set(PILOT_INPUT_X, 0.0f);
            entityData.set(PILOT_INPUT_Y, 0.0f);
            entityData.set(PILOT_INPUT_Z, 0.0f);
        }
    }

    public boolean canTurnOnEngine(Entity pilot) {
        return pilot instanceof Player;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(asItem());
    }

    public boolean isWithinParticleRange() {
        return Main.cameraGetter.getPosition().distanceToSqr(position()) < 1024;
    }

    protected Vector4f transformPosition(Matrix4f transform, float x, float y, float z) {
        return transform.transform(new Vector4f(x, y, z, 1));
    }

    protected Vector3f transformVector(float x, float y, float z) {
        return transformVector(getVehicleNormalTransform(), x, y, z);
    }

    protected Vector3f transformVectorQuantized(float x, float y, float z) {
        return transformVector(getVehicleNormalTransformQuantized(), x, y, z);
    }

    protected Vector3f transformVector(Matrix3f transform, float x, float y, float z) {
        return transform.transform(new Vector3f(x, y, z));
    }

    public Matrix4f getVehicleTransform() {
        Matrix4f transform = new Matrix4f();
        transform.translate((float) getX(), (float) getY(), (float) getZ());
        transform.rotate(Axis.YP.rotationDegrees(-getYRot()));
        transform.rotate(Axis.XP.rotationDegrees(getXRot()));
        transform.rotate(Axis.ZP.rotationDegrees(getRoll()));
        return transform;
    }

    private float quantize(float value) {
        int floor = Mth.floor(value * 256.0f / 360.0f);
        return (floor * 360) / 256.0f;
    }

    public Matrix3f getVehicleNormalTransformQuantized() {
        Matrix3f transform = new Matrix3f();
        transform.rotate(Axis.YP.rotationDegrees(-quantize(getYRot())));
        transform.rotate(Axis.XP.rotationDegrees(quantize(getXRot())));
        transform.rotate(Axis.ZP.rotationDegrees(quantize(getRoll())));
        return transform;
    }

    public Matrix3f getVehicleNormalTransform() {
        Matrix3f transform = new Matrix3f();
        transform.rotate(Axis.YP.rotationDegrees(-getYRot()));
        transform.rotate(Axis.XP.rotationDegrees(getXRot()));
        transform.rotate(Axis.ZP.rotationDegrees(getRoll()));
        return transform;
    }

    public Vector3f getForwardDirection() {
        return transformVector(0.0f, 0.0f, 1.0f);
    }

    public Vector3f getRightDirection() {
        Vector3f f = transformVector(1.0f, 0.0f, 0.0f);
        return new Vector3f(f.x(), f.y(), f.z());
    }

    public Vector3f getTopDirection() {
        return transformVector(0.0f, 1.0f, 0.0f);
    }

    // This field is used in some addons!
    @SuppressWarnings("unused")
    protected static final Vector4f ZERO_VEC4 = new Vector4f();

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double d = Config.getInstance().renderDistance * getViewScale();
        return distance < d * d;
    }

    public void chill() {

    }

    public Vec3 toVec3d(Vector3f v) {
        return new Vec3(v.x, v.y, v.z);
    }

    public boolean isValidDimension() {
        return Config.getInstance().validDimensions.getOrDefault(this.level().dimension().location().toString(), true);
    }

    protected AABB getOffsetBoundingBox(BoundingBoxDescriptor descriptor) {
        Vector3f center = transformVectorQuantized(descriptor.x(), descriptor.y(), descriptor.z());
        return new AABB(
                center.x() - descriptor.width() / 2.0 + getX(),
                center.y() - descriptor.height() / 2.0 + getY(),
                center.z() - descriptor.width() / 2.0 + getZ(),
                center.x() + descriptor.width() / 2.0 + getX(),
                center.y() + descriptor.height() / 2.0 + getY(),
                center.z() + descriptor.width() / 2.0 + getZ());
    }

    public List<AABB> getAdditionalShapes() {
        return getVehicleData().getBoundingBoxes().stream().map(this::getOffsetBoundingBox).toList();
    }

    public List<AABB> getShapes() {
        List<AABB> shapes = new ArrayList<>(getAdditionalShapes());
        shapes.add(getBoundingBox());
        return shapes;
    }

    public Vec3 getSpeedVector() {
        return new Vec3((lastX - secondLastX) / 10.0f, (lastY - secondLastY) / 10.0f, (lastZ - secondLastZ) / 10.0f);
    }

    public boolean isPilotCreative() {
        return getControllingPassenger() instanceof Player player && player.isCreative();
    }

    /**
     * Whether this vehicle opts into mouse flight control. Off by default; fixed-wing aircraft
     * turn it on in {@link AirplaneEntity}.
     *
     * <p>Rotorcraft and quadcopters are deliberately excluded: they already steer with the
     * pilot's head, and stacking a second control law on top would make them spin.
     *
     * <p>Add-on vehicles that extend {@link AirplaneEntity} get mouse flight for free; those
     * extending {@link VehicleEntity} or {@link AircraftEntity} directly keep the original
     * behaviour untouched.
     */
    public boolean supportsMouseControl() {
        return false;
    }

    /** Tick at which the mouse flight controller last actually ran (written by AircraftEntity). */
    protected int lastMouseControlTick = -1000;

    /**
     * Whether the mouse controller ran within the last two ticks.
     *
     * <p>This is a safety net for add-on vehicles: if one overrides {@code updateController()}
     * without calling {@code super}, the reticle control law never executes. Letting the camera
     * take over anyway would leave the camera chasing the reticle while the airframe does not
     * follow. Reporting "not live" here hands both the camera and the keyboard back to vanilla.
     */
    public boolean isMouseControlLive() {
        return tickCount - lastMouseControlTick <= 2;
    }

    public double getZoom() {
        return 0.0;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling();
        for (AABB additionalShape : getAdditionalShapes()) {
            box = box.minmax(additionalShape);
        }
        return box;
    }

    public void setAnimationVariables(float tickDelta) {
        BBAnimationVariables.set("pressing_interpolated_x", pressingInterpolatedX.getSmooth(tickDelta));
        BBAnimationVariables.set("pressing_interpolated_y", pressingInterpolatedY.getSmooth(tickDelta));
        BBAnimationVariables.set("pressing_interpolated_z", pressingInterpolatedZ.getSmooth(tickDelta));

        Vec3 speed = getSpeedVector();
        BBAnimationVariables.set("velocity_x", (float) speed.x);
        BBAnimationVariables.set("velocity_y", (float) speed.y);
        BBAnimationVariables.set("velocity_z", (float) speed.z);
    }

    @Override
    public Component getDisplayName() {
        return super.getDisplayName();
    }
}
