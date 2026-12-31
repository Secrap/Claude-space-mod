package io.github.secrap.claudespace.block;

import javax.annotation.Nullable;
import net.minecraft.world.level.block.state.BlockState;

/** A block that shows a prompt under the crosshair. */
public interface ShipHint {
    /** Translation key; its one argument is the name of the use key. */
    @Nullable
    String hintKey(BlockState state);
}
