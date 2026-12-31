package io.github.secrap.claudespace.ship;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * How fast a ship's own time runs. While everyone aboard is in a cryo pod it runs faster, which is what
 * a hyperspace countdown should listen to:
 *
 * <pre>{@code CryoSleep.onShipTime((ship, ticks) -> remaining -= ticks);}</pre>
 */
public final class CryoSleep {
    /** Ticks of voyage time per game tick while the whole crew sleeps. */
    public static final int SLEEP_TIME_SCALE = 20;

    @FunctionalInterface
    public interface ShipTimeListener {
        /** Called once per game tick per loaded ship, on the server thread. */
        void advance(SableShipBridge.Ship ship, int ticks);
    }

    private static final List<ShipTimeListener> LISTENERS = new CopyOnWriteArrayList<>();

    private CryoSleep() {
    }

    public static void onShipTime(ShipTimeListener listener) {
        LISTENERS.add(listener);
    }

    static void advance(SableShipBridge.Ship ship, int sleeping, int awake) {
        int ticks = sleeping > 0 && awake == 0 ? SLEEP_TIME_SCALE : 1;
        LISTENERS.forEach(listener -> listener.advance(ship, ticks));
    }
}
