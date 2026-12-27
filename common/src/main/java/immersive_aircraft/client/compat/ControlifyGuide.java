package immersive_aircraft.client.compat;

import dev.isxander.controlify.api.ControlifyEntrypoint;
import dev.isxander.controlify.api.action.ActionAccessor;
import dev.isxander.controlify.api.action.ActionEvents;
import dev.isxander.controlify.api.action.ActionSpec;
import dev.isxander.controlify.api.action.BuiltinActionLayers;
import dev.isxander.controlify.api.contextual.BuiltinContextualDomains;
import dev.isxander.controlify.api.contextual.ContextualStateSink;
import dev.isxander.controlify.api.contextual.InGameContext;
import immersive_aircraft.client.KeyBindings;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

public final class ControlifyGuide implements ControlifyEntrypoint {
    private final Map<KeyMapping, ActionAccessor> actions = new HashMap<>();

    @Override
    public void onControlifyInitialize() {
        // Registering our keys ourselves keeps their ids independent of how Controlify discovers modded keys.
        ActionEvents.REGISTER_ACTIONS.subscribeForever(registry -> {
            for (KeyMapping key : KeyBindings.list) {
                actions.put(key, registry.register(ActionSpec.builder()
                        .id(ControlifyInput.actionId(key))
                        .name(Component.translatable(key.getName()))
                        .category(key.getCategory().label())
                        .layer(BuiltinActionLayers.IN_GAME)
                        .build()));
            }
        });
        ActionEvents.REGISTER_PROXIES.subscribeForever(proxies -> actions.forEach((key, action) -> proxies.proxyKeyMapping(action, key)));
        BuiltinContextualDomains.IN_GAME.registerContributor((context, sink) -> {
            for (KeyMapping key : KeyBindings.list) {
                contribute(key, context, sink);
            }
        });
    }

    private static void contribute(KeyMapping key, InGameContext context, ContextualStateSink sink) {
        String name = key.getName().replace("multi_", "").replace("fallback_", "");
        Identifier id = Identifier.fromNamespaceAndPath("immersive_aircraft", name);
        Identifier fallbackId = Identifier.fromNamespaceAndPath("immersive_aircraft", name + "/fallback");
        boolean active = key.getName().equals(AircraftGuide.label(key, context.player()));
        KeyMapping vanilla = KeyBindings.getFallbackKey(key);
        boolean fallback = active && AircraftGuide.binding(key, context.player()) == key
                           && vanilla != null && !hasOwnBinding(key, context);
        sink.contributeFact(id, active);
        sink.contributeFact(fallbackId, fallback);
        if (vanilla == context.client().options.keyShift) {
            Identifier toggleId = Identifier.fromNamespaceAndPath("immersive_aircraft", name + "/toggle");
            sink.contributeFact(toggleId, fallback && !ControlifyInput.isBound(context.controller().input().getAction(ControlifyInput.actionId(vanilla))));
        }
        if (key == KeyBindings.throttleUp) {
            Identifier triggerId = Identifier.fromNamespaceAndPath("immersive_aircraft", name + "/trigger");
            sink.contributeFact(triggerId, active && AircraftGuide.binding(key, context.player()) != key);
        }
    }

    private static boolean hasOwnBinding(KeyMapping key, InGameContext context) {
        return ControlifyInput.isBound(context.controller().input().getAction(ControlifyInput.actionId(key)));
    }
}
