package io.github.secrap.claudespace.network;

import io.github.secrap.claudespace.ClaudeSpace;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the pilot's HUD shows. {@code cruise} is NaN when no speed is held. */
public record TelemetryPayload(float speed, float altitude, double x, double y, double z, int context, int mode,
                               float spool, float facingYaw, float cruise) implements CustomPacketPayload {
    public static final int CONTEXT_LAND = 0;
    public static final int CONTEXT_STAR_MAP = 1;
    public static final int CONTEXT_ORBIT = 2;

    public static final Type<TelemetryPayload> TYPE = new Type<>(ClaudeSpace.id("telemetry"));
    public static final StreamCodec<FriendlyByteBuf, TelemetryPayload> CODEC =
            StreamCodec.ofMember(TelemetryPayload::write, TelemetryPayload::read);

    private static TelemetryPayload read(FriendlyByteBuf buffer) {
        return new TelemetryPayload(buffer.readFloat(), buffer.readFloat(), buffer.readDouble(), buffer.readDouble(),
                buffer.readDouble(), buffer.readVarInt(), buffer.readVarInt(), buffer.readFloat(), buffer.readFloat(),
                buffer.readFloat());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeFloat(this.speed);
        buffer.writeFloat(this.altitude);
        buffer.writeDouble(this.x);
        buffer.writeDouble(this.y);
        buffer.writeDouble(this.z);
        buffer.writeVarInt(this.context);
        buffer.writeVarInt(this.mode);
        buffer.writeFloat(this.spool);
        buffer.writeFloat(this.facingYaw);
        buffer.writeFloat(this.cruise);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
