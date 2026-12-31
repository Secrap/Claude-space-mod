package io.github.secrap.claudespace.ship;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.mixinhelpers.camera.new_camera_types.SableCameraTypes;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.secrap.claudespace.ClaudeSpace;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The only class that touches Sable. Written against Sable 2.0.7 for Minecraft 1.21.1;
 * run {@code ./gradlew sableApi} to see the signatures on your classpath.
 */
public final class SableShipBridge {
    private static final String DATA_KEY = ClaudeSpace.MOD_ID;

    private SableShipBridge() {
    }

    @FunctionalInterface
    public interface PhysicsStep {
        void step(Ship ship, double seconds);
    }

    /** Turns blocks already placed in the world into a physics sub-level. {@code anchor} becomes {@link Ship#plotOrigin()}. */
    public static Ship assemble(ServerLevel level, BlockPos anchor, List<BlockPos> blocks, BlockPos min, BlockPos max,
                                String name, CompoundTag data) {
        ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks(level, anchor, blocks, new BoundingBox3i(min, max));
        subLevel.setName(name);
        Ship ship = new Ship(subLevel);
        ship.setData(data);
        return ship;
    }

    /** Every loaded sub-level in this level that this mod created. */
    public static List<Ship> ships(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        List<Ship> ships = new ArrayList<>();
        if (container != null) {
            for (ServerSubLevel subLevel : container.getAllSubLevels()) {
                if (isShip(subLevel)) {
                    ships.add(new Ship(subLevel));
                }
            }
        }
        return ships;
    }

    /** The ship whose plot holds this block position. */
    public static Optional<Ship> shipContaining(ServerLevel level, BlockPos plotPos) {
        if (Sable.HELPER.getContaining(level, plotPos) instanceof ServerSubLevel subLevel && isShip(subLevel)) {
            return Optional.of(new Ship(subLevel));
        }
        return Optional.empty();
    }

    /** Runs before every physics substep, for every ship. */
    public static void onPhysicsStep(PhysicsStep step) {
        NeoForge.EVENT_BUS.addListener((ForgeSablePrePhysicsTickEvent event) -> {
            for (Ship ship : ships(event.getPhysicsSystem().getLevel())) {
                step.step(ship, event.getTimeStep());
            }
        });
    }

    public static Vector3d gravity(Level level) {
        return new Vector3d(DimensionPhysicsData.getGravity(level));
    }

    private static boolean isShip(ServerSubLevel subLevel) {
        CompoundTag tag = subLevel.getUserDataTag();
        return !subLevel.isRemoved() && tag != null && tag.contains(DATA_KEY);
    }

    /** A live ship. Do not keep instances across ticks; keep {@link #id()}. */
    public static final class Ship {
        private final ServerSubLevel subLevel;

        private Ship(ServerSubLevel subLevel) {
            this.subLevel = subLevel;
        }

        public UUID id() {
            return this.subLevel.getUniqueId();
        }

        public ServerLevel level() {
            return this.subLevel.getLevel();
        }

        /** Plot position of the blueprint's (0, 0, 0). Blocks of the ship live at offsets from here. */
        public BlockPos plotOrigin() {
            return this.subLevel.getPlot().getCenterBlock();
        }

        /** Converts a position in the ship's plot to where it currently is in the world. */
        public Vec3 toWorld(Vec3 plotPosition) {
            return this.subLevel.logicalPose().transformPosition(plotPosition);
        }

        /** Converts a position in the world to the matching one in the ship's plot. */
        public Vec3 toPlot(Vec3 worldPosition) {
            return this.subLevel.logicalPose().transformPositionInverse(worldPosition);
        }

        public Vec3 directionToWorld(Vec3 local) {
            return this.subLevel.logicalPose().transformNormal(local);
        }

        public Quaterniond orientation() {
            return new Quaterniond(this.subLevel.logicalPose().orientation());
        }

        /** World position of the centre of mass. */
        public Vector3d position() {
            return new Vector3d(this.subLevel.logicalPose().position());
        }

        /** World-space metres per second. */
        public Vector3d linearVelocity() {
            return handle().getLinearVelocity(new Vector3d());
        }

        /** World-space radians per second. */
        public Vector3d angularVelocity() {
            return handle().getAngularVelocity(new Vector3d());
        }

        public void addVelocity(Vector3dc linear, Vector3dc angular) {
            handle().addLinearAndAngularVelocity(linear, angular);
        }

        /** This mod's saved data. It is stored with the sub-level by Sable. */
        public CompoundTag data() {
            CompoundTag root = this.subLevel.getUserDataTag();
            return root == null ? new CompoundTag() : root.getCompound(DATA_KEY).copy();
        }

        public void setData(CompoundTag data) {
            CompoundTag root = this.subLevel.getUserDataTag() == null ? new CompoundTag() : this.subLevel.getUserDataTag().copy();
            root.put(DATA_KEY, data);
            this.subLevel.setUserDataTag(root);
        }

        public void remove() {
            this.subLevel.markRemoved();
        }

        private RigidBodyHandle handle() {
            return RigidBodyHandle.of(this.subLevel);
        }
    }

    /** Client only. Nested so that a dedicated server never loads it. */
    public static final class ClientCamera {
        private ClientCamera() {
        }

        /** Swaps between the cockpit view and Sable's camera that orbits the whole sub-level. */
        public static void toggleChase(Minecraft minecraft) {
            minecraft.options.setCameraType(isChase(minecraft) ? CameraType.FIRST_PERSON : SableCameraTypes.SUB_LEVEL_VIEW);
        }

        public static boolean isChase(Minecraft minecraft) {
            return minecraft.options.getCameraType() == SableCameraTypes.SUB_LEVEL_VIEW;
        }
    }
}
