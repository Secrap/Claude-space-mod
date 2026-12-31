package io.github.secrap.claudespace.ship;

import io.github.secrap.claudespace.network.HudMessagePayload;
import io.github.secrap.claudespace.network.PilotInputPayload;
import io.github.secrap.claudespace.network.TelemetryPayload;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Flight behaviour of one ship. All Sable access goes through {@link SableShipBridge.Ship}. */
final class ShipController {
    private static final double MAX_FORWARD = 30;
    private static final double BOOST_FORWARD = 70;
    private static final double MAX_REVERSE = 8;
    private static final double SLIDE = 6;
    private static final double LIFT = 6;
    private static final double BOOST_LIFT = 14;
    private static final double ACCELERATION = 6;
    private static final double BOOST_ACCELERATION = 15;
    /** Slowing down is quicker than speeding up, so the ship stops where the pilot expects. */
    private static final double BRAKING = 15;
    /** How fast sideways drift is removed, so that in a turn the ship follows its nose. */
    private static final double GRIP = 25;
    private static final double ANGULAR_ACCELERATION = 3;
    private static final double YAW_RATE = 0.45;
    private static final double PITCH_RATE = 0.35;
    private static final double ROLL_RATE = 0.5;
    private static final double CRUISE_STEP = 5;

    private static final double LANDING_CEILING = 350;
    private static final double STAR_MAP_ALTITUDE = 400;
    private static final double ZERO_G = 0.01;
    private static final int SPOOL_TICKS = 40;
    private static final int CLIMB_OUT_TICKS = 40;
    private static final int GEAR_STEP_TICKS = 4;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int YELLOW = 0xFFFFE45C;

    private final Direction facing;
    private final ShipInterior interior;
    /** False for a ship saved with an older hull, whose moving parts are then left alone. */
    private boolean currentHull = true;
    private boolean rampDown;
    private FlightMode mode = FlightMode.PARKED;
    private int gear = ShipBlueprint.LEG_LENGTH;
    private double cruise = Double.NaN;

    private PilotInputPayload input = PilotInputPayload.NONE;
    private double altitude;
    private float spool;
    private int climbTicks;
    private int landingTicks;
    private int stillTicks;
    private int age;
    private boolean starMap;
    private Vector3d holdPoint;
    private Quaterniond holdOrientation;

    private ShipController(Direction facing) {
        this.facing = facing;
        this.interior = new ShipInterior(facing);
    }

