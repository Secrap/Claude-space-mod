package io.github.secrap.claudespace.entity;

import io.github.secrap.claudespace.block.CryoPodBlock;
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
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Invisible mount in the head of a cryo pod. Riding it keeps the sleeper fixed to the moving ship;
 * Left Shift leaves it like any other mount. Tagged {@code sable:retain_in_sub_level}.
 */
public class CryoPodEntity extends Entity {
    public CryoPodEntity(EntityType<? extends CryoPodEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void lieDown(ServerLevel level, BlockPos head, Player player) {
        if (!(level.getBlockState(head).getBlock() instanceof CryoPodBlock pod) || !pod.isHead()
                || !level.getEntitiesOfClass(CryoPodEntity.class, new AABB(head), Entity::isVehicle).isEmpty()) {
            return;
        }
        CryoPodEntity entity = new CryoPodEntity(ModContent.CRYO_POD_ENTITY.get(), level);
        entity.setPos(head.getX() + 0.5, head.getY(), head.getZ() + 0.5);
        level.addFreshEntity(entity);
        player.startRiding(entity, true);
    }

    /** The way the sleeper's feet point, in the ship's own frame. */
    public Direction feetDirection() {
        BlockState state = level().getBlockState(blockPosition());
        return state.getBlock() instanceof CryoPodBlock ? state.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (!isVehicle() || !(level().getBlockState(blockPosition()).getBlock() instanceof CryoPodBlock))) {
            discard();
        }
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (passenger instanceof Player player) {
            player.setForcedPose(Pose.SLEEPING);
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (passenger instanceof Player player) {
            player.setForcedPose(null);
        }
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof LivingEntity living) {
            // The yaw the game uses to lay a sleeper down with their head away from their feet.
            float yaw = switch (feetDirection().getOpposite()) {
                case SOUTH -> 90;
                case NORTH -> 270;
                case EAST -> 180;
                default -> 0;
            };
            living.yBodyRot = yaw;
            living.yBodyRotO = yaw;
        }
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        return new Vec3(0, 1.0, 0);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        // Beside the foot of the pod.
        return Vec3.atBottomCenterOf(blockPosition().relative(feetDirection(), 2));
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
