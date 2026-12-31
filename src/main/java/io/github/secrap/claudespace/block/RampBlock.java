package io.github.secrap.claudespace.block;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of the lowered boarding ramp: two treads a quarter block apart, so it is walked without
 * jumping. FACING is the uphill direction. PART says whether it fills the top or bottom of its drop.
 */
public class RampBlock extends HorizontalDirectionalBlock {
    public enum Part implements StringRepresentable {
        UPPER, LOWER;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Edge implements StringRepresentable {
        LEFT, RIGHT, NONE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MapCodec<RampBlock> CODEC = simpleCodec(RampBlock::new);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final EnumProperty<Edge> EDGE = EnumProperty.create("edge", Edge.class);
    public static final BooleanProperty TIP = BooleanProperty.create("tip");

    private static final Map<Direction, VoxelShape> UPPER = BlockShapes.horizontal(List.of(
            new double[] {0, 10, 0, 16, 16, 8}, new double[] {0, 6, 8, 16, 12, 16}));
    private static final Map<Direction, VoxelShape> LOWER = BlockShapes.horizontal(List.of(
            new double[] {0, 2, 0, 16, 8, 8}, new double[] {0, 0, 8, 16, 4, 16}));

    public RampBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.UPPER)
                .setValue(EDGE, Edge.NONE).setValue(TIP, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, EDGE, TIP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(PART) == Part.UPPER ? UPPER : LOWER).get(state.getValue(FACING));
    }
}
