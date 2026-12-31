package io.github.secrap.claudespace.block;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Turns pixel boxes drawn for a north-facing block into shapes for all four facings. */
final class BlockShapes {
    private BlockShapes() {
    }

    /** Each box is {x1, y1, z1, x2, y2, z2} in sixteenths of a block. */
    static Map<Direction, VoxelShape> horizontal(List<double[]> boxes) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : boxes) {
                double[] t = switch (facing) {
                    case EAST -> new double[] {16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]};
                    case SOUTH -> new double[] {16 - b[3], b[1], 16 - b[5], 16 - b[0], b[4], 16 - b[2]};
                    case WEST -> new double[] {b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]};
                    default -> b;
                };
                shape = Shapes.or(shape, Block.box(t[0], t[1], t[2], t[3], t[4], t[5]));
            }
            shapes.put(facing, shape);
        }
        return shapes;
    }
}
