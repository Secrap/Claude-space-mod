package io.github.secrap.claudespace.ship;

import io.github.secrap.claudespace.registry.ModContent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The placeholder hull of the MIRA MD-950. All offsets are for a ship with its nose to the north (-Z);
 * {@link #rotation(Direction)} turns them for the other headings. y = 0 is the deck floor.
 */
public final class ShipBlueprint {
    public static final String HULL_NAME = "MIRA MD-950";
    public static final int LEG_LENGTH = 4;

    /** Where the four struts attach, front pair first. */
    public static final List<BlockPos> LEG_MOUNTS = List.of(
            new BlockPos(-6, 0, -8), new BlockPos(6, 0, -8), new BlockPos(-7, 0, 10), new BlockPos(7, 0, 10));
    public static final List<BlockPos> VTOL_THRUSTERS = List.of(
            new BlockPos(0, 0, -9), new BlockPos(0, 0, 0), new BlockPos(0, 0, 8));
    public static final List<BlockPos> REAR_ENGINES = List.of(
            new BlockPos(0, 2, 16), new BlockPos(-3, 2, 16), new BlockPos(3, 2, 16),
            new BlockPos(-7, 0, 15), new BlockPos(7, 0, 15));

    private static final BlockPos PILOT_SEAT = new BlockPos(0, 1, -11);

    private ShipBlueprint() {
    }

    public static Rotation rotation(Direction facing) {
        return switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** Everything except the parts that move with the landing gear (see {@link #gear(int)}). */
    public static Map<BlockPos, BlockState> hull() {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        mainBody(blocks);
        sidePods(blocks);
        bridgeDome(blocks);
        engines(blocks);
        cockpit(blocks);
        return blocks;
    }

    /**
     * The legs, boarding ramp and hatch for a gear extension from 0 (retracted) to {@link #LEG_LENGTH}.
     * Every cell the gear can ever occupy is listed, with air where it is empty at this extension.
     */
    public static Map<BlockPos, BlockState> gear(int extension) {
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos mount : LEG_MOUNTS) {
            for (int depth = 1; depth <= LEG_LENGTH; depth++) {
                BlockPos centre = mount.below(depth);
                BlockState middle = depth < extension ? state(Blocks.POLISHED_BASALT)
                        : depth == extension ? state(Blocks.POLISHED_BLACKSTONE) : air;
                cells.put(centre, middle);
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    cells.put(centre.relative(side), depth == extension ? state(Blocks.POLISHED_BLACKSTONE) : air);
                }
            }
        }

        boolean down = extension == LEG_LENGTH;
        BlockState deck = state(Blocks.GRAY_CONCRETE);
        BlockState stair = Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        for (int x = -1; x <= 1; x++) {
            // Hatch opening in the deck, then the top step which doubles as deck when closed.
            for (int z = -5; z <= -3; z++) {
                cells.put(new BlockPos(x, 0, z), down ? air : deck);
            }
            cells.put(new BlockPos(x, 0, -6), down ? stair : deck);
            cells.put(new BlockPos(x, -1, -6), down ? state(Blocks.POLISHED_DEEPSLATE) : air);
            for (int step = 1; step <= 4; step++) {
                int y = step - 5;
                int z = -1 - step;
                cells.put(new BlockPos(x, y, z), down ? stair : air);
                if (step > 1) {
                    cells.put(new BlockPos(x, y - 1, z), down ? state(Blocks.POLISHED_DEEPSLATE) : air);
                }
            }
        }
        return cells;
    }

    private static int halfWidth(int z) {
        if (z < -15 || z > 15) {
            return -1;
        }
        return switch (z) {
            case -15 -> 1;
            case -14 -> 2;
            case -13, 13, 14, 15 -> 3;
            default -> 4;
        };
    }

    private static boolean inBody(int x, int y, int z) {
        int width = halfWidth(z);
        return width >= 0 && Math.abs(x) <= width && y >= 0 && y <= 4;
    }

    private static boolean isSkin(int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (!inBody(x + dx, y + dy, z + dz)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void mainBody(Map<BlockPos, BlockState> blocks) {
        for (int z = -15; z <= 15; z++) {
            for (int x = -halfWidth(z); x <= halfWidth(z); x++) {
                for (int y = 0; y <= 4; y++) {
                    if (isSkin(x, y, z)) {
                        blocks.put(new BlockPos(x, y, z), skin(x, y, z));
                    }
                }
            }
        }
        for (BlockPos thruster : VTOL_THRUSTERS) {
            blocks.put(thruster, state(Blocks.SEA_LANTERN));
        }
        for (int z : new int[] {-4, 5, 11}) {
            blocks.put(new BlockPos(0, 4, z), state(Blocks.PEARLESCENT_FROGLIGHT));
        }
    }

    private static BlockState skin(int x, int y, int z) {
        boolean panelLine = Math.floorMod(z, 5) == 0;
        if (y == 0) {
            return state(panelLine ? Blocks.GRAY_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE);
        }
        if (z <= -10 && y >= 2) {
            boolean frame = z == -10 || (y == 4 && x == 0);
            return state(frame ? Blocks.GRAY_CONCRETE : Blocks.GLASS);
        }
        if (y == 4) {
            return state(panelLine ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.WHITE_CONCRETE);
        }
        if (z == -3 || z == 7) {
            return state(Blocks.GRAY_CONCRETE);
        }
        if (y == 2 && Math.abs(x) == 4 && ((z >= 1 && z <= 3) || (z >= 9 && z <= 11))) {
            return state(Blocks.GLASS);
        }
        if (y == 3 && z >= -9 && z <= -4) {
            return state(Blocks.ORANGE_CONCRETE);
        }
        return state(y == 1 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.WHITE_CONCRETE);
    }

    private static void sidePods(Map<BlockPos, BlockState> blocks) {
        for (int side : new int[] {-1, 1}) {
            for (int z = -2; z <= 14; z++) {
                for (int x = 6; x <= 7; x++) {
                    blocks.put(new BlockPos(side * x, 0, z), state(Blocks.GRAY_CONCRETE));
                    if (z > -2) {
                        blocks.put(new BlockPos(side * x, 1, z), state(Blocks.LIGHT_GRAY_CONCRETE));
                    }
                }
            }
            for (int x = 6; x <= 7; x++) {
                blocks.put(new BlockPos(side * x, 0, 15), state(Blocks.SEA_LANTERN));
                blocks.put(new BlockPos(side * x, 1, 15), state(Blocks.POLISHED_BLACKSTONE));
            }
            for (int z = 0; z <= 12; z++) {
                blocks.put(new BlockPos(side * 5, 1, z), state(Blocks.GRAY_CONCRETE));
            }
            // Arms that carry the front struts out to the wide stance.
            blocks.put(new BlockPos(side * 5, 0, -8), state(Blocks.GRAY_CONCRETE));
            blocks.put(new BlockPos(side * 6, 0, -8), state(Blocks.GRAY_CONCRETE));
        }
    }

    private static void bridgeDome(Map<BlockPos, BlockState> blocks) {
        for (int x = -2; x <= 2; x++) {
            for (int z = 1; z <= 8; z++) {
                boolean wall = Math.abs(x) == 2 || z == 1 || z == 8;
                if (wall) {
                    blocks.put(new BlockPos(x, 5, z), state(z == 1 ? Blocks.GLASS : Blocks.WHITE_CONCRETE));
                }
                blocks.put(new BlockPos(x, 6, z), state(z == 1 ? Blocks.ORANGE_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE));
            }
        }
    }

    private static void engines(Map<BlockPos, BlockState> blocks) {
        for (int x = -1; x <= 1; x++) {
            for (int y = 1; y <= 3; y++) {
                blocks.put(new BlockPos(x, y, 16), state(Blocks.POLISHED_BLACKSTONE));
            }
        }
        blocks.put(new BlockPos(0, 2, 16), state(Blocks.SEA_LANTERN));
        blocks.put(new BlockPos(-3, 2, 16), state(Blocks.SEA_LANTERN));
        blocks.put(new BlockPos(3, 2, 16), state(Blocks.SEA_LANTERN));
    }

    private static void cockpit(Map<BlockPos, BlockState> blocks) {
        for (int x = -1; x <= 1; x++) {
            blocks.put(new BlockPos(x, 1, -13), state(Blocks.POLISHED_BLACKSTONE_SLAB));
        }
        blocks.put(PILOT_SEAT, ModContent.PILOT_SEAT.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
    }

    private static BlockState state(Block block) {
        return block.defaultBlockState();
    }
}
