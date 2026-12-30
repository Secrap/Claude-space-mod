package io.github.secrap.claudespace.network;

import io.github.secrap.claudespace.ClaudeSpace;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Held keys and the virtual stick, sent by the pilot every tick. */
public record PilotInputPayload(int keys, float aimX, float aimY) implements CustomPacketPayload {
    public static final int FORWARD = 1;
    public static final int BACK = 1 << 1;
    public static final int ROLL_LEFT = 1 << 2;
    public static final int ROLL_RIGHT = 1 << 3;
    public static final int UP = 1 << 4;
    public static final int DOWN = 1 << 5;
    public static final int SLIDE_LEFT = 1 << 6;
    public static final int SLIDE_RIGHT = 1 << 7;
    public static final int BOOST = 1 << 8;

    public static final PilotInputPayload NONE = new PilotInputPayload(0, 0, 0);

    public static final Type<PilotInputPayload> TYPE = new Type<>(ClaudeSpace.id("pilot_input"));
    public static final StreamCodec<ByteBuf, PilotInputPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PilotInputPayload::keys,
            ByteBufCodecs.FLOAT, PilotInputPayload::aimX,
            ByteBufCodecs.FLOAT, PilotInputPayload::aimY,
            PilotInputPayload::new);

    public boolean held(int key) {
        return (this.keys & key) != 0;
    }

    public int axis(int positive, int negative) {
        return (held(positive) ? 1 : 0) - (held(negative) ? 1 : 0);
    }

    public boolean anyThrust() {
        return (this.keys & ~BOOST) != 0;
    }

    /** Clamps values from the network to the range the ship accepts. */
    public PilotInputPayload sanitised() {
        return new PilotInputPayload(this.keys, unit(this.aimX), unit(this.aimY));
    }

    private static float unit(float value) {
        return Float.isFinite(value) ? Math.max(-1, Math.min(1, value)) : 0;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
