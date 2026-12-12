package immersive_aircraft.network.c2s;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Bank angle from the controlling client.
 *
 * <p>{@code roll} is derived from the control input, so only the client that flies the aircraft
 * knows it. Synched entity data is server authoritative, which means a client cannot push a value
 * through it; without this message the server (and therefore every other player) sees a level
 * aircraft, and all server side geometry that goes through {@code getVehicleTransform()} uses a
 * roll of zero.
 */
public class RollMessage extends Message {
    public static final StreamCodec<RegistryFriendlyByteBuf, RollMessage> STREAM_CODEC = StreamCodec.ofMember(RollMessage::encode, RollMessage::new);
    public static final CustomPacketPayload.Type<RollMessage> TYPE = Message.createType("roll");

    private final int vehicleId;
    private final float roll;

    public RollMessage(int vehicleId, float roll) {
        this.vehicleId = vehicleId;
        this.roll = roll;
    }

    public RollMessage(RegistryFriendlyByteBuf b) {
        vehicleId = b.readVarInt();
        roll = b.readFloat();
    }

    @Override
    public CustomPacketPayload.Type<RollMessage> type() {
        return TYPE;
    }

    @Override
    public void encode(RegistryFriendlyByteBuf b) {
        b.writeVarInt(vehicleId);
        b.writeFloat(roll);
    }

    @Override
    public void receiveServer(ServerPlayer player) {
        if (player.getVehicle() instanceof VehicleEntity vehicle && vehicle.getId() == vehicleId
            && vehicle.getControllingPassenger() == player && Float.isFinite(roll)) {
            vehicle.receiveRoll(roll);
        }
    }
}
