package io.github.secrap.claudespace.client;

import io.github.secrap.claudespace.network.HudMessagePayload;
import io.github.secrap.claudespace.network.TelemetryPayload;
import javax.annotation.Nullable;

/** Latest data from the server. No client-only imports: the payload registration references it on both sides. */
public final class ClientShipState {
    private static final int STALE_TICKS = 10;

    private static TelemetryPayload telemetry;
    private static int telemetryAge;
    private static HudMessagePayload message;
    private static int messageTicks;

    private ClientShipState() {
    }

    public static void accept(TelemetryPayload payload) {
        telemetry = payload;
        telemetryAge = 0;
    }

    public static void accept(HudMessagePayload payload) {
        message = payload;
        messageTicks = payload.ticks();
    }

    static void tick() {
        telemetryAge++;
        if (messageTicks > 0) {
            messageTicks--;
        }
    }

    static void clear() {
        telemetry = null;
        message = null;
        messageTicks = 0;
    }

    @Nullable
    static TelemetryPayload telemetry() {
        return telemetryAge < STALE_TICKS ? telemetry : null;
    }

    @Nullable
    static HudMessagePayload message() {
        return messageTicks > 0 ? message : null;
    }
}
