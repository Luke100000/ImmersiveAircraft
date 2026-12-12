package immersive_aircraft;

import immersive_aircraft.client.AircraftInput;
import immersive_aircraft.client.KeyBindings;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.config.Config;
import immersive_aircraft.config.ConfigScreen;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.network.ClientMessageHandler;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

public class ClientMain {
    private static int activeTicks;

    protected static boolean consumeClick(KeyMapping keyMapping) {
        boolean clicked = false;
        while (keyMapping.consumeClick()) {
            clicked = true;
        }
        return clicked;
    }

    public static void postLoad() {
        Main.messageHandler = new ClientMessageHandler();
        Main.cameraGetter = () -> Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Main.firstPersonGetter = () -> Minecraft.getInstance().options.getCameraType() == CameraType.FIRST_PERSON;
        Main.debouncingGetter = key -> {
            if (key == Main.Key.BOOST) {
                return consumeClick(KeyBindings.boost);
            } else if (key == Main.Key.DISMOUNT) {
                return consumeClick(KeyBindings.dismount);
            }
            return false;
        };
    }

    private static boolean isZooming;
    private static CameraType perspectiveBeforeZoom;

    private static boolean isInVehicle;
    private static CameraType lastPerspective;

    private static long lastTime;

    /**
     * Opens the Cloth Config screen. If Cloth Config is not installed this degrades to a chat
     * message instead of dying with a NoClassDefFoundError.
     */
    private static void openConfigScreen() {
        try {
            Class.forName("me.shedaniel.clothconfig2.api.ConfigBuilder");
            Minecraft.getInstance().setScreen(ConfigScreen.getScreen(Config.getInstance()));
        } catch (Throwable t) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                player.displayClientMessage(Component.translatable("immersive_aircraft.config_unavailable"), true);
            }
        }
    }

    public static void tick() {
        Minecraft client = Minecraft.getInstance();

        AircraftInput.init();

        MouseFlight.tick();

        // Loader-independent config screen entry. NeoForge has the mod list button and Fabric has
        // ModMenu, but this keybind works on both.
        if (KeyBindings.openConfig.consumeClick()) {
            openConfigScreen();
        }

        if (client.screen != null || client.player == null || !(client.player.getRootVehicle() instanceof VehicleEntity)) {
            consumeClick(KeyBindings.boost);
            consumeClick(KeyBindings.dismount);
        }

        Main.frameTime = client.getTimer().getGameTimeDeltaTicks();

        // Only tick once per tick
        if (client.level == null || client.level.getGameTime() == lastTime) {
            return;
        }
        lastTime = client.level.getGameTime();

        // Toggle view when entering a vehicle
        if (Config.getInstance().separateCamera) {
            LocalPlayer player = client.player;
            boolean b = player != null && player.getRootVehicle() instanceof VehicleEntity;
            if (b != isInVehicle) {
                if (lastPerspective == null) {
                    lastPerspective = Config.getInstance().useThirdPersonByDefault ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON;
                }

                isInVehicle = b;

                CameraType perspective = client.options.getCameraType();
                client.options.setCameraType(lastPerspective);
                lastPerspective = perspective;
            }
        }

        boolean scoping = client.player != null && client.player.getVehicle() instanceof InventoryVehicleEntity vehicle && vehicle.isScoping(client.player);
        if (scoping != isZooming) {
            isZooming = scoping;
            if (isZooming) {
                perspectiveBeforeZoom = client.options.getCameraType();
                client.options.setCameraType(CameraType.FIRST_PERSON);
            } else {
                client.options.setCameraType(perspectiveBeforeZoom);
            }
        }

        if (client.player != null && client.player.getVehicle() instanceof InventoryVehicleEntity vehicle) {
            // Fire weapons when in a vehicle
            activeTicks++;

            if (activeTicks > 20 && AircraftInput.strength(KeyBindings.use) > 0.5f && client.player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) {
                vehicle.clientFireWeapons(client.player);
            }
        } else {
            activeTicks = 0;
        }
    }
}
