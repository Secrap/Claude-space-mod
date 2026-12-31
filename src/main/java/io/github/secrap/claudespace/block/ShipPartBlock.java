package io.github.secrap.claudespace.block;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A fixed piece of the ship: panels, furniture and fittings. One instance per entry in parts.json. */
public class ShipPartBlock extends HorizontalDirectionalBlock implements ShipHint {
    public static final MapCodec<ShipPartBlock> CODEC = simpleCodec(
            properties -> new ShipPartBlock(properties, List.of(new double[] {0, 0, 0, 16, 16, 16}), true, null));

    private final Map<Direction, VoxelShape> shapes;
    private final boolean collide;
    private final String hint;

    public ShipPartBlock(Properties properties, List<double[]> boxes, boolean collide, @Nullable String hint) {
        super(properties);
        this.shapes = BlockShapes.horizontal(boxes);
        this.collide = collide;
        this.hint = hint;
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.collide ? this.shapes.get(state.getValue(FACING)) : Shapes.empty();
    }

    @Override
    @Nullable
    public String hintKey(BlockState state) {
        return this.hint;
    }
}
