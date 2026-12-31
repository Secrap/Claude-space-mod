package io.github.secrap.claudespace.block;

import io.github.secrap.claudespace.entity.CryoPodEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Half of a cryo pod. FACING is the way the sleeper's feet point, so the foot half is one block that
 * way from the head half.
 */
public class CryoPodBlock extends ShipPartBlock {
    private final boolean head;

    public CryoPodBlock(Properties properties, boolean head) {
        super(properties, List.of(new double[] {0, 0, 0, 16, 9, 16}), true, "claudespace.hint.cryo");
        this.head = head;
    }

    public boolean isHead() {
        return this.head;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSecondaryUseActive() || player.isPassenger()) {
            return InteractionResult.PASS;
        }
        BlockPos headPos = this.head ? pos : pos.relative(state.getValue(FACING).getOpposite());
        if (level instanceof ServerLevel serverLevel) {
            CryoPodEntity.lieDown(serverLevel, headPos, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
