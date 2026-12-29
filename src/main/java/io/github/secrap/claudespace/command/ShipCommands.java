package io.github.secrap.claudespace.command;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.secrap.claudespace.ClaudeSpace;
import io.github.secrap.claudespace.ship.SableShipBridge;
import io.github.secrap.claudespace.ship.ShipManager;
import io.github.secrap.claudespace.ship.ShipSpawner;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.joml.Vector3d;

/** {@code /claudespace}. Later steps add their subcommands here. */
public final class ShipCommands {
    private static final double REMOVE_RANGE = 96;

    private ShipCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(ClaudeSpace.MOD_ID)
                .requires(source -> source.hasPermission(2))
                .executes(context -> help(context.getSource()))
                .then(Commands.literal("spawn").executes(context -> spawn(context.getSource())))
                .then(Commands.literal("info").executes(context -> info(context.getSource())))
                .then(Commands.literal("remove").executes(context -> remove(context.getSource()))));
    }

    private static int help(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("/claudespace spawn | info | remove"), false);
        return 1;
    }

    private static int spawn(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ShipSpawner.Result result = ShipSpawner.spawn(player.serverLevel(), player.blockPosition(), player.getDirection());
        if (result.success()) {
            source.sendSuccess(result::message, true);
            return 1;
        }
        source.sendFailure(result.message());
        return 0;
    }

    private static int info(CommandSourceStack source) {
        List<SableShipBridge.Ship> ships = SableShipBridge.ships(source.getLevel());
        if (ships.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No ships loaded in this dimension."), false);
        }
        for (SableShipBridge.Ship ship : ships) {
            source.sendSuccess(() -> Component.literal(ShipManager.describe(ship)), false);
        }
        return ships.size();
    }

    private static int remove(CommandSourceStack source) {
        Vector3d here = new Vector3d(source.getPosition().x, source.getPosition().y, source.getPosition().z);
        Optional<SableShipBridge.Ship> nearest = SableShipBridge.ships(source.getLevel()).stream()
                .filter(ship -> ship.position().distance(here) <= REMOVE_RANGE)
                .min(Comparator.comparingDouble(ship -> ship.position().distanceSquared(here)));
        if (nearest.isEmpty()) {
            source.sendFailure(Component.literal("No ship within " + (int) REMOVE_RANGE + " blocks."));
            return 0;
        }
        nearest.get().remove();
        source.sendSuccess(() -> Component.literal("Ship removed."), true);
        return 1;
    }
}