    static CompoundTag initialData(Direction facing) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Hull", ShipBlueprint.HULL_NAME);
        tag.putInt("Facing", facing.get2DDataValue());
        tag.putString("Mode", FlightMode.PARKED.name());
        tag.putInt("Gear", ShipBlueprint.LEG_LENGTH);
        tag.putInt("Layout", ShipBlueprint.VERSION);
        return tag;
    }

    static ShipController load(SableShipBridge.Ship ship) {
        CompoundTag tag = ship.data();
        ShipController controller = new ShipController(Direction.from2DDataValue(tag.getInt("Facing")));
        controller.mode = FlightMode.byName(tag.getString("Mode"));
        controller.gear = tag.getInt("Gear");
        controller.currentHull = tag.getInt("Layout") == ShipBlueprint.VERSION;
        controller.rampDown = tag.getBoolean("Ramp");
        controller.cruise = tag.contains("Cruise") ? tag.getDouble("Cruise") : Double.NaN;
        return controller;
    }

    FlightMode mode() {
        return this.mode;
    }

    /** Once per game tick: decisions, block changes, effects and telemetry. */
    void tick(SableShipBridge.Ship ship, @Nullable ServerPlayer pilot, PilotInputPayload received) {
        this.input = pilot == null ? PilotInputPayload.NONE : received;
        boolean zeroG = isZeroG(ship);
        this.altitude = zeroG ? 0 : TerrainProbe.altitude(ship, this.facing);
        this.age++;
        if (this.climbTicks > 0) {
            this.climbTicks--;
        }
        if (pilot == null) {
            this.spool = 0;
            if (this.mode == FlightMode.FLYING) {
                setMode(FlightMode.HOLD);
            }
        }

        switch (this.mode) {
            case PARKED -> tickParked(ship, pilot);
            case FLYING -> {
                if (this.input.held(PilotInputPayload.BACK)) {
                    this.cruise = Double.NaN;
                }
            }
            case LANDING -> tickLanding(ship, pilot);
            case HOLD -> {
                boolean steering = !zeroG && (this.input.aimX() != 0 || this.input.aimY() != 0);
                if (pilot != null && (this.input.anyThrust() || steering)) {
                    setMode(FlightMode.FLYING);
                }
            }
        }

        if (this.currentHull) {
            animateGear(ship, zeroG);
            this.interior.tick(ship, this.rampDown);
        }
        emitExhaust(ship);
        if (pilot != null) {
            sendTelemetry(ship, pilot, zeroG);
        }
        save(ship);
    }

    /** Once per physics substep: push the body towards the velocity and spin we want. */
    void physicsStep(SableShipBridge.Ship ship, double seconds) {
        if (this.mode == FlightMode.PARKED) {
            return;
        }
        Quaterniond orientation = ship.orientation();
        Vector3d forward = orientation.transform(localForward());
        Vector3d up = orientation.transform(new Vector3d(0, 1, 0));
        Vector3d right = forward.cross(up, new Vector3d());
        Vector3d gravity = SableShipBridge.gravity(ship.level());
        boolean zeroG = gravity.lengthSquared() < ZERO_G;

        Vector3d velocity = new Vector3d();
        Vector3d spin = new Vector3d();
        double acceleration = ACCELERATION;

        switch (this.mode) {
            case FLYING -> {
                boolean boost = this.input.held(PilotInputPayload.BOOST);
                double throttle;
                if (this.input.held(PilotInputPayload.FORWARD)) {
                    throttle = boost ? BOOST_FORWARD : MAX_FORWARD;
                } else if (this.input.held(PilotInputPayload.BACK)) {
                    throttle = -MAX_REVERSE;
                } else {
                    throttle = Double.isNaN(this.cruise) ? 0 : this.cruise;
                }
                double lift = this.input.axis(PilotInputPayload.UP, PilotInputPayload.DOWN) * (boost ? BOOST_LIFT : LIFT);
                if (this.climbTicks > 0) {
                    lift = Math.max(lift, 5);
                }
                double slide = this.input.axis(PilotInputPayload.SLIDE_RIGHT, PilotInputPayload.SLIDE_LEFT) * SLIDE;
                velocity.fma(throttle, forward).fma(slide, right).fma(lift, up);
                acceleration = boost ? BOOST_ACCELERATION : ACCELERATION;

                // Yaw about the world's up axis while roughly upright, so turning keeps the horizon level.
                Vector3d yawAxis = !zeroG && up.y > 0.5 ? new Vector3d(0, 1, 0) : up;
                double roll = this.input.axis(PilotInputPayload.ROLL_RIGHT, PilotInputPayload.ROLL_LEFT) * ROLL_RATE;
                spin.fma(-this.input.aimX() * YAW_RATE, yawAxis)
                        .fma(-this.input.aimY() * PITCH_RATE, right)
                        .fma(roll, forward);
            }
            case HOLD -> {
                captureHold(ship, orientation);
                velocity.set(this.holdPoint).sub(ship.position()).mul(1.5);
                limit(velocity, 8);
                if (zeroG) {
                    turnTowards(this.holdOrientation, orientation, spin);
                } else {
                    levelOut(up, spin);
                }
            }
            case LANDING -> {
                captureHold(ship, orientation);
                Vector3d position = ship.position();
                velocity.set(this.holdPoint.x - position.x, 0, this.holdPoint.z - position.z);
                limit(velocity, 3);
                // Legs must be out before touching down; climb a little if they are not yet.
                boolean waitingForGear = this.gear < ShipBlueprint.LEG_LENGTH && this.altitude < 3;
                velocity.y = waitingForGear ? 1.5 : -Mth.clamp(this.altitude * 0.5, 0.7, 5);
                levelOut(up, spin);
            }
            case PARKED -> {
            }
        }

        Vector3d current = ship.linearVelocity();
        Vector3d push = velocity.sub(current, new Vector3d());
        double along = push.dot(forward);
        push.fma(-along, forward);
        limit(push, GRIP * seconds);
        double alongLimit = (velocity.lengthSquared() < current.lengthSquared() ? BRAKING : acceleration) * seconds;
        push.fma(Mth.clamp(along, -alongLimit, alongLimit), forward);
        push.fma(-seconds, gravity);
        Vector3d twist = spin.sub(ship.angularVelocity(), new Vector3d());
        limit(twist, ANGULAR_ACCELERATION * seconds);
        ship.addVelocity(push, twist);
    }

    /** The G key: land over a planet, hover-lock in orbit. */
    void land(SableShipBridge.Ship ship, ServerPlayer pilot) {
        if (isZeroG(ship)) {
            if (this.mode == FlightMode.HOLD) {
                setMode(FlightMode.FLYING);
                message(pilot, "claudespace.msg.hold_off", "", WHITE);
            } else if (this.mode != FlightMode.PARKED) {
                setMode(FlightMode.HOLD);
                this.cruise = Double.NaN;
                message(pilot, "claudespace.msg.hold_on", "", WHITE);
            }
            return;
        }
        boolean airborne = this.mode == FlightMode.FLYING || this.mode == FlightMode.HOLD;
        if (!airborne || TerrainProbe.altitude(ship, this.facing) >= LANDING_CEILING) {
            return;
        }
        switch (TerrainProbe.check(ship, this.facing, stoppingOffset(ship.linearVelocity()))) {
            case TOO_HILLY -> message(pilot, "claudespace.msg.too_hilly", "", YELLOW);
            case LIQUID -> message(pilot, "claudespace.msg.liquid", "", YELLOW);
            case OK -> {
                setMode(FlightMode.LANDING);
                this.cruise = Double.NaN;
            }
        }
    }

    /** One notch of the mouse wheel. */
    void cruiseStep(SableShipBridge.Ship ship, ServerPlayer pilot, int direction) {
        if (this.mode == FlightMode.PARKED || this.mode == FlightMode.LANDING) {
            return;
        }
        if (this.mode == FlightMode.HOLD) {
            setMode(FlightMode.FLYING);
        }
        if (Double.isNaN(this.cruise)) {
            double current = Math.round(ship.linearVelocity().dot(ship.orientation().transform(localForward())));
            this.cruise = Math.abs(current) >= 1 ? current : direction * CRUISE_STEP;
        } else {
            this.cruise += direction * CRUISE_STEP;
        }
        this.cruise = Mth.clamp(this.cruise, -MAX_REVERSE, BOOST_FORWARD);
        if (Math.abs(this.cruise) < 1) {
            this.cruise = Double.NaN;
            message(pilot, "claudespace.msg.cruise_off", "", WHITE);
        } else {
            message(pilot, "claudespace.msg.cruise", String.valueOf(Math.round(this.cruise)), WHITE);
        }
    }

    /** The wall button or the hatch was right-clicked. */
    void toggleRamp(SableShipBridge.Ship ship, ServerPlayer player) {
        if (!this.currentHull) {
            return;
        }
        if (!this.rampDown && this.mode != FlightMode.PARKED) {
            ShipInterior.message(player, "claudespace.msg.ramp_flight");
        } else if (!moveRamp(ship, !this.rampDown)) {
            ShipInterior.message(player, "claudespace.msg.ramp_blocked");
        } else {
            ShipInterior.message(player, this.rampDown ? "claudespace.msg.ramp_down" : "claudespace.msg.ramp_up");
        }
    }

    private boolean moveRamp(SableShipBridge.Ship ship, boolean down) {
        if (this.interior.rampObstructed(ship, down)) {
            return false;
        }
        if (down) {
            this.interior.lowerRamp(ship);
        } else {
            this.interior.raiseRamp(ship);
        }
        this.rampDown = down;
        save(ship);
        return true;
    }

    private void tickParked(SableShipBridge.Ship ship, @Nullable ServerPlayer pilot) {
        if (pilot != null && this.input.held(PilotInputPayload.UP)) {
            // The ramp comes up as the engines start; the ship will not leave someone hanging from it.
            if (this.rampDown && this.currentHull) {
                if (!moveRamp(ship, false)) {
                    ShipInterior.message(pilot, "claudespace.msg.ramp_blocked");
                    return;
                }
                ShipInterior.message(pilot, "claudespace.msg.ramp_up");
            }
            this.spool = Math.min(1, this.spool + 1F / SPOOL_TICKS);
            if (this.spool >= 1) {
                this.spool = 0;
                this.cruise = Double.NaN;
                this.climbTicks = CLIMB_OUT_TICKS;
                setMode(FlightMode.FLYING);
                message(pilot, "claudespace.msg.lifting_off", "", WHITE);
            }
        } else {
            this.spool = Math.max(0, this.spool - 0.1F);
        }
    }

    private void tickLanding(SableShipBridge.Ship ship, @Nullable ServerPlayer pilot) {
        if (pilot != null && this.input.held(PilotInputPayload.FORWARD)) {
            this.climbTicks = CLIMB_OUT_TICKS;
            setMode(FlightMode.FLYING);
            message(pilot, "claudespace.msg.landing_cancelled", "", WHITE);
            return;
        }
        this.landingTicks++;
        boolean still = this.landingTicks > 30 && Math.abs(ship.linearVelocity().y) < 0.15;
        this.stillTicks = still ? this.stillTicks + 1 : 0;
        if (this.gear == ShipBlueprint.LEG_LENGTH && (this.altitude <= 0.15 || this.stillTicks > 40)) {
            setMode(FlightMode.PARKED);
            if (pilot != null) {
                message(pilot, "claudespace.msg.landed", "", WHITE);
            }
        }
    }

    /** Moves the legs one block at a time towards where this mode wants them. */
    private void animateGear(SableShipBridge.Ship ship, boolean zeroG) {
        int wanted = switch (this.mode) {
            case PARKED, LANDING -> ShipBlueprint.LEG_LENGTH;
            case FLYING, HOLD -> zeroG || this.altitude > 6 ? 0 : this.gear;
        };
        if (wanted == this.gear || this.age % GEAR_STEP_TICKS != 0) {
            return;
        }
        this.gear += Integer.signum(wanted - this.gear);

        Rotation rotation = ShipBlueprint.rotation(this.facing);
        var cells = ShipBlueprint.gear(this.gear);
        // Place before removing, so the hull is never briefly in two pieces.
        cells.forEach((offset, state) -> {
            if (!state.isAir()) {
                setBlock(ship, offset, state.rotate(rotation));
            }
        });
        cells.forEach((offset, state) -> {
            if (state.isAir()) {
                setBlock(ship, offset, state);
            }
        });
    }

    private void setBlock(SableShipBridge.Ship ship, BlockPos offset, BlockState state) {
        ship.level().setBlock(TerrainProbe.plotPosition(ship, this.facing, offset), state,
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private void emitExhaust(SableShipBridge.Ship ship) {
        if (this.mode == FlightMode.PARKED && this.spool == 0) {
            return;
        }
        Vector3d velocity = ship.linearVelocity();
        Vec3 down = ship.directionToWorld(new Vec3(0, -1, 0));
        for (BlockPos thruster : ShipBlueprint.vtolThrusters()) {
            spray(ship, thruster, new Vec3(0, -0.65, 0), down, velocity);
        }
        boolean driving = this.mode == FlightMode.FLYING
                && (this.input.held(PilotInputPayload.FORWARD) || this.cruise > 1);
        if (driving) {
            Vector3d back = localForward().negate();
            Vec3 localBack = new Vec3(back.x, back.y, back.z);
            Vec3 worldBack = ship.directionToWorld(localBack);
            for (BlockPos engine : ShipBlueprint.rearEngines()) {
                spray(ship, engine, localBack.scale(0.7), worldBack, velocity);
            }
        }
    }

    private void spray(SableShipBridge.Ship ship, BlockPos block, Vec3 fromCentre, Vec3 direction, Vector3d velocity) {
        Vec3 at = ship.toWorld(Vec3.atCenterOf(TerrainProbe.plotPosition(ship, this.facing, block)).add(fromCentre));
        // A count of zero makes the three "offset" arguments the particle's velocity.
        ship.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 0,
                direction.x * 0.4 + velocity.x / 20,
                direction.y * 0.4 + velocity.y / 20,
                direction.z * 0.4 + velocity.z / 20, 1.0);
    }

    private void sendTelemetry(SableShipBridge.Ship ship, ServerPlayer pilot, boolean zeroG) {
        int context;
        if (zeroG) {
            context = TelemetryPayload.CONTEXT_ORBIT;
        } else {
            // The gap between the two heights stops the label flickering.
            if (this.altitude >= STAR_MAP_ALTITUDE) {
                this.starMap = true;
            } else if (this.altitude < LANDING_CEILING) {
                this.starMap = false;
            }
            context = this.starMap ? TelemetryPayload.CONTEXT_STAR_MAP : TelemetryPayload.CONTEXT_LAND;
        }
        Vector3d position = ship.position();
        PacketDistributor.sendToPlayer(pilot, new TelemetryPayload(
                (float) ship.linearVelocity().length(), (float) this.altitude, position.x, position.y, position.z,
                context, this.mode.ordinal(), this.spool, this.facing.toYRot(), (float) this.cruise));
    }

    private void save(SableShipBridge.Ship ship) {
        CompoundTag tag = ship.data();
        tag.putString("Mode", this.mode.name());
        tag.putInt("Gear", this.gear);
        tag.putBoolean("Ramp", this.rampDown);
        if (Double.isNaN(this.cruise)) {
            tag.remove("Cruise");
        } else {
            tag.putDouble("Cruise", this.cruise);
        }
        ship.setData(tag);
    }

    private void setMode(FlightMode next) {
        this.mode = next;
        this.holdPoint = null;
        this.holdOrientation = null;
        this.landingTicks = 0;
        this.stillTicks = 0;
    }

    private void captureHold(SableShipBridge.Ship ship, Quaterniond orientation) {
        if (this.holdPoint == null) {
            this.holdPoint = ship.position().add(stoppingOffset(ship.linearVelocity()));
            this.holdOrientation = new Quaterniond(orientation);
        }
    }

    /** How far the ship travels while braking from this velocity. */
    private static Vector3d stoppingOffset(Vector3d velocity) {
        return new Vector3d(velocity).mul(velocity.length() / (2 * BRAKING));
    }

    private Vector3d localForward() {
        return new Vector3d(this.facing.getStepX(), 0, this.facing.getStepZ());
    }

    private static boolean isZeroG(SableShipBridge.Ship ship) {
        return SableShipBridge.gravity(ship.level()).lengthSquared() < ZERO_G;
    }

    private static void levelOut(Vector3d up, Vector3d spin) {
        if (up.y < -0.99) {
            spin.set(1, 0, 0);
            return;
        }
        up.cross(new Vector3d(0, 1, 0), spin).mul(1.5);
    }

    private static void turnTowards(Quaterniond target, Quaterniond current, Vector3d spin) {
        Quaterniond error = new Quaterniond(target).mul(new Quaterniond(current).conjugate());
        double sign = error.w < 0 ? -1 : 1;
        spin.set(error.x, error.y, error.z).mul(3 * sign);
    }

    private static void limit(Vector3d vector, double length) {
        if (vector.lengthSquared() > length * length) {
            vector.normalize(length);
        }
    }

    private static void message(ServerPlayer pilot, String key, String argument, int color) {
        PacketDistributor.sendToPlayer(pilot, new HudMessagePayload(key, argument, color, 60));
    }
}
