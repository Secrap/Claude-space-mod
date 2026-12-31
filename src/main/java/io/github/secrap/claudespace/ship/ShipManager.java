package io.github.secrap.claudespace.ship;

import io.github.secrap.claudespace.entity.PilotSeatEntity;
import io.github.secrap.claudespace.network.PilotActionPayload;
import io.github.secrap.claudespace.network.PilotInputPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Keeps one controller per loaded ship and connects pilots to them. Server thread only. */
public final class ShipManager {
    private static final int INPUT_TIMEOUT_TICKS = 10;

    private static final Map<UUID, ShipController> CONTROLLERS = new HashMap<>();
    private static final Map<UUID, ReceivedInput> INPUTS = new HashMap<>();

    private record ReceivedInput(PilotInputPayload input, int tick) {
    }

    private ShipManager() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ShipManager::onServerTick);
        NeoForge.EVENT_BUS.addListener(ShipManager::onServerStopped);
        SableShipBridge.onPhysicsStep((ship, seconds) -> controller(ship).physicsStep(ship, seconds));
    }

    public static void input(ServerPlayer player, PilotInputPayload payload) {
        INPUTS.put(player.getUUID(), new ReceivedInput(payload.sanitised(), player.server.getTickCount()));
    }

    public static void action(ServerPlayer player, PilotActionPayload payload) {
        shipPilotedBy(player).ifPresent(ship -> {
            if (payload.action() == PilotActionPayload.LAND) {
                controller(ship).land(ship, player);
            } else if (payload.action() == PilotActionPayload.CRUISE_STEP) {
                controller(ship).cruiseStep(ship, player, Integer.signum(payload.value()));
            }
        });
    }

    public static void toggleRamp(ServerPlayer player, BlockPos plotPos) {
        SableShipBridge.shipContaining(player.serverLevel(), plotPos)
                .ifPresent(ship -> controller(ship).toggleRamp(ship, player));
    }

    /** One line per ship, for the debug command. */
    public static String describe(SableShipBridge.Ship ship) {
        var position = ship.position();
        return String.format("%s %s at %.0f %.0f %.0f", ShipBlueprint.HULL_NAME, controller(ship).mode(),
                position.x, position.y, position.z);
    }

    private static ShipController controller(SableShipBridge.Ship ship) {
        return CONTROLLERS.computeIfAbsent(ship.id(), id -> ShipController.load(ship));
    }

    private static Optional<SableShipBridge.Ship> shipPilotedBy(ServerPlayer player) {
        if (player.getVehicle() instanceof PilotSeatEntity seat) {
            return SableShipBridge.shipContaining(player.serverLevel(), seat.blockPosition());
        }
        return Optional.empty();
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Map<UUID, ServerPlayer> pilots = new HashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            shipPilotedBy(player).ifPresent(ship -> pilots.putIfAbsent(ship.id(), player));
        }
        for (ServerLevel level : server.getAllLevels()) {
            for (SableShipBridge.Ship ship : SableShipBridge.ships(level)) {
                ServerPlayer pilot = pilots.get(ship.id());
                controller(ship).tick(ship, pilot, latestInput(server, pilot));
            }
        }
    }

    private static PilotInputPayload latestInput(MinecraftServer server, ServerPlayer pilot) {
        ReceivedInput received = pilot == null ? null : INPUTS.get(pilot.getUUID());
        if (received == null || server.getTickCount() - received.tick() > INPUT_TIMEOUT_TICKS) {
            return PilotInputPayload.NONE;
        }
        return received.input();
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        CONTROLLERS.clear();
        INPUTS.clear();
    }
}
