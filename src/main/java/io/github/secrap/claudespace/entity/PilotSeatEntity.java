package io.github.secrap.claudespace.entity;

import io.github.secrap.claudespace.block.PilotSeatBlock;
import io.github.secrap.claudespace.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Invisible mount that sits inside the seat block. It lives in the ship's plot, so it is tagged
 * {@code sable:retain_in_sub_level} to stop Sable moving it into the world.
 */
public class PilotSeatEntity extends Entity {
    public PilotSeatEntity(EntityType<? extends PilotSeatEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void sit(ServerLevel level, BlockPos pos, Player player) {
        if (!level.getEntitiesOfClass(PilotSeatEntity.class, new AABB(pos), Entity::isVehicle).isEmpty()) {
            return;
        }
        PilotSeatEntity seat = new PilotSeatEntity(ModContent.PILOT_SEAT_ENTITY.get(), level);
        seat.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        level.addFreshEntity(seat);
        player.startRiding(seat, true);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (!isVehicle() || !level().getBlockState(blockPosition()).is(ModContent.PILOT_SEAT.get()))) {
            discard();
        }
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        return new Vec3(0, 0.5, 0);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        BlockState state = level().getBlockState(blockPosition());
        Direction facing = state.hasProperty(PilotSeatBlock.FACING)
                ? state.getValue(PilotSeatBlock.FACING) : passenger.getDirection();
        return Vec3.atBottomCenterOf(blockPosition().relative(facing.getOpposite()));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
