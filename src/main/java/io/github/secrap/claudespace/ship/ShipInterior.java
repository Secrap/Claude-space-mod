package io.github.secrap.claudespace.ship;

import io.github.secrap.claudespace.block.RampBlock;
import io.github.secrap.claudespace.block.RampControlBlock;
import io.github.secrap.claudespace.block.SlidingDoorBlock;
import io.github.secrap.claudespace.entity.CryoPodEntity;
import io.github.secrap.claudespace.network.HudMessagePayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3d;

/** The living parts of one ship's interior: ramp, doors and who is aboard. Server thread only. */
final class ShipInterior {
    private static final double NEARBY = 96;
    private static final double DOOR_RANGE = 2.4;

    private final Direction facing;
    private final Set<UUID> aboard = new HashSet<>();

    ShipInterior(Direction facing) {
        this.facing = facing;
    }

    void tick(SableShipBridge.Ship ship, boolean rampDown) {
        Map<ServerPlayer, Vec3> players = nearbyPlayers(ship);
        tickDoors(ship, players);
        int sleeping = 0;
        int awake = 0;
        for (var entry : players.entrySet()) {
            ServerPlayer player = entry.getKey();
            if (player.getVehicle() == null) {
                trackBoarding(player, entry.getValue(), rampDown);
            }
            if (this.aboard.contains(player.getUUID())) {
                if (player.getVehicle() instanceof CryoPodEntity) {
                    sleeping++;
                } else {
                    awake++;
                }
            }
        }
        CryoSleep.advance(ship, sleeping, awake);
    }

    /** Whether someone is standing where the ramp or hatch is about to move. */
    boolean rampObstructed(SableShipBridge.Ship ship, boolean lowering) {
        List<AABB> moving = new ArrayList<>();
        ShipBlueprint.ramp().forEach((offset, state) -> {
            double top = offset.getY() + (ShipBlueprint.isUpperTread(state) ? 1.0 : 0.5);
            moving.add(new AABB(offset.getX() - 0.5, top - 0.6, offset.getZ() - 0.5,
                    offset.getX() + 0.5, top, offset.getZ() + 0.5));
        });
        if (lowering) {
            // Anyone standing on the hatch would drop with it. Its first two rows stay underfoot.
            ShipBlueprint.hatch().keySet().stream().filter(offset -> offset.getZ() > 0).forEach(offset -> moving.add(
                    new AABB(offset.getX() - 0.5, 0, offset.getZ() - 0.5, offset.getX() + 0.5, 1.1, offset.getZ() + 0.5)));
        }
        return nearbyPlayers(ship).values().stream().anyMatch(at -> {
            AABB body = new AABB(at.x - 0.3, at.y, at.z - 0.3, at.x + 0.3, at.y + 1.8, at.z + 0.3);
            return moving.stream().anyMatch(body::intersects);
        });
    }

    /**
     * Swings the ramp out, stopping short of any ground in the way. Blocks are added before others are
     * removed, and always next to ones already there, so Sable never sees a loose piece.
     */
    void lowerRamp(SableShipBridge.Ship ship) {
        ServerLevel level = ship.level();
        int blockedRow = Integer.MAX_VALUE;
        for (var entry : ShipBlueprint.ramp().entrySet()) {
            BlockPos offset = entry.getKey();
            // A point just above the underside of the lower tread, where that now is in the world.
            double height = ShipBlueprint.isUpperTread(entry.getValue()) ? 0.55 : 0.05;
            BlockPos at = BlockPos.containing(ship.toWorld(Vec3.atBottomCenterOf(plot(ship, offset)).add(0, height, 0)));
            // The first two rows fill the hatch itself and are never left out.
            if (offset.getZ() > 0 && !level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                blockedRow = Math.min(blockedRow, offset.getZ());
            }
        }
        for (var entry : ShipBlueprint.ramp().entrySet()) {
            if (entry.getKey().getZ() < blockedRow) {
                place(ship, entry.getKey(), entry.getValue());
            }
        }
        for (BlockPos offset : ShipBlueprint.hatch().keySet()) {
            if (!(level.getBlockState(plot(ship, offset)).getBlock() instanceof RampBlock)) {
                setBlock(ship, offset, Blocks.AIR.defaultBlockState());
            }
        }
        setControls(ship, true);
    }

