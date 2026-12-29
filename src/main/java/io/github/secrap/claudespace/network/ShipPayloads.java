package io.github.secrap.claudespace.network;

import io.github.secrap.claudespace.client.ClientShipState;
import io.github.secrap.claudespace.ship.ShipManager;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ShipPayloads {
    private ShipPayloads() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(PilotInputPayload.TYPE, PilotInputPayload.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ShipManager.input(player, payload);
            }
        });
        registrar.playToServer(PilotActionPayload.TYPE, PilotActionPayload.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ShipManager.action(player, payload);
            }
        });
        registrar.playToClient(TelemetryPayload.TYPE, TelemetryPayload.CODEC,
                (payload, context) -> ClientShipState.accept(payload));
        registrar.playToClient(HudMessagePayload.TYPE, HudMessagePayload.CODEC,
                (payload, context) -> ClientShipState.accept(payload));
    }
}
