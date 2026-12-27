package immersive_aircraft.client.compat;

import dev.isxander.controlify.api.ControlifyApi;
import dev.isxander.controlify.api.action.Action;
import dev.isxander.controlify.api.controller.Controller;
import immersive_aircraft.client.ControllerInput;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.resources.Identifier;

public final class ControlifyInput implements ControllerInput {
    // Controlify 4.1 only binds the sneak toggle by default, holding its button still has to descend
    private static final Identifier TOGGLE_SNEAK = vanilla("toggle_sneak");

    @Override
    public float strength(KeyMapping key) {
        ControlifyApi api = ControlifyApi.get();
        Controller controller = api.getCurrentController().orElse(null);
        if (controller == null || !api.currentInputMode().isController()) {
            return -1;
        }
        Action action = controller.input().getAction(actionId(key));
        if (key == Minecraft.getInstance().options.keyShift && !isBound(action)) {
            action = controller.input().getAction(TOGGLE_SNEAK);
        }
        if (!isBound(action)) return -1;
        // Analog bindings report a value, digital ones only whether they are held
        float value = action.continuous().getContinuous();
        return value > 0 ? value : action.latch().isLatchActive() ? 1 : 0;
    }

    static boolean isBound(Action action) {
        return action != null && !action.bindings().isEmpty();
    }

    /** Vanilla keys have their own actions, all others are registered under their name. */
    static Identifier actionId(KeyMapping key) {
        Options options = Minecraft.getInstance().options;
        if (key == options.keyLeft) return vanilla("strafe_left");
        if (key == options.keyRight) return vanilla("strafe_right");
        if (key == options.keyUp) return vanilla("walk_forward");
        if (key == options.keyDown) return vanilla("walk_backward");
        if (key == options.keyJump) return vanilla("jump");
        if (key == options.keyShift) return vanilla("sneak");
        if (key == options.keyAttack) return vanilla("attack");
        if (key == options.keyUse) return vanilla("use");
        return Identifier.fromNamespaceAndPath("controlify_modded", key.getName());
    }

    private static Identifier vanilla(String name) {
        return Identifier.fromNamespaceAndPath("controlify", name);
    }
}