    void raiseRamp(SableShipBridge.Ship ship) {
        ShipBlueprint.hatch().forEach((offset, state) -> place(ship, offset, state));
        List<BlockPos> offsets = new ArrayList<>(ShipBlueprint.ramp().keySet());
        for (int i = offsets.size() - 1; i >= 0; i--) {
            BlockPos offset = offsets.get(i);
            if (ship.level().getBlockState(plot(ship, offset)).getBlock() instanceof RampBlock) {
                setBlock(ship, offset, Blocks.AIR.defaultBlockState());
            }
        }
        setControls(ship, false);
    }

    private void setControls(SableShipBridge.Ship ship, boolean down) {
        for (BlockPos offset : ShipBlueprint.rampControls()) {
            BlockState state = ship.level().getBlockState(plot(ship, offset));
            if (state.getBlock() instanceof RampControlBlock) {
                setBlock(ship, offset, state.setValue(RampControlBlock.DOWN, down));
            }
        }
    }

    private void tickDoors(SableShipBridge.Ship ship, Map<ServerPlayer, Vec3> players) {
        ServerLevel level = ship.level();
        for (List<BlockPos> door : ShipBlueprint.doors()) {
            double x = door.stream().mapToInt(BlockPos::getX).average().orElse(0);
            double z = door.stream().mapToInt(BlockPos::getZ).average().orElse(0);
            int y = door.stream().mapToInt(BlockPos::getY).min().orElse(0);
            boolean wanted = players.values().stream()
                    .anyMatch(at -> Math.abs(at.y - y) < 1.5 && Math.hypot(at.x - x, at.z - z) < DOOR_RANGE);

            BlockPos first = plot(ship, door.getFirst());
            BlockState current = level.getBlockState(first);
            if (!(current.getBlock() instanceof SlidingDoorBlock) || current.getValue(SlidingDoorBlock.OPEN) == wanted) {
                continue;
            }
            for (BlockPos offset : door) {
                BlockState state = level.getBlockState(plot(ship, offset));
                if (state.getBlock() instanceof SlidingDoorBlock) {
                    setBlock(ship, offset, state.setValue(SlidingDoorBlock.OPEN, wanted));
                }
            }
            level.playSound(null, first, wanted ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                    SoundSource.BLOCKS, 0.4F, 1.5F);
        }
    }

    /** Notices people coming aboard, and leaving again down the ramp. */
    private void trackBoarding(ServerPlayer player, Vec3 at, boolean rampDown) {
        boolean inside = at.y >= 0.5 && at.y < 11 && Math.abs(at.x) <= 7.5 && at.z >= -22.5 && at.z <= 18;
        boolean onRamp = Math.abs(at.x) < 2.5 && at.z > -2.5 && at.z < 14 && at.y > -4.6 && at.y < 0.5;
        if (inside) {
            this.aboard.add(player.getUUID());
        } else if (onRamp) {
            if (at.y < -0.75 && this.aboard.remove(player.getUUID()) && rampDown && !isSuited(player)) {
                message(player, "claudespace.msg.suit_rack");
            }
        } else {
            this.aboard.remove(player.getUUID());
        }
    }

    /** Suits cannot be worn yet; the step that adds them answers here. */
    private static boolean isSuited(ServerPlayer player) {
        return false;
    }

    /** Players around this ship, each with their position in blueprint coordinates. */
    private Map<ServerPlayer, Vec3> nearbyPlayers(SableShipBridge.Ship ship) {
        Vector3d centre = ship.position();
        Vec3 origin = Vec3.atBottomCenterOf(ship.plotOrigin());
        Map<ServerPlayer, Vec3> players = new LinkedHashMap<>();
        for (ServerPlayer player : ship.level().players()) {
            if (!player.isSpectator() && centre.distanceSquared(player.getX(), player.getY(), player.getZ()) < NEARBY * NEARBY) {
                Vec3 offset = ship.toPlot(player.position()).subtract(origin);
                players.put(player, ShipBlueprint.unrotate(offset, this.facing));
            }
        }
        return players;
    }

    private BlockPos plot(SableShipBridge.Ship ship, BlockPos offset) {
        return TerrainProbe.plotPosition(ship, this.facing, offset);
    }

    /** Places a blueprint block, turning it to the ship's heading. */
    private void place(SableShipBridge.Ship ship, BlockPos offset, BlockState blueprintState) {
        setBlock(ship, offset, blueprintState.rotate(ShipBlueprint.rotation(this.facing)));
    }

    /** Sets a state that already faces the right way. */
    private void setBlock(SableShipBridge.Ship ship, BlockPos offset, BlockState state) {
        ship.level().setBlock(plot(ship, offset), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    static void message(ServerPlayer player, String key) {
        PacketDistributor.sendToPlayer(player, new HudMessagePayload(key, "", 0xFFDDE4E8, 60));
    }
}
