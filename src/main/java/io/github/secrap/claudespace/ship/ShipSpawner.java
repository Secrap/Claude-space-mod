package io.github.secrap.claudespace.ship;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Builds the hull in clear space ahead of the player and hands it to Sable. */
public final class ShipSpawner {
    private static final int DISTANCE_AHEAD = 22;

    private ShipSpawner() {
    }

    public record Result(boolean success, Component message) {
    }

    public static Result spawn(ServerLevel level, BlockPos near, Direction facing) {
        Rotation rotation = ShipBlueprint.rotation(facing);
        Map<BlockPos, BlockState> design = new LinkedHashMap<>(ShipBlueprint.hull());
        // Air cells of the gear (the open hatch) must cut through the deck the hull laid there.
        ShipBlueprint.gear(ShipBlueprint.LEG_LENGTH).forEach((offset, state) -> {
            if (state.isAir()) {
                design.remove(offset);
            } else {
                design.put(offset, state);
            }
        });

        BlockPos centre = near.relative(facing, DISTANCE_AHEAD);
        int ground = level.getMinBuildHeight();
        for (BlockPos offset : design.keySet()) {
            BlockPos at = centre.offset(offset.rotate(rotation));
            ground = Math.max(ground, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()));
        }
        BlockPos anchor = new BlockPos(centre.getX(), ground + ShipBlueprint.LEG_LENGTH, centre.getZ());
        if (anchor.getY() + 8 >= level.getMaxBuildHeight()) {
            return new Result(false, Component.literal("Too close to the build limit here."));
        }

        Map<BlockPos, BlockState> placed = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, BlockState> entry : design.entrySet()) {
            BlockPos at = anchor.offset(entry.getKey().rotate(rotation));
            if (!level.getBlockState(at).canBeReplaced()) {
                return new Result(false, Component.literal(
                        "Not enough clear space: blocked at " + at.toShortString() + ". Try open ground."));
            }
            placed.put(at, entry.getValue().rotate(rotation));
        }

        placed.forEach((at, state) -> level.setBlock(at, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));

        List<BlockPos> positions = new ArrayList<>(placed.keySet());
        BlockPos min = positions.stream().reduce(anchor, BlockPos::min);
        BlockPos max = positions.stream().reduce(anchor, BlockPos::max);
        SableShipBridge.assemble(level, anchor, positions, min, max, ShipBlueprint.HULL_NAME,
                ShipController.initialData(facing));

        return new Result(true, Component.literal(ShipBlueprint.HULL_NAME + " ready. Board by the ramp underneath."));
    }
}
