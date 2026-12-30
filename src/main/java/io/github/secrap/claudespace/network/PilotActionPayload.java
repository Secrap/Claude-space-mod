package io.github.secrap.claudespace.network;

import io.github.secrap.claudespace.ClaudeSpace;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A one-off command from the pilot. */
public record PilotActionPayload(int action, int value) implements CustomPacketPayload {
    public static final int LAND = 0;
    public static final int CRUISE_STEP = 1;

    public static final Type<PilotActionPayload> TYPE = new Type<>(ClaudeSpace.id("pilot_action"));
    public static final StreamCodec<ByteBuf, PilotActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PilotActionPayload::action,
            ByteBufCodecs.INT, PilotActionPayload::value,
            PilotActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
