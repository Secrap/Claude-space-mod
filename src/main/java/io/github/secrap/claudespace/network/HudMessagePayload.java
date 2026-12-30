package io.github.secrap.claudespace.network;

import io.github.secrap.claudespace.ClaudeSpace;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A subtitle on the pilot's HUD: a translation key, one argument, an ARGB colour and a duration. */
public record HudMessagePayload(String key, String argument, int color, int ticks) implements CustomPacketPayload {
    public static final Type<HudMessagePayload> TYPE = new Type<>(ClaudeSpace.id("hud_message"));
    public static final StreamCodec<ByteBuf, HudMessagePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, HudMessagePayload::key,
            ByteBufCodecs.STRING_UTF8, HudMessagePayload::argument,
            ByteBufCodecs.INT, HudMessagePayload::color,
            ByteBufCodecs.VAR_INT, HudMessagePayload::ticks,
            HudMessagePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
