package io.github.secrap.claudespace.ship;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Reads the terrain under the ship. */
final class TerrainProbe {
    /** Largest height difference between the four feet that still counts as flat enough. */
    private static final int MAX_FOOT_STEP = 2;

    enum Landing {
        OK, TOO_HILLY, LIQUID
    }

    private TerrainProbe() {
    }

    /** Height of the lowest foot (with the gear fully down) above the ground below it. */
    static double altitude(SableShipBridge.Ship ship, Direction facing) {
        double altitude = Double.MAX_VALUE;
        for (Vec3 foot : feet(ship, facing)) {
            altitude = Math.min(altitude, foot.y - ground(ship.level(), foot.x, foot.z));
        }
        return Math.max(0, altitude);
    }

    static Landing check(SableShipBridge.Ship ship, Direction facing, Vector3d drift) {
        ServerLevel level = ship.level();
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        // Look where the ship will come to a stop, not only where it is now.
        for (Vec3 foot : feet(ship, facing)) {
            int ground = ground(level, foot.x + drift.x, foot.z + drift.z);
            if (!level.getFluidState(BlockPos.containing(foot.x + drift.x, ground - 1, foot.z + drift.z)).isEmpty()) {
                return Landing.LIQUID;
            }
            lowest = Math.min(lowest, ground);
            highest = Math.max(highest, ground);
        }
        if (highest - lowest > MAX_FOOT_STEP) {
            return Landing.TOO_HILLY;
        }
        // Nothing under the belly may stand taller than the legs can clear.
        for (int x = -9; x <= 9; x += 3) {
            for (int z = -22; z <= 18; z += 2) {
                Vec3 at = ship.toWorld(Vec3.atCenterOf(plotPosition(ship, facing, new BlockPos(x, 0, z))));
                if (ground(level, at.x + drift.x, at.z + drift.z) - lowest > ShipBlueprint.LEG_LENGTH - 1) {
                    return Landing.TOO_HILLY;
                }
            }
        }
        return Landing.OK;
    }

    static BlockPos plotPosition(SableShipBridge.Ship ship, Direction facing, BlockPos offset) {
        return ship.plotOrigin().offset(offset.rotate(ShipBlueprint.rotation(facing)));
    }

    private static List<Vec3> feet(SableShipBridge.Ship ship, Direction facing) {
        List<Vec3> feet = new ArrayList<>(ShipBlueprint.legMounts().size());
        for (BlockPos mount : ShipBlueprint.legMounts()) {
            BlockPos pad = plotPosition(ship, facing, mount.below(ShipBlueprint.LEG_LENGTH));
            feet.add(ship.toWorld(Vec3.atBottomCenterOf(pad)));
        }
        return feet;
    }

    /** Y of the first free space above the ground; sea level where the chunk is not loaded. */
    private static int ground(ServerLevel level, double x, double z) {
        int blockX = Mth.floor(x);
        int blockZ = Mth.floor(z);
        if (!level.hasChunk(blockX >> 4, blockZ >> 4)) {
            return level.getSeaLevel();
        }
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ);
    }
}
